# MaimaiData Friend Relay Worker

Cloudflare Workers + D1 light backend implementing the OAuth relay flow:
- Friend B authorizes once via LXNS / Diving-Fish OAuth (`client_secret` stays in Worker secrets).
- Worker stores encrypted upstream tokens in D1 and never returns them to any client.
- Friend B creates a 10-minute one-time invite code (`MAI-XXXX-XX`).
- Viewer A redeems the code for a dedicated read-only `view_token` to refresh Friend B's latest summary.
- Friend B can revoke individual viewers without touching upstream OAuth authorizations.

## Setup & Deploy

```bash
cd friend-relay-worker
npm install
npx wrangler login
npx wrangler d1 create maimaidata-friend-relay
```

Put the returned `database_id` into `wrangler.jsonc` (`d1_databases[0].database_id`), and set your OAuth `LXNS_CLIENT_ID` / `DF_CLIENT_ID` in `wrangler.jsonc` (`vars`).

```bash
npx wrangler d1 migrations apply maimaidata-friend-relay --remote
npx wrangler secret put TOKEN_ENC_KEY
npx wrangler secret put LXNS_CLIENT_SECRET
npx wrangler secret put DF_CLIENT_SECRET
npx wrangler deploy
```

## OAuth Callback URLs

Deployed custom domain: `https://maimai-oauth.pppg.site`

Register these HTTPS callbacks in each developer console:
- LXNS: `https://maimai-oauth.pppg.site/oauth/callback/lxns`
- Diving-Fish: `https://maimai-oauth.pppg.site/oauth/callback/diving_fish`

When changing the custom domain later, update `routes` in `wrangler.jsonc`, the callback URLs in both developer consoles, and `FriendStore.DEFAULT_RELAY_BASE_URL` in the Android app.

## Full friend score synchronization

- A viewer calls `GET /api/friends/records?force=1` with the existing read-only `view_token`. The response keeps summary fields and adds a complete `records` array of provider `song_id`, `type`, `level_index` and `achievements`. Missing records are an error, not an empty snapshot.
- The Worker does not persist complete scores. D1 migration `0004_friend_records_refresh.sql` adds a 60-second cooldown per viewing grant and a shared lock for concurrent full score refreshes of the same upstream account. Apply this migration before deploying a Worker that uses these columns.
- The cooldown starts when the Worker has a complete, valid score snapshot and confirms the viewing grant is still active. Failed upstream requests do not start a cooldown. Requests during the cooldown or another fetch return HTTP 429 with `Retry-After`, including `force=1`. The app keeps the last successful scores and shows when to retry.
- The Android client uses its existing local song catalogue to resolve each provider record to an actual local unique song ID and difficulty. Unmatched charts are skipped, never guessed from titles. The local private database stores only `friend_id`, `song_id`, `level_index`, and integer `achievement` (percent × 10,000). The first three are the primary key.
- Adding or refreshing a friend fetches and transactionally replaces that friend's mapped results. Song detail ranks the local records, no network request. Explicit authorization failure clears that friend's local cache when detected; offline cached data cannot be remotely erased before the client reconnects.
- Deploy the Worker update before installing a client that requires the new endpoint. Existing OAuth grants and invite codes remain compatible with the original read-only scores authorization.
