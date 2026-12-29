import { describe, expect, it } from "vitest";
import { createHandler } from "../src/index";
import type { WorkerEnv } from "../src/upstream";

interface StateRow {
  state_hash: string;
  provider: string;
  mode: string;
  code_verifier: string;
  expires_at: number;
  used_at: number | null;
}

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
  records_refresh_lock?: string | null;
  records_refresh_until?: number;
  cached_summary_json: string;
  cached_at: number;
  created_at: number;
  updated_at: number;
}

interface InviteRow {
  code_hash: string;
  grant_id: string;
  label: string;
  expires_at: number;
  used_at: number | null;
  created_at: number;
}

interface ViewerRow {
  id: string;
  grant_id: string;
  label: string;
  view_token_hash: string;
  created_at: number;
  last_used_at: number;
  revoked_at: number | null;
  records_next_refresh_at?: number;
}

interface OwnerSessionRow {
  id: string;
  grant_id: string;
  token_hash: string;
  client_type: string;
  created_at: number;
  last_used_at: number;
  expires_at: number;
}

/**
 * Minimal in-memory D1 fake supporting the exact SQL statements executed by src/index.ts.
 */
class FakeD1 {
  states: StateRow[] = [];
  grants: GrantRow[] = [];
  invites: InviteRow[] = [];
  viewers: ViewerRow[] = [];
  ownerSessions: OwnerSessionRow[] = [];
  failNextInviteUpdate = false;

  prepare(sql: string) {
    const db = this;
    const norm = sql.replace(/\s+/g, " ").trim();
    return {
      args: [] as unknown[],
      bind(...args: unknown[]) {
        this.args = args;
        return this;
      },
      // 让测试中的事务可以按顺序执行语句，中间不交还执行权。
      execute() {
        return db.exec(norm, this.args);
      },
      async run() {
        this.execute();
        return { success: true };
      },
      async first<T = Record<string, unknown>>(): Promise<T | null> {
        const res = this.execute();
        return (res[0] as T | undefined) ?? null;
      },
      async all<T = Record<string, unknown>>() {
        const res = this.execute();
        return { results: res as T[] };
      },
    };
  }

  // 模拟好友码兑换事务，后一步失败时一起回滚。
  async batch(statements: ReturnType<FakeD1["prepare"]>[]) {
    const grants = structuredClone(this.grants);
    const invites = structuredClone(this.invites);
    const viewers = structuredClone(this.viewers);
    try {
      return statements.map((statement) => ({ results: statement.execute() }));
    } catch (error) {
      this.grants = grants;
      this.invites = invites;
      this.viewers = viewers;
      throw error;
    }
  }

