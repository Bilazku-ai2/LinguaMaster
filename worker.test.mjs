import test from "node:test";
import assert from "node:assert/strict";
import crypto from "node:crypto";
import worker from "./worker.js";

const PROJECT_ID = "gen-lang-client-0969845568";
const PROJECT_NUMBER = "186326017335";
const FIREBASE_APP_ID = "1:186326017335:android:92cc905907e39e4c1fe6b2";
const AUTH_JWKS_URL =
  "https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com";
const APP_CHECK_JWKS_URL =
  "https://firebaseappcheck.googleapis.com/v1/jwks";
const GROQ_URL = "https://api.groq.com/openai/v1/chat/completions";
const OPENROUTER_URL = "https://openrouter.ai/api/v1/chat/completions";

const { publicKey, privateKey } = crypto.generateKeyPairSync("rsa", {
  modulusLength: 2048
});
const publicJwk = {
  ...publicKey.export({ format: "jwk" }),
  kid: "test-kid-1",
  use: "sig",
  alg: "RS256"
};

function base64Url(input) {
  return Buffer.from(input)
    .toString("base64")
    .replace(/\+/g, "-")
    .replace(/\//g, "_")
    .replace(/=+$/g, "");
}

function signJwt(payload) {
  const header = base64Url(JSON.stringify({
    alg: "RS256",
    typ: "JWT",
    kid: "test-kid-1"
  }));
  const claims = base64Url(JSON.stringify(payload));
  const signingInput = `${header}.${claims}`;
  const signer = crypto.createSign("RSA-SHA256");
  signer.update(signingInput);
  const signature = base64Url(signer.sign(privateKey));
  return `${signingInput}.${signature}`;
}

function createTokens() {
  const now = Math.floor(Date.now() / 1000);
  const idToken = signJwt({
    iss: `https://securetoken.google.com/${PROJECT_ID}`,
    aud: PROJECT_ID,
    sub: "user-test-123",
    iat: now - 10,
    exp: now + 3600,
    auth_time: now - 10
  });
  const appCheckToken = signJwt({
    iss: `https://firebaseappcheck.googleapis.com/${PROJECT_NUMBER}`,
    aud: [`projects/${PROJECT_NUMBER}`],
    sub: FIREBASE_APP_ID,
    iat: now - 10,
    exp: now + 3600
  });
  return { idToken, appCheckToken };
}

function createEnv() {
  return {
    GROQ_API_KEY: "gsk_test_secret_groq_value_12345",
    GROQ_MODEL: "llama-3.3-70b-versatile",
    GROQ_FREE_MODEL_CONFIRMED: "true",
    OPENROUTER_API_KEY: "sk-or-v1-test_secret_openrouter_value_67890"
  };
}

function validTranslationPayload() {
  return JSON.stringify({
    original_text: "Good morning",
    detected_language: "English",
    target_language: "Tagalog",
    translated_text: "Magandang umaga",
    literal_translation: "Good morning",
    explanation_of_meaning: "A polite morning greeting.",
    confidence_level: "High",
    ambiguity_warning: null,
    alternative_translations: [],
    grammar_notes: [],
    important_vocabulary: [],
    reference_sources: [],
    verification_checks: {
      language_identification: "Checked",
      context_analysis: "Checked",
      meaning_preservation: "Checked",
      grammar_validation: "Checked",
      naturalness_assessment: "Checked",
      consistency_validation: "Checked"
    }
  });
}

function createTranslateRequest(overrides = {}) {
  const { idToken, appCheckToken } = createTokens();
  const body = {
    text: "Good morning",
    direction: "EN_TO_TL",
    source_language: "en",
    target_language: "tl",
    register: "Balanced / Context-Appropriate",
    routing_mode: "manual",
    preferred_provider: "groq",
    free_models_only: true,
    provider_chain: ["groq"],
    ...overrides
  };

  return new Request("https://linguamaster-ai-gateway.example/v1/translate", {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      Authorization: `Bearer ${idToken}`,
      "X-Firebase-AppCheck": appCheckToken
    },
    body: JSON.stringify(body)
  });
}

async function withMockedRuntime(upstreamHandler, fn) {
  const originalFetch = globalThis.fetch;
  const originalConsoleError = console.error;
  const upstreamCalls = [];
  const loggedLines = [];

  console.error = (...args) => {
    loggedLines.push(args.map(arg => String(arg)).join(" "));
  };

  globalThis.fetch = async (url, init = {}) => {
    if (url === AUTH_JWKS_URL || url === APP_CHECK_JWKS_URL) {
      return new Response(JSON.stringify({ keys: [publicJwk] }), {
        status: 200,
        headers: {
          "Content-Type": "application/json",
          "Cache-Control": "max-age=3600"
        }
      });
    }

    upstreamCalls.push({ url, init });
    return upstreamHandler(url, init);
  };

  try {
    return await fn({ upstreamCalls, loggedLines });
  } finally {
    globalThis.fetch = originalFetch;
    console.error = originalConsoleError;
  }
}

