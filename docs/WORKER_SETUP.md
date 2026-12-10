# Cloudflare Worker setup — PORI AI Agent

## 1. Deploy the Worker

From the repository root, enter the Worker folder and deploy with Wrangler (or create a Worker in the Cloudflare dashboard and paste `worker/src/index.js`):

```bash
cd worker
npx wrangler deploy
```

Copy the deployed HTTPS URL (for example, `https://pori-ai-agent.<your-subdomain>.workers.dev`).

## 2. Configure both secrets

The Worker requires two Cloudflare secrets. Never commit either secret to Git or put the Gemini API key in Android.

Run these commands from inside the `worker/` folder:

```bash
npx wrangler secret put GEMINI_API_KEY
npx wrangler secret put PORI_AGENT_TOKEN
npx wrangler deploy
```

- `GEMINI_API_KEY`: Google AI Studio Gemini API key.
- `PORI_AGENT_TOKEN`: a long random access token that you also enter in PORI AI Settings. Generate one locally, for example with `openssl rand -hex 32`.

The Worker rejects requests without the matching bearer token.

## 3. Connect the Android app

Open PORI AI → Settings and enter:

1. **PORI Agent Worker HTTPS URL**: the deployed Worker URL.
2. **PORI Agent Worker Access Token**: the exact value used for the `PORI_AGENT_TOKEN` Cloudflare secret.

Save Settings. The token is stored encrypted with Android Keystore. The Gemini API key remains in Cloudflare and is not sent from Android to the Worker.

## 4. Agent request and response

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

## 5. Android safety boundary

The app accepts only these locally implemented tool names:

- `open_web`: opens an HTTPS URL in the browser after confirmation.
- `dial_number`: opens the dialer; it does not place a call.
- `compose_sms`: opens the SMS composer; it does not send a message.
- `compose_email`: opens an email draft.
- `open_maps`: opens a map search.

Every selected action is shown in an Android confirmation dialog. Unknown tools and missing arguments are rejected. Android validates the URL, phone number, email address, and other inputs before opening the target app.

## 6. Remaining deployment and verification

The Android code is connected to the Worker contract, but the Worker still needs deployment, both Cloudflare secrets, and the deployed URL/token entered in app Settings. A live Gemini request and a physical-device action test are still required before calling the agent production-ready.
