import {
  decryptSecret,
  encryptSecret,
  normalizeInviteCode,
  pkceChallengeS256,
  randomInviteCode,
  randomPkceVerifier,
  randomToken,
  sha256Hex,
} from "./crypto";
import {
  buildAuthorizeUrl,
  exchangeCode,
  fetchUpstreamIdentity,
  fetchUpstreamSummary,
  isProviderConfigured,
  parseProvider,
  refreshUpstreamToken,
  UpstreamError,
  type FriendChartScore,
  type Provider,
  type WorkerEnv,
} from "./upstream";

const OAUTH_STATE_TTL_MS = 5 * 60_000;
const INVITE_CODE_TTL_MS = 10 * 60_000;
const TOKEN_REFRESH_BUFFER_MS = 60_000;
const REFRESH_LOCK_LEASE_MS = 15_000;
const FORCE_REFRESH_COOLDOWN_MS = 60_000;
const RECORDS_REFRESH_COOLDOWN_MS = 60_000;
const RECORDS_FETCH_TIMEOUT_MS = 25_000;
const RECORDS_LOCK_LEASE_MS = 45_000;
const MAX_OWNER_SESSIONS_PER_GRANT = 10;

interface GrantRow {
  id: string;
  provider: string;
  upstream_uid: string;
  display_name: string;
  identifier: string;
  rating: number;
  record_count: number;
  owner_token_hash: string;
  access_token_enc: string;
  refresh_token_enc: string;
  scope: string;
  expires_at: number;
  refreshing_until: number;
  cached_summary_json: string;
  cached_at: number;
  created_at: number;
  updated_at: number;
}

interface ViewerJoinRow extends GrantRow {
  viewer_id: string;
  viewer_label: string;
  revoked_at: number | null;
  records_next_refresh_at: number;
}

interface SummaryPayload {
  provider: Provider;
  display_name: string;
  identifier: string;
  rating: number;
  record_count: number;
  synced_at: number;
}

interface FriendRecordsPayload extends SummaryPayload {
  records: FriendChartScore[];
}

function jsonResponse(body: unknown, status = 200, extraHeaders?: HeadersInit): Response {
  const headers = new Headers(extraHeaders);
  headers.set("Content-Type", "application/json; charset=utf-8");
  headers.set("Cache-Control", "no-store");
  return new Response(JSON.stringify(body), { status, headers });
}

function errorResponse(status: number, error: string, message: string): Response {
  return jsonResponse({ error, message }, status);
}

function htmlResponse(html: string, status = 200, extraHeaders?: HeadersInit): Response {
  const headers = new Headers(extraHeaders);
  headers.set("Content-Type", "text/html; charset=utf-8");
  headers.set("Cache-Control", "no-store");
  return new Response(html, { status, headers });
}

function escapeHtml(value: string): string {
  return value
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}

function getBearerToken(request: Request): string {
  const header = request.headers.get("Authorization") || "";
  const match = /^Bearer\s+(.+)$/i.exec(header.trim());
  return match ? match[1].trim() : "";
}

function requireEncKey(env: WorkerEnv): string {
  const key = (env.TOKEN_ENC_KEY || "").trim();
  if (key.length < 16) {
    throw new UpstreamError(503, "server_not_configured", "TOKEN_ENC_KEY is not configured");
  }
  return key;
}

function getCacheTtlMs(env: WorkerEnv): number {
  const sec = Number.parseInt(env.SCORE_CACHE_TTL_SEC || "60", 10);
  return (Number.isFinite(sec) && sec >= 0 ? sec : 60) * 1000;
}

function toSummaryPayload(
  provider: Provider,
  displayName: string,
  identifier: string,
  rating: number,
  recordCount: number,
  syncedAt: number,
): SummaryPayload {
  return {
    provider,
    display_name: displayName,
    identifier,
    rating,
    record_count: recordCount,
    synced_at: syncedAt,
  };
}

function sleep(ms: number): Promise<void> {
  return new Promise((resolve) => setTimeout(resolve, ms));
}

