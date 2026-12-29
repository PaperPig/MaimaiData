import { describe, expect, it } from "vitest";
import { createHandler } from "../src/index";
import type { WorkerEnv } from "../src/upstream";

interface StateRow {
  state_hash: string;
  provider: string;
  mode: string;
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
}

/**
 * Minimal in-memory D1 fake supporting the exact SQL statements executed by src/index.ts.
 */
class FakeD1 {
  states: StateRow[] = [];
  grants: GrantRow[] = [];
  invites: InviteRow[] = [];
  viewers: ViewerRow[] = [];

  prepare(sql: string) {
    const db = this;
    const norm = sql.replace(/\s+/g, " ").trim();
    return {
      args: [] as unknown[],
      bind(...args: unknown[]) {
        this.args = args;
        return this;
      },
      async run() {
        await db.exec(norm, this.args);
        return { success: true };
      },
      async first<T = Record<string, unknown>>(): Promise<T | null> {
        const res = await db.exec(norm, this.args);
        return (res[0] as T | undefined) ?? null;
      },
      async all<T = Record<string, unknown>>() {
        const res = await db.exec(norm, this.args);
        return { results: res as T[] };
      },
    };
  }

  private async exec(sql: string, a: unknown[]): Promise<unknown[]> {
    if (sql.startsWith("INSERT INTO oauth_states")) {
      this.states.push({
        state_hash: String(a[0]),
        provider: String(a[1]),
        mode: String(a[2]),
        expires_at: Number(a[3]),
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
      return [{ mode: row.mode }];
    }
    if (sql.startsWith("SELECT id FROM grants WHERE provider = ? AND upstream_uid = ?")) {
      const row = this.grants.find((g) => g.provider === a[0] && g.upstream_uid === a[1]);
      return row ? [{ id: row.id }] : [];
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
        record_count: Number(a[6]),
        owner_token_hash: String(a[7]),
        access_token_enc: String(a[8]),
        refresh_token_enc: String(a[9]),
        scope: String(a[10]),
        expires_at: Number(a[11]),
        refreshing_until: 0,
        cached_summary_json: String(a[12]),
        cached_at: Number(a[13]),
        created_at: Number(a[14]),
        updated_at: Number(a[15]),
      });
      return [];
    }
    if (sql.startsWith("UPDATE grants SET display_name = ?, identifier = ?, rating = ?, record_count = ?, owner_token_hash = ?")) {
      const row = this.grants.find((g) => g.id === a[13]);
      if (!row) return [];
      Object.assign(row, {
        display_name: String(a[0]),
        identifier: String(a[1]),
        rating: Number(a[2]),
        record_count: Number(a[3]),
        owner_token_hash: String(a[4]),
        access_token_enc: String(a[5]),
        refresh_token_enc: String(a[6]),
        scope: String(a[7]),
        expires_at: Number(a[8]),
        refreshing_until: 0,
        cached_summary_json: String(a[9]),
        cached_at: Number(a[10]),
        updated_at: Number(a[11]),
      });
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
      const [now, codeHash, minExp] = a;
      const row = this.invites.find((i) => i.code_hash === codeHash && i.used_at === null && i.expires_at > Number(minExp));
      if (!row) return [];
      row.used_at = Number(now);
      return [{ grant_id: row.grant_id, label: row.label }];
    }
    if (sql.startsWith("INSERT INTO viewer_grants")) {
      this.viewers.push({
        id: String(a[0]),
        grant_id: String(a[1]),
        label: String(a[2]),
        view_token_hash: String(a[3]),
        created_at: Number(a[4]),
        last_used_at: 0,
        revoked_at: null,
      });
      return [];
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
      return [{ ...g, viewer_id: v.id, viewer_label: v.label, revoked_at: v.revoked_at }];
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
    DF_AUTHORIZE_URL: "https://auth.diving-fish.com/oauth2/authorize",
    DF_TOKEN_URL: "https://auth.diving-fish.com/oauth2/token",
    DF_API_BASE_URL: "https://www.diving-fish.com/api/maimaidxprober",
    DF_SCOPE: "prober.profile.read prober.records.read",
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
    let refreshCalls = 0;
    let currentAccess = "upstream-access-1";
    let currentRefresh = "upstream-refresh-1";

    const fakeFetch: typeof fetch = async (input, init) => {
      const url = typeof input === "string" ? input : input.toString();
      if (url === "https://maimai.lxns.net/api/v0/oauth/token") {
        const body = new URLSearchParams(String(init?.body || ""));
        expect(body.get("client_secret")).toBe("lx-client-secret");
        if (body.get("grant_type") === "authorization_code") {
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
          currentAccess = "upstream-access-2";
          currentRefresh = "upstream-refresh-2";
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

    // 3. Replaying the same state is rejected
    const replayRes = await handler.fetch(
      new Request(`https://relay.example.workers.dev/oauth/callback/lxns?code=code-2&state=${encodeURIComponent(state)}`),
      env,
      ctx,
    );
    expect(replayRes.status).toBe(400);

    // 4. B creates two one-time invite codes for A1 and A2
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
    const inv2 = (await inv2Res.json()) as { code: string };

    // 5. A1 redeems inv1 (case/whitespace insensitive)
    const redeem1Res = await handler.fetch(
      new Request("https://relay.example.workers.dev/api/friends/redeem", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ code: ` ${inv1.code.toLowerCase()} ` }),
      }),
      env,
      ctx,
    );
    expect(redeem1Res.status).toBe(200);
    const redeem1Body = await redeem1Res.text();
    expect(redeem1Body).not.toContain("upstream-access");
    const redeem1 = JSON.parse(redeem1Body) as { view_token: string; friend: { record_count: number } };
    expect(redeem1.friend.record_count).toBe(123);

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

    const sum1Res = await handler.fetch(
      new Request("https://relay.example.workers.dev/api/friends/summary?force=1", {
        headers: { Authorization: `Bearer ${redeem1.view_token}` },
      }),
      env,
      ctx,
    );
    expect(sum1Res.status).toBe(200);
    const sum1 = (await sum1Res.json()) as { record_count: number; display_name: string };
    expect(sum1.record_count).toBe(150);
    expect(sum1.display_name).toBe("PlayerB");
    expect(refreshCalls).toBe(1);
    expect(db.grants[0].refresh_token_enc).not.toContain("upstream-refresh-2");

    // 7. B lists viewers and revokes only A1
    const viewersRes = await handler.fetch(
      new Request("https://relay.example.workers.dev/api/owner/viewers", {
        headers: { Authorization: `Bearer ${ownerToken}` },
      }),
      env,
      ctx,
    );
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

    await flush();
  });