  private exec(sql: string, a: unknown[]): unknown[] {
    if (sql.startsWith("INSERT INTO oauth_states")) {
      this.states.push({
        state_hash: String(a[0]),
        provider: String(a[1]),
        mode: String(a[2]),
        code_verifier: String(a[3]),
        expires_at: Number(a[4]),
        used_at: null,
      });
      return [];
    }
    if (sql.startsWith("UPDATE oauth_states SET used_at = ?")) {
      const [now, stateHash, provider, minExp] = a;
      const row = this.states.find(
        (s) => s.state_hash === stateHash && s.provider === provider && s.used_at === null && s.expires_at > Number(minExp),
      );
      if (!row) return [];
      row.used_at = Number(now);
      return [{ mode: row.mode, code_verifier: row.code_verifier }];
    }
    if (sql.startsWith("SELECT id, rating, record_count FROM grants WHERE provider = ? AND upstream_uid = ?")) {
      const row = this.grants.find((g) => g.provider === a[0] && g.upstream_uid === a[1]);
      return row ? [{ id: row.id, rating: row.rating, record_count: row.record_count }] : [];
    }
    if (sql.startsWith("SELECT * FROM grants WHERE owner_token_hash = ?")) {
      const row = this.grants.find((g) => g.owner_token_hash === a[0]);
      return row ? [{ ...row }] : [];
    }
    if (sql.startsWith("SELECT * FROM grants WHERE id = ?")) {
      const row = this.grants.find((g) => g.id === a[0]);
      return row ? [{ ...row }] : [];
    }
    if (sql.startsWith("INSERT INTO grants")) {
      this.grants.push({
        id: String(a[0]),
        provider: String(a[1]),
        upstream_uid: String(a[2]),
        display_name: String(a[3]),
        identifier: String(a[4]),
        rating: Number(a[5]),
        record_count: 0,
        owner_token_hash: String(a[6]),
        access_token_enc: String(a[7]),
        refresh_token_enc: String(a[8]),
        scope: String(a[9]),
        expires_at: Number(a[10]),
        refreshing_until: 0,
        cached_summary_json: "",
        cached_at: 0,
        created_at: Number(a[11]),
        updated_at: Number(a[12]),
      });
      return [];
    }
    if (sql.startsWith("SELECT g.* FROM owner_sessions s INNER JOIN grants g")) {
      const hash = String(a[0]);
      const now = Number(a[1]);
      const session = this.ownerSessions.find(
        (s) => s.token_hash === hash && (s.expires_at === 0 || s.expires_at > now),
      );
      if (!session) return [];
      const grant = this.grants.find((g) => g.id === session.grant_id);
      return grant ? [{ ...grant }] : [];
    }
    if (sql.startsWith("UPDATE owner_sessions SET last_used_at = ?")) {
      const session = this.ownerSessions.find((s) => s.token_hash === a[1]);
      if (session) session.last_used_at = Number(a[0]);
      return [];
    }
    if (sql.startsWith("INSERT INTO owner_sessions")) {
      this.ownerSessions.push({
        id: String(a[0]),
        grant_id: String(a[1]),
        token_hash: String(a[2]),
        client_type: "app",
        created_at: Number(a[3]),
        last_used_at: 0,
        expires_at: 0,
      });
      return [];
    }
    if (sql.startsWith("DELETE FROM owner_sessions WHERE grant_id = ? AND expires_at > 0")) {
      const grantId = String(a[0]);
      const now = Number(a[1]);
      this.ownerSessions = this.ownerSessions.filter(
        (s) => !(s.grant_id === grantId && s.expires_at > 0 && s.expires_at <= now),
      );
      return [];
    }
    if (sql.startsWith("DELETE FROM owner_sessions WHERE id IN (")) {
      const grantId = String(a[0]);
      const limit = Number(a[1]);
      const mine = this.ownerSessions
        .filter((s) => s.grant_id === grantId)
        .sort((x, y) => y.created_at - x.created_at);
      const dropIds = new Set(mine.slice(limit).map((s) => s.id));
      this.ownerSessions = this.ownerSessions.filter((s) => !dropIds.has(s.id));
      return [];
    }
    if (sql.startsWith("UPDATE grants SET display_name = ?, identifier = ?, rating = ?, access_token_enc = ?")) {
      const row = this.grants.find((g) => g.id === a[8]);
      if (!row) return [];
      Object.assign(row, {
        display_name: String(a[0]),
        identifier: String(a[1]),
        rating: Number(a[2]),
        access_token_enc: String(a[3]),
        refresh_token_enc: String(a[4]),
        scope: String(a[5]),
        expires_at: Number(a[6]),
        refreshing_until: 0,
        updated_at: Number(a[7]),
      });
      return [];
    }
    // 模拟账号刷新锁的原子取得与释放，避免把同一份上游请求计给两个查看者。
    if (sql.startsWith("UPDATE grants SET records_refresh_lock = ?")) {
      const [lock, leaseUntil, grantId, now, viewerId, cutoff] = a;
      const viewer = this.viewers.find((v) => v.id === viewerId && v.grant_id === grantId &&
        v.revoked_at === null && (v.records_next_refresh_at ?? 0) <= Number(cutoff));
      const grant = this.grants.find((g) => g.id === grantId && (g.records_refresh_until ?? 0) <= Number(now));
      if (!viewer || !grant) return [];
      grant.records_refresh_lock = String(lock);
      grant.records_refresh_until = Number(leaseUntil);
      return [{ id: grant.id }];
    }
    if (sql.startsWith("UPDATE grants SET records_refresh_lock = NULL")) {
      const grant = this.grants.find((g) => g.id === a[0] && g.records_refresh_lock === a[1]);
      if (grant) {
        grant.records_refresh_lock = null;
        grant.records_refresh_until = 0;
      }
      return [];
    }
    if (sql.startsWith("UPDATE grants SET refreshing_until = ? WHERE id = ? AND refreshing_until < ?")) {
      const [leaseUntil, id, now] = a;
      const row = this.grants.find((g) => g.id === id && g.refreshing_until < Number(now));
      if (!row) return [];
      row.refreshing_until = Number(leaseUntil);
      return [{ ...row }];
    }
    if (sql.startsWith("UPDATE grants SET refreshing_until = 0 WHERE id = ?")) {
      const row = this.grants.find((g) => g.id === a[0]);
      if (row) row.refreshing_until = 0;
      return [];
    }
    if (sql.startsWith("UPDATE grants SET access_token_enc = ?, refresh_token_enc = ?")) {
      const row = this.grants.find((g) => g.id === a[5]);
      if (!row) return [];
      Object.assign(row, {
        access_token_enc: String(a[0]),
        refresh_token_enc: String(a[1]),
        expires_at: Number(a[2]),
        scope: String(a[3]),
        refreshing_until: 0,
        updated_at: Number(a[4]),
      });
      return [{ ...row }];
    }
    if (sql.startsWith("UPDATE grants SET display_name = ?, identifier = ?, rating = ?, record_count = ?, cached_summary_json = ?")) {
      const row = this.grants.find((g) => g.id === a[7]);
      if (!row) return [];
      Object.assign(row, {
        display_name: String(a[0]),
        identifier: String(a[1]),
        rating: Number(a[2]),
        record_count: Number(a[3]),
        cached_summary_json: String(a[4]),
        cached_at: Number(a[5]),
        updated_at: Number(a[6]),
      });
      return [];
    }
    if (sql.startsWith("DELETE FROM grants WHERE id = ?")) {
      const id = String(a[0]);
      this.grants = this.grants.filter((g) => g.id !== id);
      this.invites = this.invites.filter((i) => i.grant_id !== id);
      this.viewers = this.viewers.filter((v) => v.grant_id !== id);
      this.ownerSessions = this.ownerSessions.filter((s) => s.grant_id !== id);
      return [];
    }
    if (sql.startsWith("INSERT INTO invite_codes")) {
      this.invites.push({
        code_hash: String(a[0]),
        grant_id: String(a[1]),
        label: String(a[2]),
        expires_at: Number(a[3]),
        used_at: null,
        created_at: Number(a[4]),
      });
      return [];
    }
    if (sql.startsWith("UPDATE invite_codes SET used_at = ?")) {
      if (this.failNextInviteUpdate) {
        this.failNextInviteUpdate = false;
        throw new Error("Test invite update failure");
      }
      const [now, codeHash, minExp] = a;
      const row = this.invites.find((i) => i.code_hash === codeHash && i.used_at === null && i.expires_at > Number(minExp));
      if (!row) return [];
      row.used_at = Number(now);
      return [];
    }
    if (sql.startsWith("INSERT INTO viewer_grants")) {
      const [viewerId, tokenHash, now, codeHash, minExp] = a;
      const invite = this.invites.find((i) => i.code_hash === codeHash && i.used_at === null && i.expires_at > Number(minExp));
      if (!invite) return [];
      this.viewers.push({
        id: String(viewerId),
        grant_id: invite.grant_id,
        label: invite.label,
        view_token_hash: String(tokenHash),
        created_at: Number(now),
        last_used_at: 0,
        revoked_at: null,
      });
      return [];
    }
    if (sql.startsWith("SELECT g.* FROM grants g INNER JOIN viewer_grants v")) {
      const viewer = this.viewers.find((v) => v.id === a[0] && v.view_token_hash === a[1]);
      return this.grants.filter((grant) => grant.id === viewer?.grant_id);
    }
    if (sql.startsWith("SELECT id, label, created_at, last_used_at FROM viewer_grants")) {
      return this.viewers
        .filter((v) => v.grant_id === a[0] && v.revoked_at === null)
        .sort((x, y) => y.created_at - x.created_at)
        .map(({ id, label, created_at, last_used_at }) => ({ id, label, created_at, last_used_at }));
    }
    if (sql.startsWith("UPDATE viewer_grants SET revoked_at = ?")) {
      const row = this.viewers.find((v) => v.id === a[1] && v.grant_id === a[2] && v.revoked_at === null);
      if (!row) return [];
      row.revoked_at = Number(a[0]);
      return [{ id: row.id }];
    }
    if (sql.startsWith("UPDATE viewer_grants SET records_next_refresh_at = ?")) {
      const [nextRefreshAt, completedAt, viewerId, lock, cutoff] = a;
      const viewer = this.viewers.find((v) => v.id === viewerId && v.revoked_at === null);
      if (!viewer || !this.grants.some((g) => g.id === viewer.grant_id && g.records_refresh_lock === lock &&
        (g.records_refresh_until ?? 0) > Number(cutoff))) return [];
      viewer.records_next_refresh_at = Number(nextRefreshAt);
      viewer.last_used_at = Number(completedAt);
      return [{ id: viewer.id }];
    }
    if (sql.startsWith("UPDATE viewer_grants SET last_used_at = ?")) {
      const row = this.viewers.find((v) => v.id === a[1]);
      if (row) row.last_used_at = Number(a[0]);
      return [];
    }
    if (sql.startsWith("SELECT g.*, v.id AS viewer_id")) {
      const v = this.viewers.find((item) => item.view_token_hash === a[0]);
      if (!v) return [];
      const g = this.grants.find((item) => item.id === v.grant_id);
      if (!g) return [];
      return [{ ...g, viewer_id: v.id, viewer_label: v.label, revoked_at: v.revoked_at,
        records_next_refresh_at: v.records_next_refresh_at ?? 0 }];
    }
    throw new Error(`Unhandled SQL in FakeD1: ${sql}`);
  }
}

