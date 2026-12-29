export type Provider = "lxns" | "diving_fish";

export type WorkerEnv = {
  [K in keyof Env]: Env[K] extends string ? string : Env[K];
} & {
  LXNS_CLIENT_SECRET?: string;
  DF_CLIENT_SECRET?: string;
  DF_USERINFO_URL?: string;
  TOKEN_ENC_KEY?: string;
};

export interface UpstreamTokenResult {
  accessToken: string;
  refreshToken: string;
  expiresInSec: number;
  scope: string;
}

export interface UpstreamIdentity {
  upstreamUid: string;
  displayName: string;
  identifier: string;
  rating: number | null;
}

export interface FriendChartScore {
  song_id: number; // provider's original ID, mapped against the app's current local catalogue
  type: string;
  level_index: number;
  achievements: number;
}

export interface UpstreamSummary {
  upstreamUid: string;
  displayName: string;
  identifier: string;
  rating: number;
  recordCount: number;
  records?: FriendChartScore[];
}

export class UpstreamError extends Error {
  constructor(
    public readonly status: number,
    public readonly errorCode: string,
    message: string,
  ) {
    super(message);
    this.name = "UpstreamError";
  }
}

interface ProviderConfig {
  authorizeUrl: string;
  tokenUrl: string;
  apiBaseUrl: string;
  userinfoUrl: string;
  scope: string;
  clientId: string;
  clientSecret: string;
}

export function parseProvider(raw: string | undefined): Provider | null {
  if (raw === "lxns" || raw === "diving_fish") return raw;
  return null;
}

export function isProviderConfigured(env: WorkerEnv, provider: Provider): boolean {
  const cfg = getProviderConfig(env, provider);
  return Boolean(cfg.clientId && cfg.clientSecret && cfg.authorizeUrl && cfg.tokenUrl && cfg.apiBaseUrl);
}

function getProviderConfig(env: WorkerEnv, provider: Provider): ProviderConfig {
  if (provider === "lxns") {
    return {
      authorizeUrl: (env.LXNS_AUTHORIZE_URL || "").trim(),
      tokenUrl: (env.LXNS_TOKEN_URL || "").trim(),
      apiBaseUrl: (env.LXNS_API_BASE_URL || "").trim().replace(/\/+$/g, ""),
      userinfoUrl: "",
      scope: (env.LXNS_SCOPE || "read_player").trim(),
      clientId: (env.LXNS_CLIENT_ID || "").trim(),
      clientSecret: (env.LXNS_CLIENT_SECRET || "").trim(),
    };
  }
  return {
    authorizeUrl: (env.DF_AUTHORIZE_URL || "").trim(),
    tokenUrl: (env.DF_TOKEN_URL || "").trim(),
    apiBaseUrl: (env.DF_API_BASE_URL || "").trim().replace(/\/+$/g, ""),
    userinfoUrl: (env.DF_USERINFO_URL || "https://auth.diving-fish.com/oauth/userinfo").trim(),
    scope: (env.DF_SCOPE || "openid profile prober.profile.read prober.records.read").trim(),
    clientId: (env.DF_CLIENT_ID || "").trim(),
    clientSecret: (env.DF_CLIENT_SECRET || "").trim(),
  };
}

function requireProviderConfig(env: WorkerEnv, provider: Provider): ProviderConfig {
  const cfg = getProviderConfig(env, provider);
  if (!cfg.clientId || !cfg.clientSecret) {
    throw new UpstreamError(503, "provider_not_configured", `${provider} OAuth credentials are not configured`);
  }
  return cfg;
}

export function buildAuthorizeUrl(
  env: WorkerEnv,
  provider: Provider,
  redirectUri: string,
  state: string,
  codeChallenge?: string,
): string {
  const cfg = requireProviderConfig(env, provider);
  const url = new URL(cfg.authorizeUrl);
  url.searchParams.set("response_type", "code");
  url.searchParams.set("client_id", cfg.clientId);
  url.searchParams.set("redirect_uri", redirectUri);
  url.searchParams.set("scope", cfg.scope);
  url.searchParams.set("state", state);
  if (codeChallenge) {
    url.searchParams.set("code_challenge", codeChallenge);
    url.searchParams.set("code_challenge_method", "S256");
  }
  return url.toString();
}

async function readJsonSafely(response: Response): Promise<Record<string, unknown> | null> {
  const text = await response.text();
  if (!text.trim()) return null;
  try {
    const parsed = JSON.parse(text);
    return parsed && typeof parsed === "object" ? (parsed as Record<string, unknown>) : null;
  } catch {
    return null;
  }
}

function asString(value: unknown): string {
  if (typeof value === "string") return value;
  if (typeof value === "number" && Number.isFinite(value)) return String(value);
  return "";
}

function asInt(value: unknown): number {
  if (typeof value === "number" && Number.isFinite(value)) return Math.trunc(value);
  if (typeof value === "string") {
    const parsed = Number.parseInt(value, 10);
    return Number.isFinite(parsed) ? parsed : 0;
  }
  return 0;
}

