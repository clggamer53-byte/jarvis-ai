/**
 * JARVIS AI — own Gemini brain (Google AI Studio key, free tier works).
 *
 * The phone always talks the same "Anthropic style" SSE protocol to the Worker.
 * This file translates that protocol to Gemini's streamGenerateContent API and
 * back, so the app does not need to know which brain is behind it.
 *
 * Web search: Gemini's own Google Search grounding needs a paid tier, so the
 * Worker adds its own `web_search` function. When Gemini asks for it, the
 * Worker runs the search (see search.ts) and feeds the results back, inside the
 * same phone request.
 */

import {
  ALLOWED_TOOLS,
  DEFAULT_GEMINI_MODEL,
  GEMINI_MAX_TOKENS,
  clampText,
  maxSearchesFor,
  maxTokensFor,
  type Env,
} from "./env";
import { webSearch } from "./search";

type Json = Record<string, any>;

const WEB_SEARCH_DECLARATION = {
  name: "web_search",
  description:
    "Search the live web for current facts: news, weather, prices, sports scores, people, products, recent events. Returns titles, links and short snippets. Use it whenever the answer may be new or you are not sure.",
  parameters: {
    type: "object",
    properties: {
      query: { type: "string", description: "Short, specific search query" },
    },
    required: ["query"],
  },
};

// ---------- Anthropic request -> Gemini request ----------

function toGeminiSchema(value: any): any {
  if (Array.isArray(value)) return value.map(toGeminiSchema);
  if (!value || typeof value !== "object") return value;
  const out: Json = {};
  for (const [key, raw] of Object.entries(value)) {
    if (key === "additionalProperties" || key === "$schema" || key === "default" || key === "title" || key === "examples") {
      continue;
    }
    if (key === "type" && typeof raw === "string") {
      out.type = raw.toUpperCase();
    } else if (key === "properties" && raw && typeof raw === "object") {
      const props: Json = {};
      for (const [propName, propSchema] of Object.entries(raw as Json)) {
        props[propName] = toGeminiSchema(propSchema);
      }
      out.properties = props;
    } else {
      out[key] = toGeminiSchema(raw);
    }
  }
  return out;
}

function buildDeclarations(rawTools: Json[]): Json[] {
  const decls: Json[] = [];
  for (const tool of rawTools) {
    if (!tool || typeof tool.name !== "string" || !ALLOWED_TOOLS.has(tool.name) || !tool.input_schema) continue;
    decls.push({
      name: tool.name,
      description: clampText(tool.description, 1200),
      parameters: toGeminiSchema(tool.input_schema),
    });
  }
  decls.push({
    name: WEB_SEARCH_DECLARATION.name,
    description: WEB_SEARCH_DECLARATION.description,
    parameters: toGeminiSchema(WEB_SEARCH_DECLARATION.parameters),
  });
  return decls;
}

function toGeminiContents(rawMessages: unknown[]): Json[] {
  const contents: Json[] = [];
  const toolNames = new Map<string, string>();

  const push = (role: "user" | "model", parts: Json[]) => {
    if (!parts.length) return;
    const last = contents[contents.length - 1];
    if (last && last.role === role) {
      last.parts.push(...parts);
    } else {
      contents.push({ role, parts });
    }
  };

  for (const raw of rawMessages) {
    const message = raw as Json;
    const role: "user" | "model" = message?.role === "assistant" ? "model" : "user";
    const content = message?.content;
    if (typeof content === "string") {
      if (content.trim()) push(role, [{ text: content }]);
      continue;
    }
    if (!Array.isArray(content)) continue;
    const parts: Json[] = [];
    for (const rawBlock of content) {
      const block = rawBlock as Json;
      if (!block || typeof block !== "object") continue;
      if (block.type === "text" && typeof block.text === "string" && block.text.trim()) {
        parts.push({ text: block.text });
      } else if (block.type === "tool_use") {
        const id = String(block.id || "");
        const name = String(block.name || "");
        if (id) toolNames.set(id, name);
        parts.push({
          functionCall: { name, args: block.input && typeof block.input === "object" ? block.input : {} },
        });
      } else if (block.type === "tool_result") {
        const name = toolNames.get(String(block.tool_use_id || "")) || "tool";
        const text = typeof block.content === "string" ? block.content : JSON.stringify(block.content ?? "");
        parts.push({ functionResponse: { name, response: { result: text } } });
      }
    }
    push(role, parts);
  }
  return contents;
}