function makeEnv(db: FakeD1): WorkerEnv {
  return {
    DB: db as unknown as D1Database,
    APP_CALLBACK_SCHEME: "maimaidata://friend-oauth",
    LXNS_AUTHORIZE_URL: "https://maimai.lxns.net/oauth/authorize",
    LXNS_TOKEN_URL: "https://maimai.lxns.net/api/v0/oauth/token",
    LXNS_API_BASE_URL: "https://maimai.lxns.net",
    LXNS_SCOPE: "read_player",
    LXNS_CLIENT_ID: "lx-client-id",
    LXNS_CLIENT_SECRET: "lx-client-secret",
    DF_AUTHORIZE_URL: "https://auth.diving-fish.com/oauth/authorize",
    DF_TOKEN_URL: "https://auth.diving-fish.com/oauth/token",
    DF_API_BASE_URL: "https://www.diving-fish.com/api/maimaidxprober",
    DF_USERINFO_URL: "https://auth.diving-fish.com/oauth/userinfo",
    DF_SCOPE: "openid profile prober.profile.read prober.records.read",
    DF_CLIENT_ID: "df-client-id",
    DF_CLIENT_SECRET: "df-client-secret",
    TOKEN_ENC_KEY: "unit-test-master-encryption-key-123456",
    SCORE_CACHE_TTL_SEC: "60",
  };
}

function makeCtx() {
  const pending: Promise<unknown>[] = [];
  const ctx = {
    waitUntil(p: Promise<unknown>) {
      pending.push(p);
    },
    passThroughOnException() {
      // unused
    },
  } as unknown as ExecutionContext;
  return { ctx, flush: () => Promise.all(pending) };
}

