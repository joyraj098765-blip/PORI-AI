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

For normal questions, `tool_name` is `null`. The Worker only selects a tool; it does not execute Android actions.

## Android safety boundary

The app accepts only these locally implemented tool names:

- `open_web`: opens an HTTPS URL in the browser after confirmation.
- `dial_number`: opens the dialer; it does not place a call.
- `compose_sms`: opens the SMS composer; it does not send a message.
- `compose_email`: opens an email draft.
- `open_maps`: opens a map search.

Every selected action is shown in an Android confirmation dialog. Unknown tools and missing arguments are rejected. Android validates inputs before opening the target app.

## Antigravity autonomous tasks

PORI also exposes Google's managed Antigravity agent through the same authenticated Worker. This is a separate task-execution path; it does not replace the existing fast Gemini router or the Android confirmation flow.

Start a task:

```http
POST /autonomous
Authorization: Bearer <PORI_AGENT_TOKEN>
Content-Type: application/json

{"task":"Write a Python script that creates fibonacci.txt with the first 20 Fibonacci numbers, then read and print the file."}
```

The Worker starts `antigravity-preview-09-2026` in a Google-hosted remote Linux environment with background execution and returns an `interaction_id`, `environment_id`, and `status`.

Check progress:

```http
GET /autonomous/<interaction_id>
Authorization: Bearer <PORI_AGENT_TOKEN>
```

When status becomes `completed`, read `output_text`. To continue working in the same sandbox with its files intact, start another task and include both `previous_interaction_id` and `environment_id` from the completed interaction:

```json
{
  "task": "Read fibonacci.txt and also create a short README for it.",
  "previous_interaction_id": "<previous interaction ID>",
  "environment_id": "<environment ID>"
}
```

The existing `GEMINI_API_KEY` Worker secret is reused. No new API key or Android-side Gemini key is needed. The Android app UI does not yet expose this task endpoint; this backend step must be deployed and tested before enabling it in the app. Agent sandbox tasks can execute code and access the web, so only submit tasks you intend to authorize. Do not send passwords, private tokens, or other secrets as task input.

## Remaining verification

After deployment, enter the Worker URL and bearer token in app Settings, make a normal agent request, and test each supported action on a physical Android device. A successful GitHub deployment alone does not prove live Gemini routing or device behavior; those checks must be performed separately.
