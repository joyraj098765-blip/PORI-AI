# Cloudflare Worker setup — PORI AI Agent

## Automated deployment (recommended)

The repository includes a GitHub Actions workflow at `.github/workflows/deploy-worker.yml`. It deploys the Worker when files under `worker/` change on `main`, or when manually started from the repository's **Actions** tab.

Before the first run, add these four **Repository Actions secrets** in GitHub → Settings → Secrets and variables → Actions → New repository secret:

| Secret name | Value |
| --- | --- |
| `CLOUDFLARE_API_TOKEN` | Cloudflare API token with permission to edit/deploy Workers for the target account |
| `CLOUDFLARE_ACCOUNT_ID` | Cloudflare account ID |
| `GEMINI_API_KEY` | Google AI Studio Gemini API key |
| `PORI_AGENT_TOKEN` | A long random bearer token generated locally (for example, `openssl rand -hex 32`) |

Optional media-provider secrets (add only when you want to use that provider):

| Secret name | Value |
| --- | --- |
| `HIGGSFIELD_API_KEY` | Complete API key from https://open.higgsfield.ai/api-keys |
| `HEYGEN_API_KEY` | API key from https://platform.heygen.com/api-keys |
| `DESCRIPT_API_KEY` | API token from Descript Settings → API tokens |

These three secrets are optional for deployment. The Worker keeps them server-side and never returns them to Android. If a secret is absent, the corresponding media action returns a clear configuration error. The Android client must call the authenticated Worker endpoint; do not call these paid media APIs directly from the APK.

Do not paste these values into chat, commit them to Git, or put the Gemini key in Android. The workflow sends the Gemini key and bearer token directly to Cloudflare as encrypted Worker secrets; it does not print their values.

Then open **Actions → Deploy PORI AI Worker → Run workflow**. A successful run means Wrangler reported a successful deployment and both Worker secrets were uploaded. The Worker URL is based on the Worker name in `wrangler.toml` and your Cloudflare Workers subdomain, typically `https://pori-ai-agent.<your-subdomain>.workers.dev`.

## Manual deployment alternative

From the repository root:

```bash
cd worker
npx wrangler deploy
npx wrangler secret put GEMINI_API_KEY
npx wrangler secret put PORI_AGENT_TOKEN
```

## Connect the Android app

Open PORI AI → Settings and enter:

1. **PORI Agent Worker HTTPS URL**: the deployed Worker URL.
2. **PORI Agent Worker Access Token**: the exact value used for the `PORI_AGENT_TOKEN` GitHub secret.

Save Settings. The token is stored encrypted with Android Keystore. The Gemini API key remains in Cloudflare and is not sent from Android to the Worker.

## Agent request and response

The Android app sends an HTTPS POST request with an Authorization bearer token and JSON body:

```json
{
  "command": "ওয়েবসাইট example.com খোলো",
  "tools": "open_web: args.url; dial_number: args.phone; compose_sms: args.phone; compose_email: args.to; open_maps: args.query"
}
```

The Worker returns:

```json
{
  "tool_name": "open_web",
  "args": { "url": "https://example.com" },
  "spoken_response": "ওয়েবসাইটটি খুলতে প্রস্তুত।"
}
```

For normal questions, `tool_name` is `null`. The Worker only selects a tool; it does not execute Android actions. Authenticated media requests use a separate `media_action` field and are proxied server-side to Higgsfield, HeyGen, or Descript. Supported actions are `higgsfield_create` / `higgsfield_status`, `heygen_create` / `heygen_status` and `heygen_avatar_create` / `heygen_avatar_status`, and `descript_import` / `descript_edit` / `descript_status`. Provider API keys remain Cloudflare secrets.

## Android safety boundary

The app accepts only these locally implemented tool names:

- `open_web`: opens an HTTPS URL in the browser after confirmation.
- `dial_number`: opens the dialer; it does not place a call.
- `compose_sms`: opens the SMS composer; it does not send a message.
- `compose_email`: opens an email draft.
- `open_maps`: opens a map search.

Every selected action is shown in an Android confirmation dialog. Unknown tools and missing arguments are rejected. Android validates inputs before opening the target app.

## Remaining verification

After deployment, enter the Worker URL and bearer token in app Settings, make a normal agent request, and test each supported action on a physical Android device. A successful GitHub deployment alone does not prove live Gemini routing or device behavior; those checks must be performed separately.