test("normal successful provider response works for Groq and OpenRouter with redirect=manual", async () => {
  const env = createEnv();

  for (const [provider, expectedUrl] of [
    ["groq", GROQ_URL],
    ["openrouter", OPENROUTER_URL]
  ]) {
    await withMockedRuntime(
      async (url) => new Response(
        JSON.stringify({
          model: provider === "groq" ? env.GROQ_MODEL : "openrouter/free",
          choices: [{ message: { content: validTranslationPayload() }, finish_reason: "stop" }]
        }),
        { status: 200, headers: { "Content-Type": "application/json" } }
      ),
      async ({ upstreamCalls }) => {
        const res = await worker.fetch(
          createTranslateRequest({
            routing_mode: "manual",
            preferred_provider: provider,
            provider_chain: [provider]
          }),
          env
        );
        const body = await res.json();

        assert.equal(res.status, 200);
        assert.equal(body.provider, provider);
        assert.equal(body.data.translated_text, "Magandang umaga");
        assert.equal(upstreamCalls.length, 1);
        assert.equal(upstreamCalls[0].url, expectedUrl);
        assert.equal(upstreamCalls[0].init.redirect, "manual");
        assert.ok(upstreamCalls[0].init.signal instanceof AbortSignal);
      }
    );
  }
});

for (const status of [301, 302, 307, 308]) {
  for (const [provider, expectedUrl] of [
    ["groq", GROQ_URL],
    ["openrouter", OPENROUTER_URL]
  ]) {
    test(`HTTP ${status} on ${provider} is rejected without following redirects or leaking secrets/Location`, async () => {
      const env = createEnv();
      const redirectTarget = "https://attacker.redirect.example/steal?token=sensitive-hop";
      const leakedBodyMarker = "SENSITIVE_UPSTREAM_REDIRECT_BODY";
      let bodyCanceled = false;

      await withMockedRuntime(
        async () => ({
          ok: false,
          status,
          type: "basic",
          headers: new Headers({ Location: redirectTarget }),
          body: {
            cancel: async () => {
              bodyCanceled = true;
            },
            getReader: () => {
              throw new Error("Redirect body must never be read");
            }
          }
        }),
        async ({ upstreamCalls, loggedLines }) => {
          const res = await worker.fetch(
            createTranslateRequest({
              routing_mode: "manual",
              preferred_provider: provider,
              provider_chain: [provider]
            }),
            env
          );
          const rawText = await res.text();
          const payload = JSON.parse(rawText);

          assert.equal(res.status, 502);
          assert.equal(payload.error, "PROVIDER_NETWORK_ERROR");
          assert.equal(payload.provider, provider);
          assert.equal(payload.upstream_status, status);
          assert.equal(payload.upstream_code, "UPSTREAM_REDIRECT_REJECTED");
          assert.equal(payload.stage, "http_response");
          assert.equal(payload.error_name, "REDIRECT_REJECTED");

          // Redirect must never be followed and Authorization must never be forwarded elsewhere
          assert.equal(upstreamCalls.length, 1);
          assert.equal(upstreamCalls[0].url, expectedUrl);
          assert.equal(upstreamCalls[0].init.redirect, "manual");
          assert.equal(
            upstreamCalls.some(call => call.url === redirectTarget),
            false
          );
          assert.equal(bodyCanceled, true);

          // Sanitized response and logs must never expose Location, secrets, or body text
          const combinedLogs = loggedLines.join("\n");
          for (const sensitive of [
            redirectTarget,
            "attacker.redirect.example",
            leakedBodyMarker,
            env.GROQ_API_KEY,
            env.OPENROUTER_API_KEY,
            "Bearer "
          ]) {
            assert.equal(rawText.includes(sensitive), false);
            assert.equal(combinedLogs.includes(sensitive), false);
          }
        }
      );
    });
  }
}

test("opaqueredirect response with status 0 is also rejected safely", async () => {
  const env = createEnv();
  await withMockedRuntime(
    async () => ({
      ok: false,
      status: 0,
      type: "opaqueredirect",
      headers: new Headers(),
      body: null
    }),
    async ({ upstreamCalls }) => {
      const res = await worker.fetch(
        createTranslateRequest({
          routing_mode: "manual",
          preferred_provider: "openrouter",
          provider_chain: ["openrouter"]
        }),
        env
      );
      const payload = await res.json();

      assert.equal(res.status, 502);
      assert.equal(payload.error, "PROVIDER_NETWORK_ERROR");
      assert.equal(payload.provider, "openrouter");
      assert.equal(payload.upstream_status, null);
      assert.equal(payload.upstream_code, "UPSTREAM_REDIRECT_REJECTED");
      assert.equal(payload.stage, "http_response");
      assert.equal(upstreamCalls.length, 1);
    }
  );
});

