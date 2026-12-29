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

Register these HTTPS callbacks in each developer console (replace with your Worker domain):
- LXNS: `https://<your-worker>.workers.dev/oauth/callback/lxns`
- Diving-Fish: `https://<your-worker>.workers.dev/oauth/callback/diving_fish`

When using a custom domain later, update the callback URLs and the relay base URL in the Android app.
