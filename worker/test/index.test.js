import test, { afterEach } from "node:test";
import assert from "node:assert/strict";
import worker from "../src/index.js";

const originalFetch = globalThis.fetch;
afterEach(() => {
  globalThis.fetch = originalFetch;
});

function request(body, token = "test-token") {
  return new Request("https://pori-worker.test/", {
    method: "POST",
    headers: { Authorization: `Bearer ${token}`, "Content-Type": "application/json" },
    body
  });
}

test("rejects requests without a valid bearer token", async () => {
  const response = await worker.fetch(request(JSON.stringify({ command: "hello" }), "wrong"), {
    PORI_AGENT_TOKEN: "test-token"
  });
  assert.equal(response.status, 401);
});

test("rejects oversized request bodies before parsing", async () => {
  const response = await worker.fetch(request(JSON.stringify({ command: "x".repeat(70_000) })), {
    PORI_AGENT_TOKEN: "test-token"
  });
  assert.equal(response.status, 413);
});

test("uses the supported Gemini Flash-Lite model for agent routing", async () => {
  let requestedUrl = "";
  globalThis.fetch = async (url) => {
    requestedUrl = String(url);
    return new Response(JSON.stringify({
      candidates: [{
        content: {
          parts: [{
            text: JSON.stringify({
              tool_name: null,
              args: {},
              spoken_response: "হ্যালো!"
            })
          }]
        }
      }]
    }), { status: 200, headers: { "Content-Type": "application/json" } });
  };

  const response = await worker.fetch(request(JSON.stringify({ command: "হ্যালো" })), {
    PORI_AGENT_TOKEN: "test-token",
    GEMINI_API_KEY: "unit-test-key"
  });
  const result = await response.json();

  assert.equal(response.status, 200);
  assert.match(requestedUrl, /models\/gemini-3\.5-flash-lite:generateContent$/);
  assert.equal(result.spoken_response, "হ্যালো!");
});