test("automatic routing falls back from Groq 302 redirect to OpenRouter 200", async () => {
  const env = createEnv();

  await withMockedRuntime(
    async (url) => {
      if (url === GROQ_URL) {
        return new Response(null, {
          status: 302,
          headers: { Location: "https://redirect.example/groq" }
        });
      }
      return new Response(
        JSON.stringify({
          model: "openrouter/free",
          choices: [{ message: { content: validTranslationPayload() }, finish_reason: "stop" }]
        }),
        { status: 200, headers: { "Content-Type": "application/json" } }
      );
    },
    async ({ upstreamCalls }) => {
      const res = await worker.fetch(
        createTranslateRequest({
          routing_mode: "automatic",
          preferred_provider: "auto",
          provider_chain: ["groq", "openrouter"]
        }),
        env
      );
      const payload = await res.json();

      assert.equal(res.status, 200);
      assert.equal(payload.provider, "openrouter");
      assert.equal(payload.data.translated_text, "Magandang umaga");
      assert.deepEqual(
        upstreamCalls.map(c => c.url),
        [GROQ_URL, OPENROUTER_URL]
      );
      assert.equal(upstreamCalls[0].init.redirect, "manual");
      assert.equal(upstreamCalls[1].init.redirect, "manual");
    }
  );
});

test("manual routing isolates HTTP 3xx redirect failures without falling back", async () => {
  const env = createEnv();

  for (const [provider, expectedUrl] of [
    ["groq", GROQ_URL],
    ["openrouter", OPENROUTER_URL]
  ]) {
    await withMockedRuntime(
      async () => new Response(null, {
        status: 302,
        headers: { Location: "https://redirect.example/isolated" }
      }),
      async ({ upstreamCalls }) => {
        const res = await worker.fetch(
          createTranslateRequest({
            routing_mode: "manual",
            preferred_provider: provider,
            provider_chain: [provider]
          }),
          env
        );
        const payload = await res.json();

        assert.equal(res.status, 502);
        assert.equal(payload.provider, provider);
        assert.equal(payload.upstream_code, "UPSTREAM_REDIRECT_REJECTED");
        assert.deepEqual(upstreamCalls.map(c => c.url), [expectedUrl]);
      }
    );
  }
});

test("existing timeout handling returns HTTP 504 PROVIDER_TIMEOUT without leaking secrets", async () => {
  const env = createEnv();

  await withMockedRuntime(
    async (_url, init) => {
      assert.ok(init.signal instanceof AbortSignal);
      const err = new Error(`Timed out calling upstream with ${env.GROQ_API_KEY}`);
      err.name = "TimeoutError";
      throw err;
    },
    async ({ upstreamCalls, loggedLines }) => {
      const res = await worker.fetch(
        createTranslateRequest({
          routing_mode: "manual",
          preferred_provider: "groq",
          provider_chain: ["groq"]
        }),
        env
      );
      const rawText = await res.text();
      const payload = JSON.parse(rawText);

      assert.equal(res.status, 504);
      assert.equal(payload.error, "PROVIDER_TIMEOUT");
      assert.equal(payload.provider, "groq");
      assert.equal(payload.upstream_status, null);
      assert.equal(payload.upstream_code, "UPSTREAM_TIMEOUT");
      assert.equal(payload.stage, "fetch");
      assert.equal(payload.error_name, "TIMEOUTERROR");
      assert.equal(upstreamCalls.length, 1);

      const combinedLogs = loggedLines.join("\n");
      assert.equal(rawText.includes(env.GROQ_API_KEY), false);
      assert.equal(combinedLogs.includes(env.GROQ_API_KEY), false);
    }
  );
});

test("preserves Firebase Auth and App Check verification and health endpoint", async () => {
  const env = createEnv();

  const healthRes = await worker.fetch(
    new Request("https://linguamaster-ai-gateway.example/v1/health", { method: "GET" }),
    env
  );
  assert.equal(healthRes.status, 200);
  assert.deepEqual(await healthRes.json(), {
    status: "ok",
    service: "linguamaster-ai-gateway"
  });

  const unauthRes = await worker.fetch(
    new Request("https://linguamaster-ai-gateway.example/v1/translate", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: "{}"
    }),
    env
  );
  assert.equal(unauthRes.status, 401);
  assert.deepEqual(await unauthRes.json(), { error: "AUTH_REQUIRED" });
});