// ---------- Gemini streaming ----------

interface PendingCall {
  id: string;
  name: string;
  args: Json;
}

let callCounter = 0;
function newCallId(): string {
  callCounter = (callCounter + 1) % 100000;
  return `call_${Date.now().toString(36)}_${callCounter}`;
}

/** Applies Gemini's streamed partialArgs (jsonPath + value) into one object. */
function assemblePartial(entries: Json[]): Json {
  const root: Json = {};
  for (const entry of entries) {
    if (!entry || typeof entry !== "object") continue;
    let val: unknown;
    if ("stringValue" in entry) val = entry.stringValue;
    else if ("numberValue" in entry) val = entry.numberValue;
    else if ("boolValue" in entry) val = entry.boolValue;
    else if ("nullValue" in entry) val = null;
    else if ("structValue" in entry) val = entry.structValue;
    else if ("listValue" in entry) val = entry.listValue;
    if (val === undefined) continue;
    const path = typeof entry.jsonPath === "string" ? entry.jsonPath.replace(/^\$\.?/, "") : "";
    const keys = path.split(".").filter(Boolean);
    if (!keys.length) {
      if (val && typeof val === "object") Object.assign(root, val);
      continue;
    }
    let cur: Json = root;
    for (let i = 0; i < keys.length - 1; i++) {
      const key = keys[i];
      if (!cur[key] || typeof cur[key] !== "object") cur[key] = {};
      cur = cur[key];
    }
    cur[keys[keys.length - 1]] = val;
  }
  return root;
}

async function consumeGeminiStream(
  response: Response,
  onText: (text: string) => void,
): Promise<{ calls: PendingCall[]; finish: string }> {
  const body = response.body;
  if (!body) throw new Error("Gemini returned an empty stream.");
  const reader = body.getReader();
  const decoder = new TextDecoder();
  let buffer = "";
  const calls: PendingCall[] = [];
  let finish = "";
  let open: { id: string; name: string; entries: Json[] } | null = null;

  const closeOpen = () => {
    if (!open) return;
    calls.push({ id: open.id, name: open.name, args: assemblePartial(open.entries) });
    open = null;
  };

  const handleLine = (line: string) => {
    const trimmed = line.trim();
    if (!trimmed.startsWith("data:")) return;
    const payload = trimmed.slice(5).trim();
    if (!payload || payload === "[DONE]") return;
    let chunk: Json;
    try {
      chunk = JSON.parse(payload) as Json;
    } catch {
      return;
    }
    if (chunk.error) throw new Error(String(chunk.error.message || "Gemini stream error."));
    if (chunk.promptFeedback?.blockReason) {
      throw new Error(`Gemini blocked this request (${String(chunk.promptFeedback.blockReason)}).`);
    }
    const cand = chunk.candidates?.[0];
    if (!cand) return;
    const parts: Json[] = cand.content?.parts || [];
    for (const part of parts) {
      if (typeof part.text === "string" && !part.thought && part.text) onText(part.text);
      const fc = part.functionCall;
      if (fc && typeof fc === "object" && typeof fc.name === "string") {
        if (fc.args && typeof fc.args === "object") {
          closeOpen();
          calls.push({ id: String(fc.id || newCallId()), name: fc.name, args: fc.args });
        } else {
          if (open && open.name !== fc.name) closeOpen();
          if (!open) open = { id: String(fc.id || newCallId()), name: fc.name, entries: [] };
          if (Array.isArray(fc.partialArgs)) open.entries.push(...fc.partialArgs);
          if (fc.willContinue === false) closeOpen();
        }
      }
    }
    if (cand.finishReason) {
      finish = String(cand.finishReason);
      closeOpen();
    }
  };

  while (true) {
    const { value, done } = await reader.read();
    if (done) break;
    buffer += decoder.decode(value, { stream: true });
    let nl = buffer.indexOf("\n");
    while (nl >= 0) {
      handleLine(buffer.slice(0, nl));
      buffer = buffer.slice(nl + 1);
      nl = buffer.indexOf("\n");
    }
  }
  if (buffer.trim()) handleLine(buffer);
  closeOpen();
  return { calls, finish };
}

// ---------- Upstream calls ----------

const GEMINI_ENDPOINT = "https://generativelanguage.googleapis.com/v1beta/models";

