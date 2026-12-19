/**
 * JARVIS AI — Claude brain (Anthropic key, paid).
 * Forwards /v1/chat to the Anthropic Messages API with streaming and adds
 * Claude's built-in web search server tool.
 */

import {
  ALLOWED_TOOLS,
  ANTHROPIC_VERSION,
  clampText,
  maxSearchesFor,
  maxTokensFor,
  type Env,
} from "./env";

type Json = Record<string, any>;

function jsonError(status: number, error: string): Response {
  return new Response(JSON.stringify({ error }), {
    status,
    headers: { "content-type": "application/json; charset=utf-8", "cache-control": "no-store" },
  });
}

export async function handleAnthropicChat(
  request: Request,
  env: Env,
  model: string,
  body: Json,
): Promise<Response> {
  const rawMessages = Array.isArray(body.messages) ? body.messages : [];
  if (rawMessages.length === 0) return jsonError(400, "messages is empty.");
  const messages = rawMessages.slice(-60);

  // Keep only known phone tools, and always add Claude's web search server tool.
  const rawTools = Array.isArray(body.tools) ? (body.tools as Json[]) : [];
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
  tools.push({
    type: "web_search_20250305",
    name: "web_search",
    max_uses: maxSearchesFor(env),
  });

  const upstreamBody = {
    model,
    max_tokens: maxTokensFor(env, 1024),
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
        "x-api-key": env.ANTHROPIC_API_KEY || "",
        "anthropic-version": ANTHROPIC_VERSION,
        "content-type": "application/json",
      },
      body: JSON.stringify(upstreamBody),
    });
  } catch {
    return jsonError(502, "Could not reach the Anthropic API. Try again.");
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
      return jsonError(502, "Anthropic rejected the API key. Check the Worker secret ANTHROPIC_API_KEY.");
    }
    if (upstream.status === 400 && detail) {
      return jsonError(400, `Claude API: ${String(detail).slice(0, 300)}`);
    }
    if (upstream.status === 429) {
      return jsonError(429, "Anthropic rate limit hit. Try again in a minute.");
    }
    if (upstream.status === 529 || upstream.status >= 500) {
      return jsonError(503, "Claude is busy right now. Try again in a moment.");
    }
    return jsonError(502, `Anthropic API error (${upstream.status}).`);
  }

  return new Response(upstream.body, {
    status: 200,
    headers: {
      "content-type": "text/event-stream; charset=utf-8",
      "cache-control": "no-cache, no-transform",
      "x-jarvis-model": model,
      "x-jarvis-provider": "anthropic",
    },
  });
}
