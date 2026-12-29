import {
  decryptSecret,
  encryptSecret,
  normalizeInviteCode,
  randomInviteCode,
  randomToken,
  sha256Hex,
} from "./crypto";
import {
  buildAuthorizeUrl,
  exchangeCode,
  fetchUpstreamSummary,
  isProviderConfigured,
  parseProvider,
  refreshUpstreamToken,
  UpstreamError,
  type Provider,
  type WorkerEnv,
} from "./upstream";

const OAUTH_STATE_TTL_MS = 5 * 60_000;
const INVITE_CODE_TTL_MS = 10 * 60_000;
const TOKEN_REFRESH_BUFFER_MS = 60_000;
const REFRESH_LOCK_LEASE_MS = 15_000;
const FORCE_REFRESH_COOLDOWN_MS = 10_000;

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
}

interface SummaryPayload {
  provider: Provider;
  display_name: string;
  identifier: string;
  rating: number;
  record_count: number;
  synced_at: number;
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

function parseCookies(request: Request): Record<string, string> {
  const cookieHeader = request.headers.get("Cookie") || "";
  const result: Record<string, string> = {};
  for (const part of cookieHeader.split(";")) {
    const idx = part.indexOf("=");
    if (idx <= 0) continue;
    const key = part.slice(0, idx).trim();
    const val = part.slice(idx + 1).trim();
    result[key] = decodeURIComponent(val);
  }
  return result;
}

function ownerCookieName(provider: Provider): string {
  return `mmd_owner_${provider}`;
}

function buildOwnerCookie(request: Request, provider: Provider, ownerToken: string, maxAgeSec = 60 * 60 * 24 * 30): string {
  const isHttps = new URL(request.url).protocol === "https:";
  const secure = isHttps ? "; Secure" : "";
  return `${ownerCookieName(provider)}=${encodeURIComponent(ownerToken)}; Path=/; HttpOnly; SameSite=Lax; Max-Age=${maxAgeSec}${secure}`;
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

async function resolveOwnerGrant(request: Request, env: WorkerEnv, url: URL): Promise<GrantRow | null> {
  let token = getBearerToken(request);
  if (!token) {
    const cookies = parseCookies(request);
    const providerParam = parseProvider(url.searchParams.get("provider") || undefined);
    if (providerParam) {
      token = cookies[ownerCookieName(providerParam)] || "";
    } else {
      token = cookies[ownerCookieName("lxns")] || cookies[ownerCookieName("diving_fish")] || "";
    }
  }
  if (!token) return null;
  const hash = await sha256Hex(token);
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

function renderWebPortal(url: URL, env: WorkerEnv): string {
  const provider = parseProvider(url.searchParams.get("provider") || undefined);
  const lxnsReady = isProviderConfigured(env, "lxns");
  const dfReady = isProviderConfigured(env, "diving_fish");
  const defaultTab = provider || (lxnsReady ? "lxns" : "diving_fish");
  return `<!doctype html>
<html lang="zh-CN">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width,initial-scale=1" />
  <title>MaimaiData 好友分享管理</title>
  <style>
    body{font-family:system-ui,-apple-system,sans-serif;background:#f7f8fa;color:#222;margin:0;padding:16px}
    .card{max-width:480px;margin:0 auto 14px;background:#fff;border:1px solid #e6e8ec;border-radius:14px;padding:16px}
    h1{font-size:18px;margin:0 0 8px} h2{font-size:15px;margin:0 0 10px}
    p{font-size:13px;color:#666;line-height:1.5;margin:6px 0}
    .row{display:flex;gap:8px;margin-top:10px}
    a.btn,button{flex:1;padding:10px 12px;border-radius:10px;border:1px solid #fa3582;background:#fa3582;color:#fff;font-size:14px;text-align:center;text-decoration:none;cursor:pointer}
    a.btn.out,button.out{background:#fff;color:#fa3582}
    button.danger{background:#fff;color:#d32f2f;border-color:#d32f2f;padding:6px 10px;font-size:12px;flex:none}
    input{width:100%;box-sizing:border-box;padding:10px;border:1px solid #d0d5dd;border-radius:10px;font-size:14px;margin-top:8px}
    .code{font-family:ui-monospace,monospace;font-size:20px;font-weight:700;letter-spacing:1px;background:#f7f8fa;padding:10px;border-radius:10px;text-align:center;margin-top:10px}
    .viewer{display:flex;align-items:center;justify-content:space-between;padding:8px 0;border-top:1px solid #eee;font-size:13px}
    .muted{color:#888;font-size:12px}
  </style>
</head>
<body>
  <div class="card">
    <h1>MaimaiData 成绩分享（仅 OAuth）</h1>
    <p>授权后仅此服务保管你的加密票据，查看方只会拿到你发出的专属只读凭证，你可以随时单独撤销任何人。</p>
    <div class="row">
      <a class="btn ${lxnsReady ? "" : "out"}" href="/oauth/start/lxns?mode=web">落雪授权${lxnsReady ? "" : "（未配置）"}</a>
      <a class="btn out" href="/oauth/start/diving_fish?mode=web">水鱼授权${dfReady ? "" : "（未配置）"}</a>
    </div>
  </div>
  <div class="card" id="panel" hidden>
    <h2 id="title"></h2>
    <p id="meta"></p>
    <input id="label" maxlength="32" placeholder="备注（例如：给小明）" />
    <div class="row"><button id="genBtn">生成一次性好友码（10分钟有效）</button></div>
    <div id="codeBox" hidden>
      <div class="code" id="codeVal"></div>
      <div class="row"><button class="out" id="copyBtn">复制好友码</button></div>
    </div>
  </div>
  <div class="card" id="viewersCard" hidden>
    <h2>谁能看我</h2>
    <div id="viewersList"></div>
  </div>
  <script>
    const provider = ${JSON.stringify(defaultTab)};
    const fmt = (ms) => ms ? new Date(ms).toLocaleString("zh-CN") : "尚未查看";
    async function load() {
      const meRes = await fetch("/api/owner/me?provider=" + encodeURIComponent(provider));
      if (!meRes.ok) return;
      const me = await meRes.json();
      document.getElementById("panel").hidden = false;
      document.getElementById("viewersCard").hidden = false;
      document.getElementById("title").textContent = (me.provider === "lxns" ? "落雪" : "水鱼") + " · " + me.display_name;
      document.getElementById("meta").textContent = "ID " + (me.identifier || "-") + " · Rating " + me.rating + " · 成绩 " + me.record_count + " 条";
      const vRes = await fetch("/api/owner/viewers?provider=" + encodeURIComponent(provider));
      const vData = vRes.ok ? await vRes.json() : { viewers: [] };
      const list = document.getElementById("viewersList");
      list.innerHTML = "";
      if (!vData.viewers.length) {
        const p = document.createElement("p"); p.className = "muted"; p.textContent = "暂无已授权查看方"; list.appendChild(p); return;
      }
      for (const v of vData.viewers) {
        const row = document.createElement("div"); row.className = "viewer";
        const left = document.createElement("div");
        const name = document.createElement("div"); name.textContent = v.label || "未命名好友";
        const sub = document.createElement("div"); sub.className = "muted"; sub.textContent = "兑换于 " + fmt(v.created_at) + " · 最近查看 " + fmt(v.last_used_at);
        left.append(name, sub);
        const btn = document.createElement("button"); btn.className = "danger"; btn.textContent = "撤销";
        btn.onclick = async () => { await fetch("/api/owner/viewers/" + encodeURIComponent(v.id) + "?provider=" + encodeURIComponent(provider), { method: "DELETE" }); load(); };
        row.append(left, btn); list.appendChild(row);
      }
    }
    document.getElementById("genBtn").onclick = async () => {
      const label = document.getElementById("label").value.trim();
      const res = await fetch("/api/owner/invites?provider=" + encodeURIComponent(provider), {
        method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify({ label })
      });
      if (!res.ok) { alert("生成失败"); return; }
      const data = await res.json();
      document.getElementById("codeVal").textContent = data.code;
      document.getElementById("codeBox").hidden = false;
    };
    document.getElementById("copyBtn").onclick = async () => {
      const code = document.getElementById("codeVal").textContent;
      if (code && navigator.clipboard) { await navigator.clipboard.writeText(code); alert("已复制：" + code); }
    };
    load();
  </script>
</body>
</html>`;
}

function renderAppCallbackPage(deepLinkUrl: string, webManageUrl: string, displayName: string): string {
  const safeDeepLink = escapeHtml(deepLinkUrl);
  const safeWebUrl = escapeHtml(webManageUrl);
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
    a.btn.out{background:#fff;color:#fa3582;border:1px solid #fa3582}
  </style>
</head>
<body>
  <div class="card">
    <h2>授权成功：${safeName}</h2>
    <p>正在返回 MaimaiData…</p>
    <a class="btn" href="${safeDeepLink}">打开 MaimaiData</a>
    <a class="btn out" href="${safeWebUrl}">改为在网页管理好友码</a>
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
          return htmlResponse(renderWebPortal(url, env));
        }

        // OAuth start: GET /oauth/start/:provider?mode=app|web
        const startMatch = /^\/oauth\/start\/([^/]+)$/.exec(path);
        if (method === "GET" && startMatch) {
          const provider = parseProvider(startMatch[1]);
          if (!provider) return errorResponse(404, "unknown_provider", "Unsupported OAuth provider");
          if (!isProviderConfigured(env, provider)) {
            return errorResponse(503, "provider_not_configured", `${provider} OAuth credentials are not configured`);
          }
          requireEncKey(env);

          const mode = url.searchParams.get("mode") === "app" ? "app" : "web";
          const state = randomToken("st_", 24);
          const stateHash = await sha256Hex(state);
          const redirectUri = `${url.origin}/oauth/callback/${provider}`;

          await env.DB.prepare(
            "INSERT INTO oauth_states (state_hash, provider, mode, expires_at, used_at) VALUES (?, ?, ?, ?, NULL)",
          )
            .bind(stateHash, provider, mode, Date.now() + OAUTH_STATE_TTL_MS)
            .run();

          const authorizeUrl = buildAuthorizeUrl(env, provider, redirectUri, state);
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
             RETURNING mode`,
          )
            .bind(now, stateHash, provider, now)
            .first<{ mode: string }>();

          if (!stateRow) {
            return errorResponse(400, "invalid_state", "OAuth state is invalid, expired, or already used");
          }

          const encKey = requireEncKey(env);
          const redirectUri = `${url.origin}/oauth/callback/${provider}`;
          const tokens = await exchangeCode(env, provider, code, redirectUri, fetcher);
          const summary = await fetchUpstreamSummary(env, provider, tokens.accessToken, fetcher);

          const accessEnc = await encryptSecret(tokens.accessToken, encKey);
          const refreshEnc = tokens.refreshToken ? await encryptSecret(tokens.refreshToken, encKey) : "";
          const expiresAt = tokens.expiresInSec > 0 ? now + tokens.expiresInSec * 1000 : 0;
          const ownerToken = randomToken("own_", 32);
          const ownerTokenHash = await sha256Hex(ownerToken);
          const summaryJson = JSON.stringify(
            toSummaryPayload(provider, summary.displayName, summary.identifier, summary.rating, summary.recordCount, now),
          );

          const existing = await env.DB.prepare(
            "SELECT id FROM grants WHERE provider = ? AND upstream_uid = ? LIMIT 1",
          )
            .bind(provider, summary.upstreamUid)
            .first<{ id: string }>();

          if (existing) {
            await env.DB.prepare(
              `UPDATE grants
               SET display_name = ?, identifier = ?, rating = ?, record_count = ?,
                   owner_token_hash = ?, access_token_enc = ?, refresh_token_enc = ?,
                   scope = ?, expires_at = ?, refreshing_until = 0,
                   cached_summary_json = ?, cached_at = ?, updated_at = ?
               WHERE id = ?`,
            )
              .bind(
                summary.displayName,
                summary.identifier,
                summary.rating,
                summary.recordCount,
                ownerTokenHash,
                accessEnc,
                refreshEnc,
                tokens.scope,
                expiresAt,
                summaryJson,
                now,
                now,
                existing.id,
              )
              .run();
          } else {
            await env.DB.prepare(
              `INSERT INTO grants (
                 id, provider, upstream_uid, display_name, identifier, rating, record_count,
                 owner_token_hash, access_token_enc, refresh_token_enc, scope, expires_at,
                 refreshing_until, cached_summary_json, cached_at, created_at, updated_at
               ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 0, ?, ?, ?, ?)`,
            )
              .bind(
                crypto.randomUUID(),
                provider,
                summary.upstreamUid,
                summary.displayName,
                summary.identifier,
                summary.rating,
                summary.recordCount,
                ownerTokenHash,
                accessEnc,
                refreshEnc,
                tokens.scope,
                expiresAt,
                summaryJson,
                now,
                now,
                now,
              )
              .run();
          }

          console.log(JSON.stringify({ message: "oauth_callback_ok", provider, mode: stateRow.mode }));
          const setCookie = buildOwnerCookie(request, provider, ownerToken);

          if (stateRow.mode === "app") {
            const deepLink = new URL(env.APP_CALLBACK_SCHEME || "maimaidata://friend-oauth");
            deepLink.searchParams.set("provider", provider);
            deepLink.searchParams.set("owner_token", ownerToken);
            deepLink.searchParams.set("display_name", summary.displayName);
            deepLink.searchParams.set("identifier", summary.identifier);
            deepLink.searchParams.set("rating", String(summary.rating));
            deepLink.searchParams.set("record_count", String(summary.recordCount));
            const webUrl = `${url.origin}/?provider=${provider}`;
            return htmlResponse(renderAppCallbackPage(deepLink.toString(), webUrl, summary.displayName), 200, {
              "Set-Cookie": setCookie,
            });
          }

          return new Response(null, {
            status: 302,
            headers: {
              Location: `${url.origin}/?provider=${provider}`,
              "Set-Cookie": setCookie,
            },
          });
        }

        // Owner endpoints
        if (method === "GET" && path === "/api/owner/me") {
          const grant = await resolveOwnerGrant(request, env, url);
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
          const grant = await resolveOwnerGrant(request, env, url);
          if (!grant) return errorResponse(401, "invalid_owner_token", "Invalid or missing owner token");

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
          const grant = await resolveOwnerGrant(request, env, url);
          if (!grant) return errorResponse(401, "invalid_owner_token", "Invalid or missing owner token");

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
          const grant = await resolveOwnerGrant(request, env, url);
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
          const grant = await resolveOwnerGrant(request, env, url);
          if (!grant) return errorResponse(401, "invalid_owner_token", "Invalid or missing owner token");

          await env.DB.prepare("DELETE FROM grants WHERE id = ?").bind(grant.id).run();
          const provider = parseProvider(grant.provider);
          console.log(JSON.stringify({ message: "grant_deleted", grantId: grant.id, provider: grant.provider }));
          const clearCookie = provider ? { "Set-Cookie": buildOwnerCookie(request, provider, "", 0) } : undefined;
          return jsonResponse({ deleted: true }, 200, clearCookie);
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
          const now = Date.now();
          const invite = await env.DB.prepare(
            `UPDATE invite_codes
             SET used_at = ?
             WHERE code_hash = ? AND used_at IS NULL AND expires_at > ?
             RETURNING grant_id, label`,
          )
            .bind(now, codeHash, now)
            .first<{ grant_id: string; label: string }>();

          if (!invite) {
            return errorResponse(410, "invalid_or_expired_code", "Invite code is invalid, expired, or already used");
          }

          const grant = await env.DB.prepare("SELECT * FROM grants WHERE id = ? LIMIT 1")
            .bind(invite.grant_id)
            .first<GrantRow>();
          if (!grant) {
            return errorResponse(410, "invalid_or_expired_code", "Share grant no longer exists");
          }

          const viewToken = randomToken("vw_", 32);
          const viewTokenHash = await sha256Hex(viewToken);
          const viewerId = crypto.randomUUID();
          await env.DB.prepare(
            "INSERT INTO viewer_grants (id, grant_id, label, view_token_hash, created_at, last_used_at, revoked_at) VALUES (?, ?, ?, ?, ?, 0, NULL)",
          )
            .bind(viewerId, grant.id, invite.label, viewTokenHash, now)
            .run();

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
              grant.cached_at || grant.updated_at,
            ),
          });
        }

        if (method === "GET" && path === "/api/friends/summary") {
          const viewToken = getBearerToken(request);
          if (!viewToken) {
            return errorResponse(401, "invalid_view_token", "Missing view token");
          }
          const viewTokenHash = await sha256Hex(viewToken);
          const row = await env.DB.prepare(
            `SELECT g.*, v.id AS viewer_id, v.label AS viewer_label, v.revoked_at AS revoked_at
             FROM viewer_grants v
             INNER JOIN grants g ON g.id = v.grant_id
             WHERE v.view_token_hash = ?
             LIMIT 1`,
          )
            .bind(viewTokenHash)
            .first<ViewerJoinRow>();

          if (!row) {
            return errorResponse(401, "invalid_view_token", "Invalid view token");
          }
          if (row.revoked_at !== null) {
            return errorResponse(403, "viewer_revoked", "Friend revoked your access");
          }

          const now = Date.now();
          ctx.waitUntil(
            env.DB.prepare("UPDATE viewer_grants SET last_used_at = ? WHERE id = ?")
              .bind(now, row.viewer_id)
              .run(),
          );

          const force = url.searchParams.get("force") === "1";
          const effectiveTtlMs = force ? FORCE_REFRESH_COOLDOWN_MS : getCacheTtlMs(env);
          if (row.cached_summary_json && row.cached_at > 0 && now - row.cached_at < effectiveTtlMs) {
            const cached = JSON.parse(row.cached_summary_json) as SummaryPayload;
            return jsonResponse(cached);
          }

          const provider = parseProvider(row.provider);
          if (!provider) {
            return errorResponse(500, "invalid_provider", "Stored grant has invalid provider");
          }

          let fresh = await ensureFreshAccessToken(env, row, fetcher, false);
          let summary;
          try {
            summary = await fetchUpstreamSummary(env, provider, fresh.accessToken, fetcher);
          } catch (err) {
            if (err instanceof UpstreamError && err.status === 401 && fresh.grant.refresh_token_enc) {
              fresh = await ensureFreshAccessToken(env, fresh.grant, fetcher, true);
              summary = await fetchUpstreamSummary(env, provider, fresh.accessToken, fetcher);
            } else {
              throw err;
            }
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
          const payloadJson = JSON.stringify(payload);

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
              payloadJson,
              syncedAt,
              syncedAt,
              row.id,
            )
            .run();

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