export async function exchangeCode(
  env: WorkerEnv,
  provider: Provider,
  code: string,
  redirectUri: string,
  fetcher: typeof fetch = fetch,
  codeVerifier?: string,
): Promise<UpstreamTokenResult> {
  const cfg = requireProviderConfig(env, provider);
  const body = new URLSearchParams({
    grant_type: "authorization_code",
    client_id: cfg.clientId,
    client_secret: cfg.clientSecret,
    code,
    redirect_uri: redirectUri,
  });
  if (codeVerifier) {
    body.set("code_verifier", codeVerifier);
  }
  const response = await fetcher(cfg.tokenUrl, {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: body.toString(),
  });
  return parseTokenResponse(response, provider, "exchange");
}

export async function refreshUpstreamToken(
  env: WorkerEnv,
  provider: Provider,
  refreshToken: string,
  fetcher: typeof fetch = fetch,
): Promise<UpstreamTokenResult> {
  const cfg = requireProviderConfig(env, provider);
  if (!refreshToken) {
    throw new UpstreamError(401, "upstream_revoked", "Missing refresh token");
  }
  const body = new URLSearchParams({
    grant_type: "refresh_token",
    client_id: cfg.clientId,
    client_secret: cfg.clientSecret,
    refresh_token: refreshToken,
  });
  const response = await fetcher(cfg.tokenUrl, {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: body.toString(),
  });
  return parseTokenResponse(response, provider, "refresh");
}

async function parseTokenResponse(
  response: Response,
  provider: Provider,
  action: "exchange" | "refresh",
): Promise<UpstreamTokenResult> {
  const data = await readJsonSafely(response);
  if (!response.ok) {
    const errorCode = asString(data?.error);
    const errorDescription = asString(data?.error_description) || asString(data?.message);
    if (errorCode === "invalid_grant" || (action === "exchange" && response.status === 401)) {
      throw new UpstreamError(
        401,
        action === "refresh" ? "upstream_revoked" : "invalid_oauth_code",
        errorDescription || `${provider} OAuth ${action} rejected`,
      );
    }
    if (response.status === 429) {
      throw new UpstreamError(429, "upstream_rate_limited", `${provider} rate limited`);
    }
    throw new UpstreamError(
      502,
      "upstream_token_failed",
      errorDescription || `${provider} token ${action} failed (HTTP ${response.status})`,
    );
  }

  const accessToken = asString(data?.access_token);
  if (!accessToken) {
    throw new UpstreamError(502, "upstream_token_failed", `${provider} token response missing access_token`);
  }
  return {
    accessToken,
    refreshToken: asString(data?.refresh_token),
    expiresInSec: asInt(data?.expires_in),
    scope: asString(data?.scope),
  };
}

export async function fetchUpstreamIdentity(
  env: WorkerEnv,
  provider: Provider,
  accessToken: string,
  fetcher: typeof fetch = fetch,
): Promise<UpstreamIdentity> {
  const cfg = getProviderConfig(env, provider);
  if (provider === "lxns") {
    return fetchLxnsIdentity(cfg.apiBaseUrl, accessToken, fetcher);
  }
  return fetchDivingFishIdentity(cfg.userinfoUrl, accessToken, fetcher);
}

async function fetchLxnsIdentity(
  apiBaseUrl: string,
  accessToken: string,
  fetcher: typeof fetch,
): Promise<UpstreamIdentity> {
  const headers = { Authorization: `Bearer ${accessToken}` };
  const playerResp = await fetcher(`${apiBaseUrl}/api/v0/user/maimai/player`, { headers });
  const playerJson = await ensureUpstreamOk(playerResp, "lxns");
  const playerData =
    playerJson?.data && typeof playerJson.data === "object"
      ? (playerJson.data as Record<string, unknown>)
      : null;
  if (!playerData) {
    throw new UpstreamError(502, "upstream_bad_response", "lxns player response missing data");
  }

  const friendCode = asString(playerData.friend_code);
  const name = asString(playerData.name);
  const rating = asInt(playerData.rating);
  const uid = friendCode || name;
  if (!uid) {
    throw new UpstreamError(502, "upstream_bad_response", "lxns player response missing user identity");
  }

  return {
    upstreamUid: uid,
    displayName: name || friendCode,
    identifier: friendCode,
    rating,
  };
}

async function fetchDivingFishIdentity(
  userinfoUrl: string,
  accessToken: string,
  fetcher: typeof fetch,
): Promise<UpstreamIdentity> {
  const resp = await fetcher(userinfoUrl, {
    headers: { Authorization: `Bearer ${accessToken}` },
  });
  const json = await ensureUpstreamOk(resp, "diving_fish");
  const preferredUsername = asString(json?.preferred_username);
  const nickname = asString(json?.nickname) || asString(json?.name);
  const sub = asString(json?.sub);

  const uid = preferredUsername || sub;
  if (!uid) {
    throw new UpstreamError(502, "upstream_bad_response", "diving_fish userinfo response missing user identity");
  }

  return {
    upstreamUid: uid,
    displayName: nickname || preferredUsername || sub,
    identifier: preferredUsername || sub,
    rating: null,
  };
}