async function resolveOwnerGrant(
  request: Request,
  env: WorkerEnv,
  ctx?: ExecutionContext,
): Promise<GrantRow | null> {
  const token = getBearerToken(request);
  if (!token) return null;
  const hash = await sha256Hex(token);
  const now = Date.now();
  const sessionGrant = await env.DB.prepare(
    `SELECT g.*
     FROM owner_sessions s
     INNER JOIN grants g ON g.id = s.grant_id
     WHERE s.token_hash = ? AND (s.expires_at = 0 OR s.expires_at > ?)
     LIMIT 1`,
  )
    .bind(hash, now)
    .first<GrantRow>();

  if (sessionGrant) {
    if (ctx) {
      ctx.waitUntil(
        env.DB.prepare("UPDATE owner_sessions SET last_used_at = ? WHERE token_hash = ?")
          .bind(now, hash)
          .run(),
      );
    }
    return sessionGrant;
  }

  return env.DB.prepare("SELECT * FROM grants WHERE owner_token_hash = ? LIMIT 1").bind(hash).first<GrantRow>();
}

async function ensureFreshAccessToken(
  env: WorkerEnv,
  grant: GrantRow,
  fetcher: typeof fetch,
  forceRefresh: boolean,
): Promise<{ grant: GrantRow; accessToken: string }> {
  const encKey = requireEncKey(env);
  const now = Date.now();
  const provider = parseProvider(grant.provider);
  if (!provider) {
    throw new UpstreamError(500, "invalid_provider", "Stored grant has invalid provider");
  }

  const expiring = grant.expires_at > 0 && now + TOKEN_REFRESH_BUFFER_MS >= grant.expires_at;
  if (!forceRefresh && !expiring) {
    const accessToken = await decryptSecret(grant.access_token_enc, encKey);
    return { grant, accessToken };
  }

  if (!grant.refresh_token_enc) {
    if (forceRefresh) {
      throw new UpstreamError(401, "upstream_revoked", "Upstream authorization expired and cannot be refreshed");
    }
    const accessToken = await decryptSecret(grant.access_token_enc, encKey);
    return { grant, accessToken };
  }

  // Acquire short lease lock in D1 so concurrent refreshes do not race refresh_token rotation.
  const leaseUntil = now + REFRESH_LOCK_LEASE_MS;
  const locked = await env.DB.prepare(
    "UPDATE grants SET refreshing_until = ? WHERE id = ? AND refreshing_until < ? RETURNING *",
  )
    .bind(leaseUntil, grant.id, now)
    .first<GrantRow>();

  if (!locked) {
    for (let attempt = 0; attempt < 3; attempt++) {
      await sleep(250);
      const reloaded = await env.DB.prepare("SELECT * FROM grants WHERE id = ? LIMIT 1")
        .bind(grant.id)
        .first<GrantRow>();
      if (!reloaded) {
        throw new UpstreamError(401, "upstream_revoked", "Grant was deleted");
      }
      if (reloaded.refreshing_until < Date.now() || (!forceRefresh && reloaded.expires_at > Date.now() + TOKEN_REFRESH_BUFFER_MS)) {
        const accessToken = await decryptSecret(reloaded.access_token_enc, encKey);
        return { grant: reloaded, accessToken };
      }
    }
    throw new UpstreamError(429, "refresh_in_progress", "Token refresh already in progress, please retry");
  }

  try {
    const refreshToken = await decryptSecret(locked.refresh_token_enc, encKey);
    const refreshed = await refreshUpstreamToken(env, provider, refreshToken, fetcher);
    const newAccessEnc = await encryptSecret(refreshed.accessToken, encKey);
    const newRefreshEnc = refreshed.refreshToken
      ? await encryptSecret(refreshed.refreshToken, encKey)
      : locked.refresh_token_enc;
    const newExpiresAt = refreshed.expiresInSec > 0 ? Date.now() + refreshed.expiresInSec * 1000 : locked.expires_at;
    const newScope = refreshed.scope || locked.scope;

    // Persist rotated refresh_token before returning the new access_token.
    const updated = await env.DB.prepare(
      `UPDATE grants
       SET access_token_enc = ?, refresh_token_enc = ?, expires_at = ?, scope = ?, refreshing_until = 0, updated_at = ?
       WHERE id = ?
       RETURNING *`,
    )
      .bind(newAccessEnc, newRefreshEnc, newExpiresAt, newScope, Date.now(), locked.id)
      .first<GrantRow>();

    return { grant: updated || locked, accessToken: refreshed.accessToken };
  } catch (err) {
    await env.DB.prepare("UPDATE grants SET refreshing_until = 0 WHERE id = ?").bind(locked.id).run();
    throw err;
  }
}

