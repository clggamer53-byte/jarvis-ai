/**
 * JARVIS AI — Claude proxy (Cloudflare Worker)
 *
 * Keeps the Anthropic API key off the phone.
 *
 *   POST /v1/chat  -> forwards to the Anthropic Messages API with streaming.
 *                     Adds Claude's built-in web search tool on the server side.
 *   POST /v1/tts   -> optional natural voice through ElevenLabs (if key is set).
 *   GET  /health   -> small status check for the Settings screen.
 *
 * Secrets (set with `npx wrangler secret put ...`):
 *   ANTHROPIC_API_KEY   (required)
 *   APP_TOKEN           (required) long random token that the phone sends
 *   ELEVENLABS_API_KEY  (optional) enables natural human-like voice
 *
 * Vars (optional, in wrangler.toml or the dashboard):
 *   CLAUDE_MODEL, MAX_TOKENS, DAILY_LIMIT, ELEVENLABS_VOICE_ID,
 *   ELEVENLABS_MODEL_ID, WEB_SEARCH_MAX_USES
 */

export interface Env {
  ANTHROPIC_API_KEY: string;
  APP_TOKEN: string;
  ELEVENLABS_API_KEY?: string;
  CLAUDE_MODEL?: string;
  MAX_TOKENS?: string;
  DAILY_LIMIT?: string;
  ELEVENLABS_VOICE_ID?: string;
  ELEVENLABS_MODEL_ID?: string;
  WEB_SEARCH_MAX_USES?: string;
}

/** Phone tool names the Worker accepts. Anything else is dropped. */
const ALLOWED_TOOLS = new Set([
  "battery_status",
  "get_datetime",
  "open_app",
  "open_website",
  "open_settings",
  "open_camera",
  "torch",
  "set_volume",
  "set_alarm",
  "set_timer",
  "create_reminder",
  "find_contact",
  "make_call",
  "open_dialer",
  "prepare_whatsapp_message",
  "search_media",
  "share_to_whatsapp",
  "share_to_youtube",
  "play_on_youtube",
  "remember_fact",
  "recall_memory",
  "forget_fact",
]);

const ANTHROPIC_VERSION = "2026-10-21";
const DEFAULT_MODEL = "claude-sonnet-5-5";
const DEFAULT_MAX_TOKENS = 1024;
const MAX_TOKENS_CAP = 4096;
const DEFAULT_DAILY_LIMIT = 600;

/** Simple in-memory daily counters. They reset when the isolate recycles. */
const buckets = new Map<string, { day: string; count: number }>();

function withinDailyLimit(env: Env, key: string): boolean {
  const limit = parseInt(env.DAILY_LIMIT || `${DEFAULT_DAILY_LIMIT}`, 10) || DEFAULT_DAILY_LIMIT;
  const day = new Date().toISOString().slice(0, 10);
  const current = buckets.get(key);
  if (!current || current.day !== day) {
    buckets.set(key, { day, count: 1 });
    return true;
  }
  if (current.count >= limit) return false;
  current.count += 1;
  return true;
}

function tokenMatches(provided: string | null, expected: string | undefined): boolean {
  if (!provided || !expected || expected.length < 8) return false;
  if (provided.length !== expected.length) return false;
  let diff = 0;
  for (let i = 0; i < provided.length; i++) {
    diff |= provided.charCodeAt(i) ^ expected.charCodeAt(i);
  }
  return diff === 0;
}

function json(status: number, body: Record<string, unknown>): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: {
      "content-type": "application/json; charset=utf-8",
      "cache-control": "no-store",
    },
  });
}

function clampText(value: unknown, max: number): string {
  return typeof value === "string" ? value.slice(0, max) : "";
}