describe("friend-relay-worker", () => {
  it("runs full OAuth -> invite -> single-use redeem -> refresh -> individual revoke flow without leaking upstream tokens", async () => {
    const db = new FakeD1();
    const env = makeEnv(db);
    let scoreCount = 123;
    let scoresCalls = 0;
    let refreshCalls = 0;
    let refreshError = "";
    let currentAccess = "upstream-access-1";
    let currentRefresh = "upstream-refresh-1";

    const fakeFetch: typeof fetch = async (input, init) => {
      const url = typeof input === "string" ? input : input.toString();
      if (url === "https://maimai.lxns.net/api/v0/oauth/token") {
        const body = new URLSearchParams(String(init?.body || ""));
        expect(body.get("client_secret")).toBe("lx-client-secret");
        if (body.get("grant_type") === "authorization_code") {
          expect(body.get("code_verifier")).toBeTruthy();
          return Response.json({
            access_token: currentAccess,
            refresh_token: currentRefresh,
            expires_in: 3600,
            scope: "read_player",
          });
        }
        if (body.get("grant_type") === "refresh_token") {
          refreshCalls += 1;
          expect(body.get("refresh_token")).toBe(currentRefresh);
          if (refreshError) {
            return Response.json({ error: refreshError }, { status: refreshError === "invalid_client" ? 401 : 400 });
          }
          currentAccess = `upstream-access-${refreshCalls + 1}`;
          currentRefresh = `upstream-refresh-${refreshCalls + 1}`;
          return Response.json({
            access_token: currentAccess,
            refresh_token: currentRefresh,
            expires_in: 3600,
            scope: "read_player",
          });
        }
      }
      if (url === "https://maimai.lxns.net/api/v0/user/maimai/player") {
        const auth = new Headers(init?.headers).get("Authorization");
        if (auth !== `Bearer ${currentAccess}`) {
          return Response.json({ success: false, code: 401, message: "expired" }, { status: 401 });
        }
        return Response.json({
          success: true,
          code: 200,
          data: { friend_code: 987654321012345, name: "PlayerB", rating: 15234 },
        });
      }
      if (url === "https://maimai.lxns.net/api/v0/user/maimai/player/scores") {
        scoresCalls += 1;
        return Response.json({
          success: true,
          code: 200,
          data: Array.from({ length: scoreCount }, (_, i) => ({ id: i })),
        });
      }
      throw new Error(`Unexpected upstream URL: ${url}`);
    };

    const handler = createHandler(fakeFetch);
    const { ctx, flush } = makeCtx();

    // 1. Start OAuth in app mode
    const startRes = await handler.fetch(
      new Request("https://relay.example.workers.dev/oauth/start/lxns?mode=app"),
      env,
      ctx,
    );
    expect(startRes.status).toBe(302);
    const authLocation = new URL(startRes.headers.get("Location")!);
    const state = authLocation.searchParams.get("state")!;
    expect(state).toBeTruthy();
    expect(authLocation.searchParams.get("code_challenge")).toBeTruthy();
    expect(authLocation.searchParams.get("code_challenge_method")).toBe("S256");

    // 2. Callback exchanges code with client_secret and encrypts upstream tokens
    const cbRes = await handler.fetch(
      new Request(`https://relay.example.workers.dev/oauth/callback/lxns?code=code-1&state=${encodeURIComponent(state)}`),
      env,
      ctx,
    );
    expect(cbRes.status).toBe(200);
    const cbHtml = await cbRes.text();
    expect(cbHtml).not.toContain("upstream-access-1");
    expect(cbHtml).not.toContain("upstream-refresh-1");

    const ownerTokenMatch = /owner_token=([^&"\\]+)/.exec(cbHtml);
    expect(ownerTokenMatch).not.toBeNull();
    const ownerToken = decodeURIComponent(ownerTokenMatch![1]);

    // DB stores only ciphertext
    expect(db.grants[0].access_token_enc.startsWith("v1:")).toBe(true);
    expect(db.grants[0].access_token_enc).not.toContain("upstream-access-1");
    expect(db.grants[0].refresh_token_enc).not.toContain("upstream-refresh-1");

    // OAuth callback only fetches identity, never scores.
    expect(scoresCalls).toBe(0);
    expect(db.grants[0].cached_at).toBe(0);

    // 3. Replaying the same state is rejected
    const replayRes = await handler.fetch(
      new Request(`https://relay.example.workers.dev/oauth/callback/lxns?code=code-2&state=${encodeURIComponent(state)}`),
      env,
      ctx,
    );
    expect(replayRes.status).toBe(400);

    // 4. B creates two one-time invite codes for A1 and A2 (verifies auth without fetching scores)
    const scoresBeforeInvites = scoresCalls;
    const inv1Res = await handler.fetch(
      new Request("https://relay.example.workers.dev/api/owner/invites", {
        method: "POST",
        headers: { Authorization: `Bearer ${ownerToken}`, "Content-Type": "application/json" },
        body: JSON.stringify({ label: "小明" }),
      }),
      env,
      ctx,
    );
    expect(inv1Res.status).toBe(201);
    const inv1 = (await inv1Res.json()) as { code: string };
    expect(inv1.code).toMatch(/^MAI-[2-9A-HJ-NP-Z]{4}-[2-9A-HJ-NP-Z]{2}$/);

    const inv2Res = await handler.fetch(
      new Request("https://relay.example.workers.dev/api/owner/invites", {
        method: "POST",
        headers: { Authorization: `Bearer ${ownerToken}`, "Content-Type": "application/json" },
        body: JSON.stringify({ label: "小红" }),
      }),
      env,
      ctx,
    );
    expect(inv2Res.status).toBe(201);
    const inv2 = (await inv2Res.json()) as { code: string };
    expect(refreshCalls).toBe(0);
    expect(scoresCalls).toBe(scoresBeforeInvites);

    // 5. 兑换失败后同一个码仍可重试，且允许忽略大小写和首尾空格。
    const redeem1Request = new Request("https://relay.example.workers.dev/api/friends/redeem", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ code: ` ${inv1.code.toLowerCase()} ` }),
    });
    db.failNextInviteUpdate = true;
    const failedRedeem = await handler.fetch(redeem1Request.clone(), env, ctx);
    expect(failedRedeem.status).toBe(500);
    expect(db.viewers).toHaveLength(0);
    expect(db.invites[0].used_at).toBeNull();

    const redeem1Res = await handler.fetch(redeem1Request, env, ctx);
    expect(redeem1Res.status).toBe(200);
    const redeem1Body = await redeem1Res.text();
    expect(redeem1Body).not.toContain("upstream-access");
    const redeem1 = JSON.parse(redeem1Body) as { view_token: string; friend: { record_count: number; synced_at: number } };
    expect(redeem1.friend.record_count).toBe(0);
    expect(redeem1.friend.synced_at).toBe(0);
    expect(scoresCalls).toBe(0);

    // Second redemption of inv1 fails with 410
    const redeem1Again = await handler.fetch(
      new Request("https://relay.example.workers.dev/api/friends/redeem", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ code: inv1.code }),
      }),
      env,
      ctx,
    );
    expect(redeem1Again.status).toBe(410);

    // A2 redeems inv2
    const redeem2Res = await handler.fetch(
      new Request("https://relay.example.workers.dev/api/friends/redeem", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ code: inv2.code }),
      }),
      env,
      ctx,
    );
    const redeem2 = (await redeem2Res.json()) as { view_token: string };

    // 6. Force-expire cache and upstream token to verify rotation + persistence
    scoreCount = 150;
    db.grants[0].cached_at = 0;
    db.grants[0].expires_at = Date.now() - 5_000;

    const forceSummary = (viewToken: string) => handler.fetch(
      new Request("https://relay.example.workers.dev/api/friends/summary?force=1", {
        headers: { Authorization: `Bearer ${viewToken}` },
      }),
      env,
      ctx,
    );
    const refreshBeforeSummary = refreshCalls;
    const sum1Res = await forceSummary(redeem1.view_token);
    expect(sum1Res.status).toBe(200);
    const sum1 = (await sum1Res.json()) as { record_count: number; display_name: string };
    expect(sum1.record_count).toBe(150);
    expect(sum1.display_name).toBe("PlayerB");
    expect(refreshCalls).toBe(refreshBeforeSummary + 1);
    expect(scoresCalls).toBe(1);
    expect(db.grants[0].refresh_token_enc).not.toContain(currentRefresh);

    // Another viewer shares the same cache even when manually refreshing.
    scoreCount = 151;
    db.grants[0].cached_at = Date.now() - 30_000;
    const cachedSummary = await forceSummary(redeem2.view_token);
    expect(cachedSummary.status).toBe(200);
    expect((await cachedSummary.json() as { record_count: number }).record_count).toBe(150);

    db.grants[0].cached_at = Date.now() - 61_000;
    const refreshedSummary = await forceSummary(redeem2.view_token);
    expect(refreshedSummary.status).toBe(200);
    expect((await refreshedSummary.json() as { record_count: number }).record_count).toBe(151);

    // 7. B lists viewers and revokes only A1 (listing viewers checks auth without refreshing or fetching scores)
    const scoresBeforeViewers = scoresCalls;
    const refreshBeforeViewers = refreshCalls;
    const viewersRes = await handler.fetch(
      new Request("https://relay.example.workers.dev/api/owner/viewers", {
        headers: { Authorization: `Bearer ${ownerToken}` },
      }),
      env,
      ctx,
    );
    expect(refreshCalls).toBe(refreshBeforeViewers);
    expect(scoresCalls).toBe(scoresBeforeViewers);
    const viewersData = (await viewersRes.json()) as { viewers: Array<{ id: string; label: string }> };
    expect(viewersData.viewers).toHaveLength(2);
    const xiaoming = viewersData.viewers.find((v) => v.label === "小明")!;

    const revRes = await handler.fetch(
      new Request(`https://relay.example.workers.dev/api/owner/viewers/${xiaoming.id}`, {
        method: "DELETE",
        headers: { Authorization: `Bearer ${ownerToken}` },
      }),
      env,
      ctx,
    );
    expect(revRes.status).toBe(200);

    // A1 is blocked (403) while A2 continues to work (200)
    const a1After = await handler.fetch(
      new Request("https://relay.example.workers.dev/api/friends/summary", {
        headers: { Authorization: `Bearer ${redeem1.view_token}` },
      }),
      env,
      ctx,
    );
    expect(a1After.status).toBe(403);

    const a2After = await handler.fetch(
      new Request("https://relay.example.workers.dev/api/friends/summary", {
        headers: { Authorization: `Bearer ${redeem2.view_token}` },
      }),
      env,
      ctx,
    );
    expect(a2After.status).toBe(200);

    // GET /api/owner/me no longer triggers upstream auth checks or score fetches
    const refreshBeforeMe = refreshCalls;
    const scoresBeforeMe = scoresCalls;
    const meRes = await handler.fetch(
      new Request("https://relay.example.workers.dev/api/owner/me?check_authorization=1", {
        headers: { Authorization: `Bearer ${ownerToken}` },
      }),
      env,
      ctx,
    );
    expect(meRes.status).toBe(200);
    expect(refreshCalls).toBe(refreshBeforeMe);
    expect(scoresCalls).toBe(scoresBeforeMe);

    const listViewers = () => handler.fetch(
      new Request("https://relay.example.workers.dev/api/owner/viewers", {
        headers: { Authorization: `Bearer ${ownerToken}` },
      }),
      env,
      ctx,
    );
    const createInvite = () => handler.fetch(
      new Request("https://relay.example.workers.dev/api/owner/invites", {
        method: "POST",
        headers: { Authorization: `Bearer ${ownerToken}`, "Content-Type": "application/json" },
        body: JSON.stringify({ label: "测试" }),
      }),
      env,
      ctx,
    );

    const inviteCountBeforeErrors = db.invites.length;
    db.grants[0].expires_at = Date.now() - 5_000;
    refreshError = "invalid_client";
    const viewersClientError = await listViewers();
    expect(viewersClientError.status).toBe(502);
    expect((await viewersClientError.json() as { error: string }).error).toBe("upstream_token_failed");
    const inviteClientError = await createInvite();
    expect(inviteClientError.status).toBe(502);
    expect((await inviteClientError.json() as { error: string }).error).toBe("upstream_token_failed");
    expect(scoresCalls).toBe(scoresBeforeMe);

    refreshError = "invalid_grant";
    const viewersExpired = await listViewers();
    expect(viewersExpired.status).toBe(401);
    expect((await viewersExpired.json() as { error: string }).error).toBe("upstream_revoked");
    const inviteExpired = await createInvite();
    expect(inviteExpired.status).toBe(401);
    expect((await inviteExpired.json() as { error: string }).error).toBe("upstream_revoked");
    expect(db.invites.length).toBe(inviteCountBeforeErrors);
    expect(scoresCalls).toBe(scoresBeforeMe);

    // Revocation detected even when expires_at is still in the future (identity endpoint returns 401 -> refresh returns invalid_grant)
    db.grants[0].expires_at = Date.now() + 3_600_000;
    currentAccess = "revoked-on-upstream";
    const viewersRevokedUnexpired = await listViewers();
    expect(viewersRevokedUnexpired.status).toBe(401);
    expect((await viewersRevokedUnexpired.json() as { error: string }).error).toBe("upstream_revoked");
    expect(scoresCalls).toBe(scoresBeforeMe);

    const restart = await handler.fetch(
      new Request("https://relay.example.workers.dev/oauth/start/lxns"), env, ctx,
    );
    const retryState = new URL(restart.headers.get("Location")!).searchParams.get("state")!;
    refreshError = "";
    currentAccess = "upstream-access-reauth";
    const scoresBeforeReauth = scoresCalls;
    const reauthorized = await handler.fetch(
      new Request(`https://relay.example.workers.dev/oauth/callback/lxns?code=code-3&state=${retryState}`), env, ctx,
    );
    expect(reauthorized.status).toBe(200);
    expect(scoresCalls).toBe(scoresBeforeReauth);
    expect(db.grants).toHaveLength(1);
    expect(db.grants[0].record_count).toBe(151);
    const refreshAfterReauth = refreshCalls;
    expect((await listViewers()).status).toBe(200);
    expect((await createInvite()).status).toBe(201);
    expect(refreshCalls).toBe(refreshAfterReauth);
    expect(scoresCalls).toBe(scoresBeforeReauth);
    expect((await handler.fetch(
      new Request("https://relay.example.workers.dev/api/friends/summary", {
        headers: { Authorization: `Bearer ${redeem2.view_token}` },
      }), env, ctx,
    )).status).toBe(200);

    await flush();
  });

  it("rejects expired invite codes and supports diving_fish summary", async () => {
    const db = new FakeD1();
    const env = makeEnv(db);
    let recordCalls = 0;
    let dfRefreshCalls = 0;
    const fakeFetch: typeof fetch = async (input, init) => {
      const url = typeof input === "string" ? input : input.toString();
      if (url === "https://auth.diving-fish.com/oauth/token") {
        const body = new URLSearchParams(String(init?.body || ""));
        if (body.get("grant_type") === "authorization_code") {
          expect(body.get("code_verifier")).toBeTruthy();
        }
        if (body.get("grant_type") === "refresh_token") {
          dfRefreshCalls += 1;
        }
        return Response.json({
          access_token: "df-at",
          refresh_token: "df-rt",
          expires_in: 3600,
          scope: "openid profile prober.profile.read prober.records.read",
        });
      }
      if (url === "https://auth.diving-fish.com/oauth/userinfo") {
        return Response.json({
          sub: "1001",
          preferred_username: "fish_b",
          nickname: "水鱼B",
          name: "水鱼B",
        });
      }
      if (url === "https://www.diving-fish.com/api/maimaidxprober/player/records") {
        recordCalls += 1;
        return Response.json({
          username: "fish_b",
          nickname: "水鱼B",
          rating: 14900,
          records: [{ song_id: 1 }, { song_id: 2 }],
        });
      }
      throw new Error(`Unexpected URL: ${url}`);
    };
    const handler = createHandler(fakeFetch);
    const { ctx, flush } = makeCtx();

    const startRes = await handler.fetch(
      new Request("https://relay.example.workers.dev/oauth/start/diving_fish?mode=app"),
      env,
      ctx,
    );
    const dfAuthLocation = new URL(startRes.headers.get("Location")!);
    expect(dfAuthLocation.searchParams.get("code_challenge")).toBeTruthy();
    expect(dfAuthLocation.searchParams.get("code_challenge_method")).toBe("S256");
    expect(dfAuthLocation.searchParams.get("scope")).toContain("openid");
    expect(dfAuthLocation.searchParams.get("scope")).toContain("profile");
    const state = dfAuthLocation.searchParams.get("state")!;
    const cbRes = await handler.fetch(
      new Request(`https://relay.example.workers.dev/oauth/callback/diving_fish?code=df-code&state=${encodeURIComponent(state)}`),
      env,
      ctx,
    );
    expect(cbRes.status).toBe(200);
    expect(recordCalls).toBe(0);
    const dfHtml = await cbRes.text();
    const dfOwnerToken = decodeURIComponent(/owner_token=([^&"\\]+)/.exec(dfHtml)![1]);

    const invRes = await handler.fetch(
      new Request("https://relay.example.workers.dev/api/owner/invites", {
        method: "POST",
        headers: { Authorization: `Bearer ${dfOwnerToken}`, "Content-Type": "application/json" },
        body: JSON.stringify({ label: "测试" }),
      }),
      env,
      ctx,
    );
    const inv = (await invRes.json()) as { code: string };
    expect(dfRefreshCalls).toBe(0);
    expect(recordCalls).toBe(0);

    // Expire invite code
    db.invites[0].expires_at = Date.now() - 1;
    const redeemRes = await handler.fetch(
      new Request("https://relay.example.workers.dev/api/friends/redeem", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ code: inv.code }),
      }),
      env,
      ctx,
    );
    expect(redeemRes.status).toBe(410);
    await flush();
  });

  it("returns JSON health on root and supports multiple concurrent app owner sessions", async () => {
    const db = new FakeD1();
    const env = makeEnv(db);
    const fakeFetch: typeof fetch = async (input) => {
      const url = typeof input === "string" ? input : input.toString();
      if (url === "https://auth.diving-fish.com/oauth/token") {
        return Response.json({
          access_token: "df-at",
          refresh_token: "df-rt",
          expires_in: 3600,
        });
      }
      if (url === "https://auth.diving-fish.com/oauth/userinfo") {
        return Response.json({
          sub: "1002",
          preferred_username: "fish_multi",
          nickname: "水鱼多端",
          name: "水鱼多端",
        });
      }
      if (url === "https://www.diving-fish.com/api/maimaidxprober/player/records") {
        return Response.json({
          username: "fish_multi",
          nickname: "水鱼多端",
          rating: 15100,
          records: [{ song_id: 1 }],
        });
      }
      throw new Error(`Unexpected URL: ${url}`);
    };
    const handler = createHandler(fakeFetch);
    const { ctx, flush } = makeCtx();

    const rootRes = await handler.fetch(new Request("https://relay.example.workers.dev/"), env, ctx);
    expect(rootRes.status).toBe(200);
    expect(await rootRes.json()).toEqual({ service: "maimaidata-friend-relay", status: "ok" });

    // First device OAuth
    const dev1Start = await handler.fetch(
      new Request("https://relay.example.workers.dev/oauth/start/diving_fish?mode=app"),
      env,
      ctx,
    );
    const dev1State = new URL(dev1Start.headers.get("Location")!).searchParams.get("state")!;
    const dev1Cb = await handler.fetch(
      new Request(`https://relay.example.workers.dev/oauth/callback/diving_fish?code=c1&state=${encodeURIComponent(dev1State)}`),
      env,
      ctx,
    );
    const dev1Token = decodeURIComponent(/owner_token=([^&"\\]+)/.exec(await dev1Cb.text())![1]);

    // Second device OAuth for the same account
    const dev2Start = await handler.fetch(
      new Request("https://relay.example.workers.dev/oauth/start/diving_fish?mode=app"),
      env,
      ctx,
    );
    const dev2State = new URL(dev2Start.headers.get("Location")!).searchParams.get("state")!;
    const dev2Cb = await handler.fetch(
      new Request(`https://relay.example.workers.dev/oauth/callback/diving_fish?code=c2&state=${encodeURIComponent(dev2State)}`),
      env,
      ctx,
    );
    expect(dev2Cb.headers.get("Set-Cookie")).toBeNull();
    const dev2Token = decodeURIComponent(/owner_token=([^&"\\]+)/.exec(await dev2Cb.text())![1]);

    expect(db.ownerSessions).toHaveLength(2);
    expect(db.ownerSessions.every((s) => s.expires_at === 0)).toBe(true);

    // Both owner tokens still work
    const dev1Me = await handler.fetch(
      new Request("https://relay.example.workers.dev/api/owner/me", {
        headers: { Authorization: `Bearer ${dev1Token}` },
      }),
      env,
      ctx,
    );
    expect(dev1Me.status).toBe(200);

    const dev2Me = await handler.fetch(
      new Request("https://relay.example.workers.dev/api/owner/me", {
        headers: { Authorization: `Bearer ${dev2Token}` },
      }),
      env,
      ctx,
    );
    expect(dev2Me.status).toBe(200);

    // Unbind via device 1 invalidates both
    const delRes = await handler.fetch(
      new Request("https://relay.example.workers.dev/api/owner/grant", {
        method: "DELETE",
        headers: { Authorization: `Bearer ${dev1Token}` },
      }),
      env,
      ctx,
    );
    expect(delRes.status).toBe(200);

    const dev2After = await handler.fetch(
      new Request("https://relay.example.workers.dev/api/owner/me", {
        headers: { Authorization: `Bearer ${dev2Token}` },
      }),
      env,
      ctx,
    );
    expect(dev2After.status).toBe(401);
    await flush();
  });
});

describe("full friend scores", () => {
  for (const provider of ["lxns", "diving_fish"] as const) {
    it(`returns only authorized minimal raw ${provider} scores, preserves summaries and rejects malformed snapshots`, async () => {
      const { encryptSecret, sha256Hex } = await import("../src/crypto");
      const db = new FakeD1();
      const env = makeEnv(db);
      const uid = provider === "lxns" ? "123456" : "fish_scores";
      const viewToken = "vw_sample_test_only";
      const otherToken = "vw_other_test_only";
      const timestamp = Date.now();
      db.grants.push({
        id: "grant", provider, upstream_uid: uid, display_name: "Friend", identifier: uid,
        rating: 15000, record_count: 2, owner_token_hash: await sha256Hex("owner_fake"),
        access_token_enc: await encryptSecret("upstream_access_secret", env.TOKEN_ENC_KEY!),
        refresh_token_enc: "", scope: "", expires_at: timestamp + 3600000, refreshing_until: 0,
        cached_summary_json: JSON.stringify({ provider, display_name: "Friend", identifier: uid, rating: 15000, record_count: 2, synced_at: timestamp }),
        cached_at: timestamp, created_at: timestamp, updated_at: timestamp,
      });
      for (const [id, token] of [["viewer", viewToken], ["other", otherToken]]) {
        db.viewers.push({id, grant_id:"grant", label:"", view_token_hash:await sha256Hex(token), created_at:timestamp,last_used_at:0,revoked_at:null});
      }
      let requests = 0;
      let broken = false;
      let revokeDuringFetch = false;
      // 暂停第一份上游响应，以验证第二个查看者会受同一个账号的锁限制。
      let firstFetchStarted!: () => void;
      let completeFirstFetch!: () => void;
      const firstFetchReady = new Promise<void>((resolve) => { firstFetchStarted = resolve; });
      const firstFetchPending = new Promise<void>((resolve) => { completeFirstFetch = resolve; });
      const raw = [
        { id: 411, song_id: 411, type: "standard", level_index: 3, achievements: 99.1, title: "A", song_name: "A", dxScore: 100 },
        { id: 411, song_id: 10411, type: "dx", level_index: 3, achievements: 100.5, title: "A", song_name: "A", dx_score: 101 },
        { id: 411, song_id: 10411, type: "dx", level_index: 4, achievements: 98.2, title: "A", song_name: "A" },
        { id: 100001, song_id: 100001, type: "utage", level_index: 5, achievements: 98.1, title: "U", song_name: "U" },
      ];
      const fakeFetch: typeof fetch = async (input) => {
        const url = String(input);
        if (url.endsWith("/player") && provider === "lxns") {
          return Response.json({ success: true, code: 200, data: { friend_code: 123456, name: "Friend", rating: 15000 }});
        }
        if (!url.endsWith("/scores") && !url.endsWith("/records")) throw new Error("Unexpected test path");
        requests++;
        if (requests === 1) {
          firstFetchStarted();
          await firstFetchPending;
        }
        if (revokeDuringFetch) db.viewers.find(v => v.id === "viewer")!.revoked_at = Date.now();
        if (provider === "lxns") return Response.json({ success: true, code: 200, data: broken ? null : raw });
        return Response.json({ username: uid, nickname: "Friend", rating: 15000, records: broken ? null : raw });
      };
      const handler = createHandler(fakeFetch);
      const {ctx,flush} = makeCtx();
      const request = (endpoint: string, token = viewToken) => handler.fetch(new Request(
        `https://relay.example.workers.dev/api/friends/${endpoint}`,
        {headers: {Authorization: `Bearer ${token}`}}
      ),env,ctx);
      // A legacy cached summary is not treated as a full (empty) score snapshot.
      const first = request("records");
      await Promise.race([firstFetchReady, first.then(() => { throw new Error("First refresh never reached upstream"); })]);
      const viewer = db.viewers.find((v) => v.id === "viewer")!;
      try {
        expect(viewer.records_next_refresh_at ?? 0).toBe(0);
        const concurrent = await request("records", otherToken);
        expect(concurrent.status).toBe(429);
        expect(concurrent.headers.get("Retry-After")).toBe("3");
        expect((await concurrent.json() as { error: string }).error).toBe("records_refresh_in_progress");
        expect(requests).toBe(1);
      } finally {
        completeFirstFetch();
      }
      const response = await first;
      expect(response.status).toBe(200);
      const payload = await response.json() as { record_count:number;records:any[];synced_at:number };
      expect(payload.record_count).toBe(4);
      const dxId = provider === "lxns" ? 411 : 10411;
      expect(payload.records.map(x => [x.song_id,x.type,x.level_index,x.achievements])).toEqual([
        [411,"standard",3,99.1],[dxId,"dx",3,100.5],[dxId,"dx",4,98.2],[100001,"utage",5,98.1]
      ]);
      expect(Object.keys(payload.records[0]).sort()).toEqual(["achievements","level_index","song_id","type"]);
      expect(JSON.stringify(payload)).not.toContain("upstream_access_secret");
      expect(db.grants[0].cached_summary_json).not.toContain('"achievements"');
      expect(db.grants[0].cached_summary_json).not.toContain("records_enc");
      expect(requests).toBe(1);
      expect(viewer.records_next_refresh_at).toBeGreaterThanOrEqual(payload.synced_at + 60_000);
      // 强制刷新也要等冷却，且不会再次请求上游。
      const cooldown = await request("records?force=1");
      expect(cooldown.status).toBe(429);
      expect(Number(cooldown.headers.get("Retry-After"))).toBeGreaterThan(0);
      expect(Number(cooldown.headers.get("Retry-After"))).toBeLessThanOrEqual(60);
      expect((await cooldown.json() as { error: string }).error).toBe("records_refresh_cooldown");
      expect(requests).toBe(1);
      // Each viewer fetches on demand; only the existing summary is cached, not full scores.
      expect((await (await request("records",otherToken)).json() as any).records).toHaveLength(4);
      const summary = await (await request("summary")).json() as Record<string,unknown>;
      expect(summary.records).toBeUndefined();
      expect(summary.records_enc).toBeUndefined();
      expect(requests).toBe(2);
      expect((await request("records","wrong")).status).toBe(401);
      db.grants[0].cached_at = 0;
      const expiredCooldown = Date.now() - 1;
      viewer.records_next_refresh_at = expiredCooldown;
      broken = true;
      const bad = await request("records?force=1");
      expect(bad.status).toBe(502);
      expect(db.grants[0].record_count).toBe(4);
      expect(viewer.records_next_refresh_at).toBe(expiredCooldown);
      broken = false;
      revokeDuringFetch = true;
      expect((await request("records?force=1")).status).toBe(403);
      expect(viewer.records_next_refresh_at).toBe(expiredCooldown);
      expect((await request("records?force=1")).status).toBe(403);
      db.viewers.find((v) => v.id === "other")!.records_next_refresh_at = Date.now() - 1;
      const other = await request("records",otherToken);
      expect(other.status).toBe(200);
      expect((await other.json() as any).records).toHaveLength(4);
      await flush();
    });
  }
});

it("retains the raw provider ID/type and distinguishes a valid empty list from malformed records", async () => {
  const { extractFriendRecords } = await import("../src/upstream");
  const raw = [
    { song_id: 10411, type: "DX", level_index: 3, achievements: 99, dxScore: 100 },
    { song_id: 10411, type: "DX", level_index: 3, achievements: 100.5 },
    { song_id: 411, type: "SD", level_index: 3, achievements: 98 },
  ];
  expect(extractFriendRecords("diving_fish", raw)).toEqual([
    { song_id: 10411, type: "DX", level_index: 3, achievements: 99 },
    { song_id: 10411, type: "DX", level_index: 3, achievements: 100.5 },
    { song_id: 411, type: "SD", level_index: 3, achievements: 98 },
  ]);
  expect(extractFriendRecords("diving_fish", [])).toEqual([]);
  expect(() => extractFriendRecords("diving_fish", [{song_id: 10411, type: "DX", level_index: 3}])).toThrow();
});