/** Only forward fields needed by the client; local catalogue owns the final chart identity. */
export function extractFriendRecords(provider: Provider, rows: unknown): FriendChartScore[] {
  if (!Array.isArray(rows)) {
    throw new UpstreamError(502, "upstream_bad_response", "Upstream score list is missing");
  }
  const number = (value: unknown): number => {
    if (typeof value === "number") return value;
    if (typeof value === "string" && value.trim() !== "") return Number(value);
    return NaN;
  };
  return rows.map(raw => {
    if (!raw || typeof raw !== "object" || Array.isArray(raw)) {
      throw new UpstreamError(502, "upstream_bad_response", "Invalid score record");
    }
    const row = raw as Record<string, unknown>;
    const id = number(provider === "lxns" ? row.id : row.song_id);
    const type = asString(row.type).trim();
    const diff = number(row.level_index);
    const achievement = number(row.achievements);
    if (!Number.isSafeInteger(id) || id <= 0 || id > 2147483647 ||
        !type || !Number.isInteger(diff) || diff < 0 || diff > 2147483647 ||
        !Number.isFinite(achievement) || achievement < 0 || achievement > 214748.3647) {
      throw new UpstreamError(502, "upstream_bad_response", "Invalid score chart identity or achievement");
    }
    return { song_id: id, type, level_index: diff, achievements: achievement };
  });
}

export async function fetchUpstreamSummary(
  env: WorkerEnv,
  provider: Provider,
  accessToken: string,
  fetcher: typeof fetch = fetch,
  includeRecords = false,
): Promise<UpstreamSummary> {
  const cfg = getProviderConfig(env, provider);
  if (provider === "lxns") {
    return fetchLxnsSummary(cfg.apiBaseUrl, accessToken, fetcher, includeRecords);
  }
  return fetchDivingFishSummary(cfg.apiBaseUrl, accessToken, fetcher, includeRecords);
}

async function fetchLxnsSummary(
  apiBaseUrl: string,
  accessToken: string,
  fetcher: typeof fetch,
  includeRecords: boolean,
): Promise<UpstreamSummary> {
  const identity = await fetchLxnsIdentity(apiBaseUrl, accessToken, fetcher);
  const headers = { Authorization: `Bearer ${accessToken}` };
  const scoresResp = await fetcher(`${apiBaseUrl}/api/v0/user/maimai/player/scores`, { headers });
  const scoresJson = await ensureUpstreamOk(scoresResp, "lxns");
  const rows = scoresJson?.data;
  if (!Array.isArray(rows)) throw new UpstreamError(502, "upstream_bad_response", "lxns score list is missing");
  const records = includeRecords ? extractFriendRecords("lxns", rows) : undefined;
  return {
    upstreamUid: identity.upstreamUid,
    displayName: identity.displayName,
    identifier: identity.identifier,
    rating: identity.rating ?? 0,
    recordCount: records?.length ?? rows.length,
    records,
  };
}

async function fetchDivingFishSummary(
  apiBaseUrl: string,
  accessToken: string,
  fetcher: typeof fetch,
  includeRecords: boolean,
): Promise<UpstreamSummary> {
  const resp = await fetcher(`${apiBaseUrl}/player/records`, {
    headers: { Authorization: `Bearer ${accessToken}` },
  });
  const json = await ensureUpstreamOk(resp, "diving_fish");
  const username = asString(json?.username);
  const nickname = asString(json?.nickname);
  const rating = asInt(json?.rating);
  const rows = json?.records;
  if (!Array.isArray(rows)) throw new UpstreamError(502, "upstream_bad_response", "diving_fish score list is missing");
  const uid = username || nickname;
  if (!uid) {
    throw new UpstreamError(502, "upstream_bad_response", "diving_fish records response missing user identity");
  }
  const records = includeRecords ? extractFriendRecords("diving_fish", rows) : undefined;
  return {
    upstreamUid: uid,
    displayName: nickname || username,
    identifier: username || uid,
    rating,
    recordCount: records?.length ?? rows.length,
    records,
  };
}

async function ensureUpstreamOk(
  response: Response,
  provider: Provider,
): Promise<Record<string, unknown> | null> {
  const json = await readJsonSafely(response);
  if (response.status === 401) {
    throw new UpstreamError(401, "upstream_unauthorized", `${provider} access token expired or revoked`);
  }
  if (response.status === 403) {
    throw new UpstreamError(403, "upstream_forbidden", `${provider} denied access`);
  }
  if (response.status === 404) {
    throw new UpstreamError(404, "upstream_player_not_found", `${provider} player profile not synced yet`);
  }
  if (response.status === 429) {
    throw new UpstreamError(429, "upstream_rate_limited", `${provider} rate limited`);
  }
  if (!response.ok) {
    throw new UpstreamError(
      502,
      "upstream_request_failed",
      asString(json?.message) || `${provider} API failed (HTTP ${response.status})`,
    );
  }
  if (provider === "lxns" && json && json.success === false && asInt(json.code) >= 400) {
    throw new UpstreamError(
      asInt(json.code),
      asInt(json.code) === 401 ? "upstream_unauthorized" : "upstream_request_failed",
      asString(json.message) || "lxns API returned error",
    );
  }
  return json;
}
