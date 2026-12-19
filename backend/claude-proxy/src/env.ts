/**
 * JARVIS AI — shared Worker types, constants and small helpers.
 */

export interface Env {
  APP_TOKEN: string;
  /** auto (default) | gemini | anthropic */
  AI_PROVIDER?: string;
  GEMINI_API_KEY?: string;
  GEMINI_MODEL?: string;
  ANTHROPIC_API_KEY?: string;
  CLAUDE_MODEL?: string;
  /** Optional better web search backends. Without them the built-in keyless search is used. */
  TAVILY_API_KEY?: string;
  BRAVE_SEARCH_API_KEY?: string;
  MAX_TOKENS?: string;
  DAILY_LIMIT?: string;
  WEB_SEARCH_MAX_USES?: string;
  ELEVENLABS_API_KEY?: string;
  /** Old single-voice setting. Used for the Indian Male preset when set. */
  ELEVENLABS_VOICE_ID?: string;
  ELEVENLABS_MODEL_ID?: string;
  /** Voice IDs for the Indian presets. Leave empty to use the built-in Indian voices. */
  ELEVENLABS_VOICE_INDIAN_MALE?: string;
  ELEVENLABS_VOICE_INDIAN_FEMALE?: string;
  ELEVENLABS_VOICE_HINDI?: string;
  ELEVENLABS_VOICE_HINGLISH?: string;
}

export type ProviderName = "gemini" | "anthropic";

export interface ProviderPick {
  provider: ProviderName | null;
  apiKey: string;
  model: string;
}

export const DEFAULT_GEMINI_MODEL = "gemini-3.8-flash";
export const DEFAULT_CLAUDE_MODEL = "claude-sonnet-5-5";
export const ANTHROPIC_VERSION = "2026-10-21";
export const DEFAULT_MAX_TOKENS = 1024;
export const GEMINI_MAX_TOKENS = 2048;
export const MAX_TOKENS_CAP = 4096;
export const DEFAULT_DAILY_LIMIT = 600;

/** Phone tool names the Worker accepts. Anything else is dropped. */
export const ALLOWED_TOOLS = new Set([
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

/** Which AI brain to use. Auto: Gemini when its key is set, else Claude. */
export function pickProvider(env: Env): ProviderPick {
  const wanted = (env.AI_PROVIDER || "auto").trim().toLowerCase();
  const geminiKey = (env.GEMINI_API_KEY || "").trim();
  const claudeKey = (env.ANTHROPIC_API_KEY || "").trim();
  const useGemini =
    wanted === "gemini" || wanted === "own" || wanted === "jarvis" || (wanted === "auto" && geminiKey.length > 0);
  if (useGemini) {
    return {
      provider: geminiKey ? "gemini" : null,
      apiKey: geminiKey,
      model: (env.GEMINI_MODEL || DEFAULT_GEMINI_MODEL).trim(),
    };
  }
  return {
    provider: claudeKey ? "anthropic" : null,
    apiKey: claudeKey,
    model: (env.CLAUDE_MODEL || DEFAULT_CLAUDE_MODEL).trim(),
  };
}

export function searchEngineName(env: Env): string {
  if ((env.TAVILY_API_KEY || "").trim()) return "tavily";
  if ((env.BRAVE_SEARCH_API_KEY || "").trim()) return "brave";
  return "builtin";
}

/** Simple in-memory daily counters. They reset when the isolate recycles. */
const buckets = new Map<string, { day: string; count: number }>();

export function withinDailyLimit(env: Env, key: string): boolean {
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

export function tokenMatches(provided: string | null, expected: string | undefined): boolean {
  if (!provided || !expected || expected.length < 8) return false;
  if (provided.length !== expected.length) return false;
  let diff = 0;
  for (let i = 0; i < provided.length; i++) {
    diff |= provided.charCodeAt(i) ^ expected.charCodeAt(i);
  }
  return diff === 0;
}

export function json(status: number, body: Record<string, unknown>): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: {
      "content-type": "application/json; charset=utf-8",
      "cache-control": "no-store",
    },
  });
}

export function clampText(value: unknown, max: number): string {
  return typeof value === "string" ? value.slice(0, max) : "";
}

export function maxTokensFor(env: Env, fallback: number): number {
  const parsed = parseInt(env.MAX_TOKENS || `${fallback}`, 10) || fallback;
  return Math.min(Math.max(parsed, 256), MAX_TOKENS_CAP);
}

export function maxSearchesFor(env: Env): number {
  const parsed = parseInt(env.WEB_SEARCH_MAX_USES || "5", 10) || 5;
  return Math.min(Math.max(parsed, 1), 10);
}
