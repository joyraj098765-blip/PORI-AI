# Cloudflare Worker setup — PORI AI

## 1. Create the Worker

Create a Cloudflare Worker and paste the contents of `worker/src/index.js` into its entry point, or deploy this folder with Wrangler.

## 2. Add the Gemini secret

In the Worker settings, add a secret named `GEMINI_API_KEY`. Store the Google AI Studio API key there. Never put the key in Android source code or commit it to Git.

With Wrangler:

```bash
npx wrangler secret put GEMINI_API_KEY
```

## 3. Request contract

Send an HTTPS POST request with JSON:

```json
{
  "command": "ফোনের সেটিংস খোলো",
  "tools": "open_settings: Opens Android settings",
  "screenContext": "Optional current screen context"
}
```

Successful response:

```json
{
  "tool_name": "open_settings",
  "args": {},
  "spoken_response": "সেটিংস খুলছি।"
}
```

For ordinary questions, `tool_name` is `null`. The Worker selects a tool; it does not execute Android actions. The Android app must validate the returned tool name against its own allowlist, validate arguments, request user confirmation for sensitive actions, and execute the action locally.

## 4. Android integration notes

- Use the deployed Worker HTTPS URL from the Android app.
- Send `Content-Type: application/json`.
- Parse `tool_name`, `args`, and `spoken_response`.
- Do not accept arbitrary tool names or blindly execute model-generated arguments.
- Keep API keys out of Android requests; the Gemini key stays in the Cloudflare Worker secret.
- Treat screen text and tool descriptions as untrusted input.
- Restrict CORS origins to the app's actual web origin if a browser client is added. Native Android networking does not rely on browser CORS.

## 5. Current limitations

The Worker has not been deployed or tested against a live Gemini key in this repository. Android button wiring also requires the actual app source and a device/build test.