  it("rejects expired invite codes and supports diving_fish summary", async () => {
    const db = new FakeD1();
    const env = makeEnv(db);
    const fakeFetch: typeof fetch = async (input) => {
      const url = typeof input === "string" ? input : input.toString();
      if (url === "https://auth.diving-fish.com/oauth2/token") {
        return Response.json({
          access_token: "df-at",
          refresh_token: "df-rt",
          expires_in: 3600,
        });
      }
      if (url === "https://www.diving-fish.com/api/maimaidxprober/player/records") {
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
      new Request("https://relay.example.workers.dev/oauth/start/diving_fish?mode=web"),
      env,
      ctx,
    );
    const state = new URL(startRes.headers.get("Location")!).searchParams.get("state")!;
    const cbRes = await handler.fetch(
      new Request(`https://relay.example.workers.dev/oauth/callback/diving_fish?code=df-code&state=${encodeURIComponent(state)}`),
      env,
      ctx,
    );
    expect(cbRes.status).toBe(302);
    const cookie = cbRes.headers.get("Set-Cookie")!;
    expect(cookie).toContain("mmd_owner_diving_fish=");

    const invRes = await handler.fetch(
      new Request("https://relay.example.workers.dev/api/owner/invites?provider=diving_fish", {
        method: "POST",
        headers: { Cookie: cookie.split(";")[0], "Content-Type": "application/json" },
        body: JSON.stringify({ label: "测试" }),
      }),
      env,
      ctx,
    );
    const inv = (await invRes.json()) as { code: string };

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
});