async function verifyGrantAuthorization(
  env: WorkerEnv,
  grant: GrantRow,
  fetcher: typeof fetch,
): Promise<void> {
  const provider = parseProvider(grant.provider);
  if (!provider) {
    throw new UpstreamError(500, "invalid_provider", "Stored grant has invalid provider");
  }

  let fresh = await ensureFreshAccessToken(env, grant, fetcher, false);
  // Legacy Diving-Fish grants authorized before `openid` was added cannot call /oauth/userinfo.
  if (provider === "diving_fish" && fresh.grant.scope && !fresh.grant.scope.split(/\s+/).includes("openid")) {
    await ensureFreshAccessToken(env, fresh.grant, fetcher, true);
    return;
  }

  try {
    await fetchUpstreamIdentity(env, provider, fresh.accessToken, fetcher);
  } catch (err) {
    if (!(err instanceof UpstreamError) || err.status !== 401 || !fresh.grant.refresh_token_enc) {
      throw err;
    }
    fresh = await ensureFreshAccessToken(env, fresh.grant, fetcher, true);
    await fetchUpstreamIdentity(env, provider, fresh.accessToken, fetcher);
  }
}

async function loadGrantSummary(
  env: WorkerEnv,
  grant: GrantRow,
  fetcher: typeof fetch,
  cacheTtlMs: number,
  includeRecords = false,
): Promise<SummaryPayload | FriendRecordsPayload> {
  // The server persists only the existing summary; complete records live on the client.
  if (!includeRecords && grant.cached_summary_json && grant.cached_at > 0 && Date.now() - grant.cached_at < cacheTtlMs) {
    return JSON.parse(grant.cached_summary_json) as SummaryPayload;
  }

  const provider = parseProvider(grant.provider);
  if (!provider) {
    throw new UpstreamError(500, "invalid_provider", "Stored grant has invalid provider");
  }

  let fresh = await ensureFreshAccessToken(env, grant, fetcher, false);
  let summary;
  try {
    summary = await fetchUpstreamSummary(env, provider, fresh.accessToken, fetcher, includeRecords);
  } catch (err) {
    if (!(err instanceof UpstreamError) || err.status !== 401 || !fresh.grant.refresh_token_enc) {
      throw err;
    }
    fresh = await ensureFreshAccessToken(env, fresh.grant, fetcher, true);
    summary = await fetchUpstreamSummary(env, provider, fresh.accessToken, fetcher, includeRecords);
  }

  if (includeRecords && summary.upstreamUid.toLowerCase() !== grant.upstream_uid.toLowerCase()) {
    throw new UpstreamError(502, "upstream_bad_response", "Score account does not match the authorized grant");
  }
  // 完整同步必须包含 App 能识别的账号和成绩快照。
  if (includeRecords && (!summary.identifier.trim() || summary.records === undefined)) {
    throw new UpstreamError(502, "upstream_bad_response", "Friend score snapshot is incomplete");
  }
  const syncedAt = Date.now();
  const payload = toSummaryPayload(
    provider,
    summary.displayName,
    summary.identifier,
    summary.rating,
    summary.recordCount,
    syncedAt,
  );
  await env.DB.prepare(
    `UPDATE grants
     SET display_name = ?, identifier = ?, rating = ?, record_count = ?,
         cached_summary_json = ?, cached_at = ?, updated_at = ?
     WHERE id = ?`,
  )
    .bind(
      summary.displayName,
      summary.identifier,
      summary.rating,
      summary.recordCount,
      JSON.stringify(payload),
      syncedAt,
      syncedAt,
      grant.id,
    )
    .run();

  return summary.records !== undefined ? { ...payload, records: summary.records } : payload;
}

