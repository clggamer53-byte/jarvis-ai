/**
 * JARVIS AI — Indian voice presets for the Worker /v1/tts route.
 *
 * The ElevenLabs key stays on the Worker. The phone only sends a preset name
 * like "indian_male" or "hinglish". The real voice IDs live here and can be
 * changed with Worker vars (wrangler.toml or the Cloudflare dashboard).
 */

import type { Env } from "./env";

export interface VoicePreset {
  key: string;
  label: string;
  /** True when the preset is mainly Hindi (Devanagari) speech. */
  hindi: boolean;
}

export const VOICE_PRESETS: VoicePreset[] = [
  { key: "indian_male", label: "Indian Male", hindi: false },
  { key: "indian_female", label: "Indian Female", hindi: false },
  { key: "hinglish", label: "Hinglish", hindi: false },
  { key: "hindi", label: "Hindi", hindi: true },
];

/**
 * Default ElevenLabs voice IDs (from the public Voice Library).
 * All of them are native Indian / Hindi voices.
 */
const DEFAULT_IDS: Record<string, string> = {
  indian_male: "mW0rz67LKCLWYtFsB9Ex", // Aakash - deep Hindi male
  indian_female: "lZGFkxwAH7n50eheq5iC", // Kalki M - calm Hindi female
  hinglish: "D7SFfIt0lX7zjLZkQBK8", // Rohit - natural Hindi male
  hindi: "mVIOju3kopJFRORo3zqu", // Ekansh - clear polished Hindi male
};

/** Last-resort premade voice, used only when the chosen voice is rejected. */
export const FALLBACK_VOICE_ID = "JBFqnCBsd6RMkjVDRZzb";

export function normalizePreset(raw: unknown): string {
  const key = typeof raw === "string" ? raw.trim().toLowerCase() : "";
  if (key === "female" || key === "indian_female") return "indian_female";
  if (key === "hindi" || key === "hindi_male") return "hindi";
  if (key === "hinglish") return "hinglish";
  if (key === "indian_male" || key === "indian" || key === "male") return "indian_male";
  return "indian_male";
}

/** Which ElevenLabs voice ID to use for a preset. Worker vars win over defaults. */
export function voiceIdFor(env: Env, preset: string): string {
  switch (preset) {
    case "indian_female":
      return (env.ELEVENLABS_VOICE_INDIAN_FEMALE || "").trim() || DEFAULT_IDS.indian_female;
    case "hinglish":
      return (env.ELEVENLABS_VOICE_HINGLISH || "").trim() || DEFAULT_IDS.hinglish;
    case "hindi":
      return (env.ELEVENLABS_VOICE_HINDI || "").trim() || DEFAULT_IDS.hindi;
    default:
      return (
        (env.ELEVENLABS_VOICE_INDIAN_MALE || "").trim() ||
        (env.ELEVENLABS_VOICE_ID || "").trim() ||
        DEFAULT_IDS.indian_male
      );
  }
}

/** Voice tuning for a calm, confident JARVIS delivery. */
export function voiceSettings(speed: number): Record<string, unknown> {
  const safe = Number.isFinite(speed) ? Math.min(Math.max(speed, 0.7), 1.2) : 1.0;
  return {
    stability: 0.5,
    similarity_boost: 0.85,
    style: 0.22,
    use_speaker_boost: true,
    speed: safe,
  };
}

export function clampSpeed(raw: unknown): number {
  const n = typeof raw === "number" ? raw : parseFloat(String(raw ?? ""));
  if (!Number.isFinite(n)) return 1.0;
  return Math.min(Math.max(n, 0.7), 1.2);
}