async function callGemini(env: Env, model: string, payload: Json): Promise<Response> {
  const url = `${GEMINI_ENDPOINT}/${encodeURIComponent(model)}:streamGenerateContent?alt=sse`;
  return fetch(url, {
    method: "POST",
    headers: {
      "x-goog-api-key": env.GEMINI_API_KEY || "",
      "content-type": "application/json",
    },
    body: JSON.stringify(payload),
  });
}

async function upstreamError(env: Env, model: string, upstream: Response): Promise<{ status: number; error: string }> {
  let detail = "";
  try {
    const text = await upstream.text();
    try {
      const parsed = JSON.parse(text);
      detail = String(parsed?.error?.message || parsed?.error || "");
    } catch {
      detail = text;
    }
  } catch {
    // Unreadable error body.
  }
  if (upstream.status === 401 || upstream.status === 403) {
    return { status: 502, error: "Gemini rejected the API key. Check the Worker secret GEMINI_API_KEY." };
  }
  if (upstream.status === 404) {
    return {
      status: 502,
      error: `Gemini model "${model}" not found. Set the Worker var GEMINI_MODEL (for example ${DEFAULT_GEMINI_MODEL} or gemini-4-hydrogen).`,
    };
  }
  if (upstream.status === 429) {
    return { status: 429, error: `Gemini rate limit hit (${detail.slice(0, 120) || "too many requests"}). Try again in a minute.` };
  }
  if (upstream.status === 400 && detail) {
    return { status: 400, error: `Gemini API: ${detail.slice(0, 300)}` };
  }
  if (upstream.status >= 500) {
    return { status: 503, error: "Gemini is busy right now. Try again in a moment." };
  }
  return { status: 502, error: `Gemini API error (${upstream.status}).` };
}

// ---------- Main handler ----------