/** 复用同一份授权查询，确保限流和返回成绩前都能识别撤权。 */
function findFriendViewer(env: WorkerEnv, viewTokenHash: string): Promise<ViewerJoinRow | null> {
  return env.DB.prepare(
    `SELECT g.*, v.id AS viewer_id, v.label AS viewer_label, v.revoked_at AS revoked_at, v.records_next_refresh_at
     FROM viewer_grants v INNER JOIN grants g ON g.id = v.grant_id
     WHERE v.view_token_hash = ? LIMIT 1`,
  ).bind(viewTokenHash).first<ViewerJoinRow>();
}

/** 用标准重试时间通知客户端续用本地榜单。 */
function recordsRateLimited(cooldownMs: number): Response {
  if (cooldownMs > 0) {
    return jsonResponse({ error: "records_refresh_cooldown", message: "Friend scores were requested recently" },
      429, { "Retry-After": String(Math.ceil(cooldownMs / 1000)) });
  }
  return jsonResponse({ error: "records_refresh_in_progress", message: "Friend scores are already being fetched" },
    429, { "Retry-After": "3" });
}

/** 按查看授权限制刷新频率，并让同个上游账号一次只拉取一份完整成绩。 */
async function serveFriendRecords(
  env: WorkerEnv, viewer: ViewerJoinRow, viewTokenHash: string, fetcher: typeof fetch,
): Promise<Response> {
  const now = Date.now();
  if (viewer.records_next_refresh_at > now) {
    return recordsRateLimited(viewer.records_next_refresh_at - now);
  }

  // 先取得上游账号的刷新锁，冷却留到完整成绩可返回时再记录。
  const lock = crypto.randomUUID();
  const signal = AbortSignal.timeout(RECORDS_FETCH_TIMEOUT_MS);
  const acquired = await env.DB.prepare(
    `UPDATE grants SET records_refresh_lock = ?, records_refresh_until = ?
     WHERE id = ? AND records_refresh_until <= ?
       AND EXISTS (
         SELECT 1 FROM viewer_grants
         WHERE id = ? AND grant_id = grants.id AND revoked_at IS NULL AND records_next_refresh_at <= ?
       )
     RETURNING id`,
  ).bind(lock, now + RECORDS_LOCK_LEASE_MS, viewer.id, now, viewer.viewer_id, now).first<{ id: string }>();

  if (acquired) {
    try {
      // 上游请求共用一个超时，留出释放锁的时间，避免超时的请求与下一次拉取重叠。
      const timedFetch: typeof fetch = (input, init) => fetcher(input, { ...init, signal });
      signal.throwIfAborted();
      const response = jsonResponse(await loadGrantSummary(env, viewer, timedFetch, 0, true));
      signal.throwIfAborted();
      // 确认查看权限和刷新锁仍有效后，才从成功时刻开始冷却。
      const completedAt = Date.now();
      const refreshed = await env.DB.prepare(
        `UPDATE viewer_grants SET records_next_refresh_at = ?, last_used_at = ?
         WHERE id = ? AND revoked_at IS NULL AND EXISTS (
           SELECT 1 FROM grants
           WHERE id = viewer_grants.grant_id AND records_refresh_lock = ? AND records_refresh_until > ?
         )
         RETURNING id`,
      ).bind(completedAt + RECORDS_REFRESH_COOLDOWN_MS, completedAt, viewer.viewer_id, lock, completedAt)
        .first<{ id: string }>();
      if (refreshed) return response;
    } catch (err) {
      if (signal.aborted) return errorResponse(504, "records_refresh_timeout", "Friend score fetch timed out");
      throw err;
    } finally {
      await env.DB.prepare(
        "UPDATE grants SET records_refresh_lock = NULL, records_refresh_until = 0 WHERE id = ? AND records_refresh_lock = ?",
      ).bind(viewer.id, lock).run().catch((err) => {
        console.error(JSON.stringify({ message: "records_refresh_lock_release_failed", grantId: viewer.id, error: String(err) }));
      });
    }
  }

  // 正在拉取或争抢锁时可能发生撤权，给出重试提示前重新确认权限。
  const current = await findFriendViewer(env, viewTokenHash);
  if (!current) return errorResponse(401, "invalid_view_token", "Invalid view token");
  if (current.revoked_at !== null) return errorResponse(403, "viewer_revoked", "Friend revoked your access");
  return recordsRateLimited(current.records_next_refresh_at - Date.now());
}

