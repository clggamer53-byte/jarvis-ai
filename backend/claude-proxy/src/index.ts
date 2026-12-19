/**
 * JARVIS AI — own AI proxy (Cloudflare Worker)
 *
 * Keeps every AI key off the phone and gives JARVIS its own brain:
 *
 *   POST /v1/chat  -> the AI brain. Two providers behind the same protocol:
 *                       1. Gemini (Google AI Studio key, free tier works) — default
 *                       2. Claude (Anthropic key)
 *                     Both get web search and the phone tools.
 *   POST /v1/tts   -> optional natural Indian voice through ElevenLabs (if key is set).
 *   GET  /health   -> small status check for the Settings screen.
 *
 * Secrets (set with `npx wrangler secret put ...`):
 *   APP_TOKEN             (required) long random token that the phone sends
 *   GEMINI_API_KEY        (recommended) free key from https://aistudio.google.com/apikey
 *   ANTHROPIC_API_KEY     (optional) Claude key; used when no Gemini key is set
 *   TAVILY_API_KEY        (optional) better web search (free tier at tavily.com)
 *   BRAVE_SEARCH_API_KEY  (optional) alternative web search
 *   ELEVENLABS_API_KEY    (optional) enables the Indian natural voice
 *
 * Vars (optional, in wrangler.toml or the dashboard):
 *   AI_PROVIDER (auto | gemini | anthropic), GEMINI_MODEL, CLAUDE_MODEL,
 *   MAX_TOKENS, DAILY_LIMIT, ELEVENLABS_MODEL_ID, ELEVENLABS_VOICE_*,
 *   WEB_SEARCH_MAX_USES
 */

import {
  clampText,
  json,
  pickProvider,
  searchEngineName,
  tokenMatches,
  withinDailyLimit,
  type Env,
} from "./env";
import { handleAnthropicChat } from "./anthropic";
import { handleGeminiChat } from "./gemini";
import {
  FALLBACK_VOICE_ID,
  VOICE_PRESETS,
  clampSpeed,
  normalizePreset,
  voiceIdFor,
  voiceSettings,
} from "./voices";

export default {
  async fetch(request: Request, env: Env): Promise<Response> {
    const url = new URL(request.url);

    if (request.method === "GET" && url.pathname === "/") {
      return json(200, { ok: true, service: "jarvis-ai-proxy" });
    }

    if (!env.APP_TOKEN) {
      return json(500, { error: "Worker secret APP_TOKEN is missing." });
    }
    const pick = pickProvider(env);

    // Every other route needs the app token.
    if (!tokenMatches(request.headers.get("x-app-token"), env.APP_TOKEN)) {
      return json(401, { error: "App token rejected. Check the token in the app Settings." });
    }

    if (request.method === "GET" && url.pathname === "/health") {
      return json(200, {
        ok: true,
        provider: pick.provider || "none",
        model: pick.provider ? pick.model : "",
        webSearch: Boolean(pick.provider),
        searchEngine: searchEngineName(env),
        tts: Boolean(env.ELEVENLABS_API_KEY),
        voices: env.ELEVENLABS_API_KEY ? VOICE_PRESETS.map((v) => v.key) : [],
        voiceModel: env.ELEVENLABS_MODEL_ID || "eleven_multilingual_v2",
      });
    }

    if (request.method === "POST" && url.pathname === "/v1/chat") {
      return handleChat(request, env);
    }

    if (request.method === "POST" && url.pathname === "/v1/tts") {
      return handleTts(request, env);
    }

    return json(404, { error: "Not found. Use /v1/chat, /v1/tts or /health." });
  },
};

async function handleChat(request: Request, env: Env): Promise<Response> {
  const pick = pickProvider(env);
  if (!pick.provider || !pick.apiKey) {
    const wanted = (env.AI_PROVIDER || "auto").trim().toLowerCase();
    const message =
      wanted === "anthropic"
        ? "Worker secret ANTHROPIC_API_KEY is missing."
        : wanted === "gemini" || wanted === "own" || wanted === "jarvis"
          ? "Worker secret GEMINI_API_KEY is missing."
          : "No AI key on the Worker. Set GEMINI_API_KEY (free at aistudio.google.com/apikey) or ANTHROPIC_API_KEY.";
    return json(500, { error: message });
  }

  if (!withinDailyLimit(env, `chat:${pick.provider}`)) {
    return json(429, { error: "Daily request limit reached on the proxy. Try again tomorrow." });
  }

  let body: Record<string, unknown>;
  try {
    body = (await request.json()) as Record<string, unknown>;
  } catch {
    return json(400, { error: "Request body is not valid JSON." });
  }

  if (pick.provider === "gemini") {
    return handleGeminiChat(request, env, pick.model, body);
  }
  return handleAnthropicChat(request, env, pick.model, body);
}

async function handleTts(request: Request, env: Env): Promise<Response> {
  if (!env.ELEVENLABS_API_KEY) {
    return json(501, { error: "tts_not_configured" });
  }
  if (!withinDailyLimit(env, "tts")) {
    return json(429, { error: "Daily voice limit reached on the proxy." });
  }

  let body: Record<string, unknown>;
  try {
    body = (await request.json()) as Record<string, unknown>;
  } catch {
    return json(400, { error: "Request body is not valid JSON." });
  }
  const text = clampText(body.text, 1200).trim();
  if (!text) return json(400, { error: "text is empty." });

  const preset = normalizePreset(body.preset);
  const voiceId = voiceIdFor(env, preset);
  const modelId = env.ELEVENLABS_MODEL_ID || "eleven_multilingual_v2";
  const settings = voiceSettings(clampSpeed(body.speed));

  // Streaming endpoint: audio starts arriving before the whole clip is made.
  const call = (id: string) =>
    fetch(
      `https://api.elevenlabs.io/v1/text-to-speech/${encodeURIComponent(id)}/stream?output_format=mp3_44100_128`,
      {
        method: "POST",
        headers: {
          "xi-api-key": env.ELEVENLABS_API_KEY || "",
          "content-type": "application/json",
        },
        body: JSON.stringify({
          text,
          model_id: modelId,
          voice_settings: settings,
        }),
      },
    );

  let upstream: Response;
  try {
    upstream = await call(voiceId);
    // A shared-library voice may not be usable on every account. In that case
    // retry once with the premade fallback voice so JARVIS still speaks.
    if (!upstream.ok && voiceId !== FALLBACK_VOICE_ID && upstream.status >= 400 && upstream.status < 500) {
      try {
        await upstream.text();
      } catch {
        // Ignore unreadable error body.
      }
      upstream = await call(FALLBACK_VOICE_ID);
    }
  } catch {
    return json(502, { error: "Could not reach ElevenLabs. Use the phone voice." });
  }

  if (!upstream.ok || !upstream.body) {
    return json(502, { error: `ElevenLabs error (${upstream.status}). Use the phone voice.` });
  }

  return new Response(upstream.body, {
    status: 200,
    headers: {
      "content-type": "audio/mpeg",
      "cache-control": "no-store",
      "x-jarvis-voice": "elevenlabs",
      "x-jarvis-preset": preset,
      "x-jarvis-voice-id": voiceId,
      "x-jarvis-model": modelId,
    },
  });
}