export async function handleGeminiChat(
  request: Request,
  env: Env,
  model: string,
  body: Json,
): Promise<Response> {
  const rawMessages = Array.isArray(body.messages) ? body.messages : [];
  if (rawMessages.length === 0) return jsonError(400, "messages is empty.");

  const system = clampText(body.system, 12000);
  const contents = toGeminiContents(rawMessages.slice(-60));
  const rawTools = Array.isArray(body.tools) ? (body.tools as Json[]) : [];
  const declarations = buildDeclarations(rawTools);
  const maxTokens = maxTokensFor(env, GEMINI_MAX_TOKENS);
  const maxSearches = maxSearchesFor(env);

  let useThinkingOff = true;
  const buildPayload = (): Json => {
    const generationConfig: Json = { maxOutputTokens: maxTokens };
    if (useThinkingOff && /gemini-(2\.5|3|4)/i.test(model)) {
      generationConfig.thinkingConfig = { thinkingBudget: 0 };
    }
    const payload: Json = {
      contents,
      tools: [{ functionDeclarations: declarations }],
      generationConfig,
    };
    if (system.trim()) payload.systemInstruction = { parts: [{ text: system }] };
    return payload;
  };

  // First round: call Gemini before opening our own stream so key/model/token
  // errors come back as normal JSON errors the app can show.
  let upstream: Response;
  try {
    upstream = await callGemini(env, model, buildPayload());
    if (upstream.status === 400) {
      const text = await upstream.clone().text();
      if (/thinking/i.test(text)) {
        useThinkingOff = false;
        upstream = await callGemini(env, model, buildPayload());
      }
    }
  } catch {
    return jsonError(502, "Could not reach the Gemini API. Try again.");
  }
  if (!upstream.ok || !upstream.body) {
    const mapped = await upstreamError(env, model, upstream);
    return jsonError(mapped.status, mapped.error);
  }

  const encoder = new TextEncoder();
  const stream = new ReadableStream<Uint8Array>({
    start(controller) {
      let closed = false;
      const emit = (event: Json) => {
        if (closed) return;
        try {
          controller.enqueue(encoder.encode(`event: ${event.type}\ndata: ${JSON.stringify(event)}\n\n`));
        } catch {
          closed = true;
        }
      };
      const close = () => {
        if (closed) return;
        closed = true;
        try {
          controller.close();
        } catch {
          // Already closed.
        }
      };

      run()
        .then(close)
        .catch((err) => {
          emit({ type: "error", error: { type: "api_error", message: String(err?.message || "Gemini failed.") } });
          close();
        });

      async function run() {
        let nextIndex = 0;
        let textIndex = -1;
        let searchCount = 0;
        let stopReason = "end_turn";

        emit({
          type: "message_start",
          message: {
            id: `msg_${Date.now().toString(36)}`,
            type: "message",
            role: "assistant",
            model,
            content: [],
            stop_reason: null,
            usage: { input_tokens: 0, output_tokens: 0 },
          },
        });

        const maxRounds = maxSearches + 2;
        for (let round = 0; round < maxRounds; round++) {
          let roundText = "";
          const result = await consumeGeminiStream(upstream!, (text) => {
            roundText += text;
            if (textIndex < 0) {
              textIndex = nextIndex++;
              emit({ type: "content_block_start", index: textIndex, content_block: { type: "text", text: "" } });
            }
            emit({ type: "content_block_delta", index: textIndex, delta: { type: "text_delta", text } });
          });

          const searchCalls = result.calls.filter((c) => c.name === "web_search");
          const phoneCalls = result.calls.filter((c) => c.name !== "web_search");

          if (searchCalls.length && round < maxRounds - 1) {
            // Do the search on the Worker and let Gemini continue in the same answer.
            if (textIndex >= 0) {
              emit({ type: "content_block_stop", index: textIndex });
              textIndex = -1;
            }
            contents.push({
              role: "model",
              parts: [
                ...(roundText.trim() ? [{ text: roundText }] : []),
                ...searchCalls.map((c) => ({ functionCall: { name: c.name, args: c.args } })),
              ],
            });
            const responseParts: Json[] = [];
            for (const call of searchCalls) {
              const query = typeof call.args?.query === "string" ? call.args.query : "";
              if (searchCount >= maxSearches) {
                responseParts.push({
                  functionResponse: {
                    name: call.name,
                    id: call.id,
                    response: { error: "Search limit reached for this request. Answer with the facts you already have." },
                  },
                });
                continue;
              }
              searchCount++;
              try {
                const found = await webSearch(env, query);
                responseParts.push({
                  functionResponse: {
                    name: call.name,
                    id: call.id,
                    response: {
                      query,
                      engine: found.engine,
                      results: found.results.map((r) => ({
                        title: r.title.slice(0, 140),
                        url: r.url,
                        snippet: r.snippet.slice(0, 320),
                      })),
                      error: found.error,
                    },
                  },
                });
              } catch (e) {
                responseParts.push({
                  functionResponse: {
                    name: call.name,
                    id: call.id,
                    response: { query, error: `Search failed: ${String((e as Error)?.message || e).slice(0, 120)}` },
                  },
                });
              }
            }
            contents.push({ role: "user", parts: responseParts });

            const next = await callGemini(env, model, buildPayload());
            if (!next.ok || !next.body) {
              const mapped = await upstreamError(env, model, next);
              throw new Error(mapped.error);
            }
            upstream = next;
            continue;
          }

          if (phoneCalls.length) {
            if (textIndex >= 0) {
              emit({ type: "content_block_stop", index: textIndex });
              textIndex = -1;
            }
            for (const call of phoneCalls) {
              const index = nextIndex++;
              emit({
                type: "content_block_start",
                index,
                content_block: { type: "tool_use", id: call.id, name: call.name, input: {} },
              });
              emit({
                type: "content_block_delta",
                index,
                delta: { type: "input_json_delta", partial_json: JSON.stringify(call.args ?? {}) },
              });
              emit({ type: "content_block_stop", index });
            }
            stopReason = "tool_use";
            break;
          }

          stopReason = result.finish === "MAX_TOKENS" ? "max_tokens" : "end_turn";
          break;
        }

        if (textIndex >= 0) {
          emit({ type: "content_block_stop", index: textIndex });
          textIndex = -1;
        }
        emit({
          type: "message_delta",
          delta: { stop_reason: stopReason, stop_sequence: null },
          usage: { output_tokens: 0 },
        });
        emit({ type: "message_stop" });
      }
    },
  });

  return new Response(stream, {
    status: 200,
    headers: {
      "content-type": "text/event-stream; charset=utf-8",
      "cache-control": "no-cache, no-transform",
      "x-jarvis-model": model,
      "x-jarvis-provider": "gemini",
    },
  });
}

function jsonError(status: number, error: string): Response {
  return new Response(JSON.stringify({ error }), {
    status,
    headers: { "content-type": "application/json; charset=utf-8", "cache-control": "no-store" },
  });
}