function renderAppCallbackPage(deepLinkUrl: string, displayName: string): string {
  const safeDeepLink = escapeHtml(deepLinkUrl);
  const safeName = escapeHtml(displayName);
  return `<!doctype html>
<html lang="zh-CN">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width,initial-scale=1" />
  <title>授权成功</title>
  <style>
    body{font-family:system-ui,-apple-system,sans-serif;background:#f7f8fa;color:#222;padding:24px;text-align:center}
    .card{max-width:420px;margin:40px auto;background:#fff;border:1px solid #e6e8ec;border-radius:14px;padding:24px}
    a.btn{display:block;margin-top:12px;padding:12px;border-radius:10px;background:#fa3582;color:#fff;text-decoration:none;font-size:15px}
  </style>
</head>
<body>
  <div class="card">
    <h2>授权成功：${safeName}</h2>
    <p>正在返回 MaimaiData…</p>
    <a class="btn" href="${safeDeepLink}">打开 MaimaiData</a>
  </div>
  <script>location.href = ${JSON.stringify(deepLinkUrl)};</script>
</body>
</html>`;
}

export function createHandler(fetcher: typeof fetch = fetch): {
  fetch(request: Request, env: WorkerEnv, ctx: ExecutionContext): Promise<Response>;
} {
  return {
    async fetch(request: Request, env: WorkerEnv, ctx: ExecutionContext): Promise<Response> {
      const url = new URL(request.url);
      const path = url.pathname;
      const method = request.method.toUpperCase();

      try {
        if (method === "GET" && path === "/health") {
          return jsonResponse({
            ok: true,
            providers: {
              lxns: isProviderConfigured(env, "lxns"),
              diving_fish: isProviderConfigured(env, "diving_fish"),
            },
          });
        }

        if (method === "GET" && path === "/") {
          return jsonResponse({ service: "maimaidata-friend-relay", status: "ok" });
        }

        // OAuth start: GET /oauth/start/:provider
        const startMatch = /^\/oauth\/start\/([^/]+)$/.exec(path);
        if (method === "GET" && startMatch) {
          const provider = parseProvider(startMatch[1]);
          if (!provider) return errorResponse(404, "unknown_provider", "Unsupported OAuth provider");
          if (!isProviderConfigured(env, provider)) {
            return errorResponse(503, "provider_not_configured", `${provider} OAuth credentials are not configured`);
          }
          requireEncKey(env);

          const mode = "app";
          const state = randomToken("st_", 24);
          const stateHash = await sha256Hex(state);
          const codeVerifier = randomPkceVerifier();
          const codeChallenge = await pkceChallengeS256(codeVerifier);
          const redirectUri = `${url.origin}/oauth/callback/${provider}`;

          await env.DB.prepare(
            "INSERT INTO oauth_states (state_hash, provider, mode, code_verifier, expires_at, used_at) VALUES (?, ?, ?, ?, ?, NULL)",
          )
            .bind(stateHash, provider, mode, codeVerifier, Date.now() + OAUTH_STATE_TTL_MS)
            .run();

          const authorizeUrl = buildAuthorizeUrl(env, provider, redirectUri, state, codeChallenge);
          console.log(JSON.stringify({ message: "oauth_start", provider, mode }));
          return Response.redirect(authorizeUrl, 302);
        }

        // OAuth callback: GET /oauth/callback/:provider
        const callbackMatch = /^\/oauth\/callback\/([^/]+)$/.exec(path);
        if (method === "GET" && callbackMatch) {
          const provider = parseProvider(callbackMatch[1]);
          if (!provider) return errorResponse(404, "unknown_provider", "Unsupported OAuth provider");

          const oauthError = url.searchParams.get("error");
          if (oauthError) {
            return errorResponse(400, "oauth_denied", url.searchParams.get("error_description") || oauthError);
          }

          const code = (url.searchParams.get("code") || "").trim();
          const state = (url.searchParams.get("state") || "").trim();
          if (!code || !state) {
            return errorResponse(400, "invalid_callback", "Missing code or state");
          }

          const stateHash = await sha256Hex(state);
          const now = Date.now();
          const stateRow = await env.DB.prepare(
            `UPDATE oauth_states
             SET used_at = ?
             WHERE state_hash = ? AND provider = ? AND used_at IS NULL AND expires_at > ?
             RETURNING mode, code_verifier`,
          )
            .bind(now, stateHash, provider, now)
            .first<{ mode: string; code_verifier: string }>();

          if (!stateRow) {
            return errorResponse(400, "invalid_state", "OAuth state is invalid, expired, or already used");
          }

          const encKey = requireEncKey(env);
          const redirectUri = `${url.origin}/oauth/callback/${provider}`;
          const tokens = await exchangeCode(env, provider, code, redirectUri, fetcher, stateRow.code_verifier);
          const identity = await fetchUpstreamIdentity(env, provider, tokens.accessToken, fetcher);

          const accessEnc = await encryptSecret(tokens.accessToken, encKey);
          const refreshEnc = tokens.refreshToken ? await encryptSecret(tokens.refreshToken, encKey) : "";
          const expiresAt = tokens.expiresInSec > 0 ? now + tokens.expiresInSec * 1000 : 0;
          const ownerToken = randomToken("own_", 32);
          const ownerTokenHash = await sha256Hex(ownerToken);

          const existing = await env.DB.prepare(
            "SELECT id, rating, record_count FROM grants WHERE provider = ? AND upstream_uid = ? LIMIT 1",
          )
            .bind(provider, identity.upstreamUid)
            .first<{ id: string; rating: number; record_count: number }>();

          const grantId = existing ? existing.id : crypto.randomUUID();
          const effectiveRating = identity.rating ?? (existing ? existing.rating : 0);
          const effectiveRecordCount = existing ? existing.record_count : 0;
          if (existing) {
            await env.DB.prepare(
              `UPDATE grants
               SET display_name = ?, identifier = ?, rating = ?,
                   access_token_enc = ?, refresh_token_enc = ?,
                   scope = ?, expires_at = ?, refreshing_until = 0,
                   updated_at = ?
               WHERE id = ?`,
            )
              .bind(
                identity.displayName,
                identity.identifier,
                effectiveRating,
                accessEnc,
                refreshEnc,
                tokens.scope,
                expiresAt,
                now,
                grantId,
              )
              .run();
          } else {
            await env.DB.prepare(
              `INSERT INTO grants (
                 id, provider, upstream_uid, display_name, identifier, rating, record_count,
                 owner_token_hash, access_token_enc, refresh_token_enc, scope, expires_at,
                 refreshing_until, cached_summary_json, cached_at, created_at, updated_at
               ) VALUES (?, ?, ?, ?, ?, ?, 0, ?, ?, ?, ?, ?, 0, '', 0, ?, ?)`,
            )
              .bind(
                grantId,
                provider,
                identity.upstreamUid,
                identity.displayName,
                identity.identifier,
                effectiveRating,
                ownerTokenHash,
                accessEnc,
                refreshEnc,
                tokens.scope,
                expiresAt,
                now,
                now,
              )
              .run();
          }

          await env.DB.prepare(
            `INSERT INTO owner_sessions (id, grant_id, token_hash, client_type, created_at, last_used_at, expires_at)
             VALUES (?, ?, ?, 'app', ?, 0, 0)`,
          )
            .bind(crypto.randomUUID(), grantId, ownerTokenHash, now)
            .run();

          ctx.waitUntil(
            Promise.all([
              env.DB.prepare("DELETE FROM owner_sessions WHERE grant_id = ? AND expires_at > 0 AND expires_at <= ?")
                .bind(grantId, now)
                .run(),
              env.DB.prepare(
                `DELETE FROM owner_sessions
                 WHERE id IN (
                   SELECT id FROM owner_sessions
                   WHERE grant_id = ?
                   ORDER BY created_at DESC
                   LIMIT -1 OFFSET ?
                 )`,
              )
                .bind(grantId, MAX_OWNER_SESSIONS_PER_GRANT)
                .run(),
            ]),
          );

          console.log(JSON.stringify({ message: "oauth_callback_ok", provider, mode: "app" }));
          const deepLink = new URL(env.APP_CALLBACK_SCHEME || "maimaidata://friend-oauth");
          deepLink.searchParams.set("provider", provider);
          deepLink.searchParams.set("owner_token", ownerToken);
          deepLink.searchParams.set("display_name", identity.displayName);
          deepLink.searchParams.set("identifier", identity.identifier);
          deepLink.searchParams.set("rating", String(effectiveRating));
          deepLink.searchParams.set("record_count", String(effectiveRecordCount));
          return htmlResponse(renderAppCallbackPage(deepLink.toString(), identity.displayName), 200);
        }

        // Owner endpoints
        if (method === "GET" && path === "/api/owner/me") {
          const grant = await resolveOwnerGrant(request, env, ctx);
          if (!grant) return errorResponse(401, "invalid_owner_token", "Invalid or missing owner token");
          return jsonResponse({
            provider: grant.provider,
            display_name: grant.display_name,
            identifier: grant.identifier,
            rating: grant.rating,
            record_count: grant.record_count,
            updated_at: grant.updated_at,
          });
        }

        if (method === "POST" && path === "/api/owner/invites") {
          const grant = await resolveOwnerGrant(request, env, ctx);
          if (!grant) return errorResponse(401, "invalid_owner_token", "Invalid or missing owner token");
          await verifyGrantAuthorization(env, grant, fetcher);

          let label = "";
          try {
            const body = (await request.json()) as { label?: unknown };
            if (typeof body?.label === "string") {
              label = body.label.trim().slice(0, 32);
            }
          } catch {
            // Optional JSON body
          }

          const code = randomInviteCode();
          const codeHash = await sha256Hex(normalizeInviteCode(code));
          const now = Date.now();
          const expiresAt = now + INVITE_CODE_TTL_MS;

          await env.DB.prepare(
            "INSERT INTO invite_codes (code_hash, grant_id, label, expires_at, used_at, created_at) VALUES (?, ?, ?, ?, NULL, ?)",
          )
            .bind(codeHash, grant.id, label, expiresAt, now)
            .run();

          console.log(JSON.stringify({ message: "invite_created", provider: grant.provider, grantId: grant.id }));
          return jsonResponse({ code, label, expires_at: expiresAt }, 201);
        }

        if (method === "GET" && path === "/api/owner/viewers") {
          const grant = await resolveOwnerGrant(request, env, ctx);
          if (!grant) return errorResponse(401, "invalid_owner_token", "Invalid or missing owner token");
          await verifyGrantAuthorization(env, grant, fetcher);

          const rows = await env.DB.prepare(
            `SELECT id, label, created_at, last_used_at
             FROM viewer_grants
             WHERE grant_id = ? AND revoked_at IS NULL
             ORDER BY created_at DESC`,
          )
            .bind(grant.id)
            .all<{ id: string; label: string; created_at: number; last_used_at: number }>();

          return jsonResponse({ viewers: rows.results || [] });
        }

        const revokeMatch = /^\/api\/owner\/viewers\/([^/]+)$/.exec(path);
        if (method === "DELETE" && revokeMatch) {
          const grant = await resolveOwnerGrant(request, env, ctx);
          if (!grant) return errorResponse(401, "invalid_owner_token", "Invalid or missing owner token");

          const viewerId = decodeURIComponent(revokeMatch[1]);
          const updated = await env.DB.prepare(
            "UPDATE viewer_grants SET revoked_at = ? WHERE id = ? AND grant_id = ? AND revoked_at IS NULL RETURNING id",
          )
            .bind(Date.now(), viewerId, grant.id)
            .first<{ id: string }>();

          if (!updated) {
            return errorResponse(404, "viewer_not_found", "Viewer grant not found or already revoked");
          }
          console.log(JSON.stringify({ message: "viewer_revoked", grantId: grant.id, viewerId }));
          return jsonResponse({ revoked: true, id: viewerId });
        }

        if (method === "DELETE" && path === "/api/owner/grant") {
          const grant = await resolveOwnerGrant(request, env, ctx);
          if (!grant) return errorResponse(401, "invalid_owner_token", "Invalid or missing owner token");

          await env.DB.prepare("DELETE FROM grants WHERE id = ?").bind(grant.id).run();
          console.log(JSON.stringify({ message: "grant_deleted", grantId: grant.id, provider: grant.provider }));
          return jsonResponse({ deleted: true });
        }

        // Viewer endpoints
        if (method === "POST" && path === "/api/friends/redeem") {
          let rawCode = "";
          try {
            const body = (await request.json()) as { code?: unknown };
            rawCode = typeof body?.code === "string" ? body.code : "";
          } catch {
            return errorResponse(400, "invalid_request", "Expected JSON body with code");
          }
          const normalized = normalizeInviteCode(rawCode);
          if (!normalized) {
            return errorResponse(400, "invalid_request", "Invite code is required");
          }

          const codeHash = await sha256Hex(normalized);
          const viewToken = randomToken("vw_", 32);
          const viewTokenHash = await sha256Hex(viewToken);
          const viewerId = crypto.randomUUID();
          const now = Date.now();
          // 创建查看权限和消耗好友码一起提交，失败时仍可用原码重试。
          const [, , lookup] = await env.DB.batch<GrantRow>([
            env.DB.prepare(
              `INSERT INTO viewer_grants (id, grant_id, label, view_token_hash, created_at, last_used_at, revoked_at)
               SELECT ?, grant_id, label, ?, ?, 0, NULL FROM invite_codes
               WHERE code_hash = ? AND used_at IS NULL AND expires_at > ?`,
            ).bind(viewerId, viewTokenHash, now, codeHash, now),
            env.DB.prepare(
              "UPDATE invite_codes SET used_at = ? WHERE code_hash = ? AND used_at IS NULL AND expires_at > ?",
            ).bind(now, codeHash, now),
            env.DB.prepare(
              `SELECT g.* FROM grants g INNER JOIN viewer_grants v ON v.grant_id = g.id
               WHERE v.id = ? AND v.view_token_hash = ?`,
            ).bind(viewerId, viewTokenHash),
          ]);
          const grant = lookup.results[0];
          if (!grant) {
            return errorResponse(410, "invalid_or_expired_code", "Invite code is invalid, expired, or already used");
          }

          const provider = parseProvider(grant.provider) || "lxns";
          console.log(JSON.stringify({ message: "invite_redeemed", provider, grantId: grant.id, viewerId }));
          return jsonResponse({
            view_token: viewToken,
            friend: toSummaryPayload(
              provider,
              grant.display_name,
              grant.identifier,
              grant.rating,
              grant.record_count,
              grant.cached_at,
            ),
          });
        }

        if (method === "GET" && (path === "/api/friends/summary" || path === "/api/friends/records")) {
          const viewToken = getBearerToken(request);
          if (!viewToken) {
            return errorResponse(401, "invalid_view_token", "Missing view token");
          }
          const viewTokenHash = await sha256Hex(viewToken);
          const row = await findFriendViewer(env, viewTokenHash);

          if (!row) {
            return errorResponse(401, "invalid_view_token", "Invalid view token");
          }
          if (row.revoked_at !== null) {
            return errorResponse(403, "viewer_revoked", "Friend revoked your access");
          }
          if (path === "/api/friends/records") {
            return await serveFriendRecords(env, row, viewTokenHash, fetcher);
          }

          const now = Date.now();
          ctx.waitUntil(
            env.DB.prepare("UPDATE viewer_grants SET last_used_at = ? WHERE id = ?")
              .bind(now, row.viewer_id)
              .run(),
          );

          const force = url.searchParams.get("force") === "1";
          const effectiveTtlMs = force ? FORCE_REFRESH_COOLDOWN_MS : getCacheTtlMs(env);
          const payload = await loadGrantSummary(env, row, fetcher, effectiveTtlMs);
          return jsonResponse(payload);
        }

        return errorResponse(404, "not_found", "Endpoint not found");
      } catch (err) {
        if (err instanceof UpstreamError) {
          console.error(JSON.stringify({ message: "upstream_error", errorCode: err.errorCode, status: err.status, detail: err.message, path }));
          return errorResponse(err.status, err.errorCode, err.message);
        }
        const detail = err instanceof Error ? err.message : String(err);
        console.error(JSON.stringify({ message: "unhandled_error", path, error: detail }));
        return errorResponse(500, "internal_error", "Internal server error");
      }
    },
  };
}

export default {
  async fetch(request: Request, env: Env, ctx: ExecutionContext): Promise<Response> {
    return createHandler().fetch(request, env as WorkerEnv, ctx);
  },
} satisfies ExportedHandler<Env>;