export default {
  async fetch(request: Request, env: Env): Promise<Response> {
    const url = new URL(request.url);

    if (request.method === "GET" && url.pathname === "/") {
      return json(200, { ok: true, service: "jarvis-claude-proxy" });
    }

    if (!env.ANTHROPIC_API_KEY || !env.APP_TOKEN) {
      return json(500, { error: "Worker secrets are missing. Set ANTHROPIC_API_KEY and APP_TOKEN." });
    }

    // Every other route needs the app token.
    if (!tokenMatches(request.headers.get("x-app-token"), env.APP_TOKEN)) {
      return json(401, { error: "App token rejected. Check the token in the app Settings." });
    }

    if (request.method === "GET" && url.pathname === "/health") {
      return json(200, {
        ok: true,
        model: env.CLAUDE_MODEL || DEFAULT_MODEL,
        webSearch: true,
        tts: Boolean(env.ELEVENLABS_API_KEY),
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
  if (!withinDailyLimit(env, "chat")) {
    return json(429, { error: "Daily request limit reached on the proxy. Try again tomorrow." });
  }

  let body: Record<string, unknown>;
  try {
    body = (await request.json()) as Record<string, unknown>;
  } catch {
    return json(400, { error: "Request body is not valid JSON." });
  }

  const rawMessages = Array.isArray(body.messages) ? body.messages : [];
  if (rawMessages.length === 0) {
    return json(400, { error: "messages is empty." });
  }
  const messages = rawMessages.slice(-60);

  // Keep only known phone tools, and always add Claude's web search server tool.
  const rawTools = Array.isArray(body.tools) ? (body.tools as Record<string, unknown>[]) : [];
  const tools: unknown[] = [];
  for (const tool of rawTools) {
    if (tool && typeof tool.name === "string" && ALLOWED_TOOLS.has(tool.name) && tool.input_schema) {
      tools.push({
        name: tool.name,
        description: clampText(tool.description, 1200),
        input_schema: tool.input_schema,
      });
    }
  }
  const maxUses = parseInt(env.WEB_SEARCH_MAX_USES || "5", 10) || 5;
  tools.push({
    type: "web_search_20250305",
    name: "web_search",
    max_uses: Math.min(Math.max(maxUses, 1), 10),
  });

  const model = env.CLAUDE_MODEL || DEFAULT_MODEL;
  const maxTokens = Math.min(
    parseInt(env.MAX_TOKENS || `${DEFAULT_MAX_TOKENS}`, 10) || DEFAULT_MAX_TOKENS,
    MAX_TOKENS_CAP,
  );

  const upstreamBody = {
    model,
    max_tokens: maxTokens,
    stream: true,
    system: clampText(body.system, 12000),
    messages,
    tools,
  };

  let upstream: Response;
  try {
    upstream = await fetch("https://api.anthropic.com/v1/messages", {
      method: "POST",
      headers: {
        "x-api-key": env.ANTHROPIC_API_KEY,
        "anthropic-version": ANTHROPIC_VERSION,
        "content-type": "application/json",
      },
      body: JSON.stringify(upstreamBody),
    });
  } catch {
    return json(502, { error: "Could not reach the Anthropic API. Try again." });
  }

  if (!upstream.ok || !upstream.body) {
    let detail = "";
    try {
      const text = await upstream.text();
      const parsed = JSON.parse(text);
      detail = parsed?.error?.message || parsed?.error || "";
    } catch {
      // Ignore unreadable error bodies.
    }
    if (upstream.status === 401 || upstream.status === 403) {
      return json(502, { error: "Anthropic rejected the API key. Check the Worker secret ANTHROPIC_API_KEY." });
    }
    if (upstream.status === 400 && detail) {
      return json(400, { error: `Claude API: ${String(detail).slice(0, 300)}` });
    }
    if (upstream.status === 429) {
      return json(429, { error: "Anthropic rate limit hit. Try again in a minute." });
    }
    if (upstream.status === 529 || upstream.status >= 500) {
      return json(503, { error: "Claude is busy right now. Try again in a moment." });
    }
    return json(502, { error: `Anthropic API error (${upstream.status}).` });
  }

  return new Response(upstream.body, {
    status: 200,
    headers: {
      "content-type": "text/event-stream; charset=utf-8",
      "cache-control": "no-cache, no-transform",
      "x-jarvis-model": model,
    },
  });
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

  const voiceId = env.ELEVENLABS_VOICE_ID || "JBFqnCBsd6RMkjVDRZzb";
  const modelId = env.ELEVENLABS_MODEL_ID || "eleven_multilingual_v2";

  let upstream: Response;
  try {
    upstream = await fetch(
      `https://api.elevenlabs.io/v1/text-to-speech/${encodeURIComponent(voiceId)}?output_format=mp3_44100_128`,
      {
        method: "POST",
        headers: {
          "xi-api-key": env.ELEVENLABS_API_KEY,
          "content-type": "application/json",
        },
        body: JSON.stringify({
          text,
          model_id: modelId,
          voice_settings: {
            stability: 0.45,
            similarity_boost: 0.8,
            style: 0.25,
            use_speaker_boost: true,
          },
        }),
      },
    );
  } catch {
    return json(502, { error: "Could not reach ElevenLabs. Use the phone voice." });
  }

  if (!upstream.ok) {
    return json(502, { error: `ElevenLabs error (${upstream.status}). Use the phone voice.` });
  }

  return new Response(upstream.body, {
    status: 200,
    headers: {
      "content-type": "audio/mpeg",
      "cache-control": "no-store",
      "x-jarvis-voice": "elevenlabs",
    },
  });
}
