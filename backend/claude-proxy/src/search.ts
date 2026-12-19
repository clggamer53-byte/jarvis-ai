/**
 * JARVIS AI — own web search tool.
 *
 * Runs on the Worker, so the AI brain can look up fresh facts on any provider.
 * Order of engines:
 *   1. Tavily  (if TAVILY_API_KEY is set)  — best quality
 *   2. Brave   (if BRAVE_SEARCH_API_KEY is set)
 *   3. Built-in keyless search: live weather (Open-Meteo), DuckDuckGo instant
 *      answers, Wikipedia, and Google News RSS. No key needed.
 */

import type { Env } from "./env";

export interface SearchResult {
  title: string;
  url: string;
  snippet: string;
}

export interface SearchResponse {
  engine: string;
  results: SearchResult[];
  error?: string;
}

const RESULT_LIMIT = 6;

function clean(value: unknown, max: number): string {
  return String(value ?? "")
    .replace(/<[^>]*>/g, " ")
    .replace(/&nbsp;/g, " ")
    .replace(/&amp;/g, "&")
    .replace(/&quot;/g, '"')
    .replace(/&#39;/g, "'")
    .replace(/&lt;/g, "<")
    .replace(/&gt;/g, ">")
    .replace(/\s+/g, " ")
    .trim()
    .slice(0, max);
}

async function fetchWithTimeout(url: string, init: RequestInit = {}, ms = 9000): Promise<Response> {
  const signal = typeof AbortSignal !== "undefined" && "timeout" in AbortSignal
    ? AbortSignal.timeout(ms)
    : undefined;
  return fetch(url, { ...init, signal });
}

export async function webSearch(env: Env, rawQuery: string): Promise<SearchResponse> {
  const query = clean(rawQuery, 300);
  if (!query) return { engine: "none", results: [], error: "Empty search query." };

  const tavily = (env.TAVILY_API_KEY || "").trim();
  if (tavily) {
    try {
      const res = await fetchWithTimeout("https://api.tavily.com/search", {
        method: "POST",
        headers: { "content-type": "application/json", authorization: `Bearer ${tavily}` },
        body: JSON.stringify({ query, max_results: RESULT_LIMIT, search_depth: "basic" }),
      });
      if (res.ok) {
        const data = (await res.json()) as { results?: { title?: string; url?: string; content?: string }[] };
        const results = (data.results || []).map((r) => ({
          title: clean(r.title, 140),
          url: String(r.url || "").slice(0, 300),
          snippet: clean(r.content, 320),
        }));
        if (results.length) return { engine: "tavily", results: results.slice(0, RESULT_LIMIT) };
      }
    } catch {
      // Fall through to the next engine.
    }
  }

  const brave = (env.BRAVE_SEARCH_API_KEY || "").trim();
  if (brave) {
    try {
      const res = await fetchWithTimeout(
        `https://api.search.brave.com/res/v1/web/search?q=${encodeURIComponent(query)}&count=${RESULT_LIMIT}`,
        { headers: { accept: "application/json", "x-subscription-token": brave } },
      );
      if (res.ok) {
        const data = (await res.json()) as { web?: { results?: { title?: string; url?: string; description?: string }[] } };
        const results = (data.web?.results || []).map((r) => ({
          title: clean(r.title, 140),
          url: String(r.url || "").slice(0, 300),
          snippet: clean(r.description, 320),
        }));
        if (results.length) return { engine: "brave", results: results.slice(0, RESULT_LIMIT) };
      }
    } catch {
      // Fall through to the built-in engine.
    }
  }

  return builtinSearch(query);
}

// ---------- Built-in keyless search ----------

async function builtinSearch(query: string): Promise<SearchResponse> {
  const [weather, instant, wiki, news] = await Promise.all([
    weatherResult(query).catch(() => null),
    duckDuckGoInstant(query).catch(() => [] as SearchResult[]),
    wikipediaResults(query).catch(() => [] as SearchResult[]),
    googleNews(query).catch(() => [] as SearchResult[]),
  ]);

  const all: SearchResult[] = [];
  const seen = new Set<string>();
  for (const item of [...(weather ? [weather] : []), ...instant, ...wiki, ...news]) {
    if (!item.title) continue;
    const key = (item.url || item.title).toLowerCase();
    if (seen.has(key)) continue;
    seen.add(key);
    all.push(item);
  }
  if (!all.length) {
    return { engine: "builtin", results: [], error: "No results found for this search." };
  }
  return { engine: "builtin", results: all.slice(0, RESULT_LIMIT) };
}

const WEATHER_WORDS = new Set([
  "weather", "mausam", "mosam", "temperature", "temp", "barish", "baarish", "rain", "rainy",
  "forecast", "garmi", "sardi", "thand", "humidity", "wind", "hawa", "batao", "bata", "bataiye",
  "kya", "hai", "hain", "ka", "ki", "ke", "me", "mein", "kaisa", "kaisi", "aaj", "today", "now",
  "abhi", "current", "the", "is", "what", "how", "please", "weather", "in", "of", "at", "and",
]);

function weatherCity(query: string): string | null {
  if (!/\b(weather|mausam|mosam|temperature|temp|barish|baarish|rain|forecast|garmi|sardi|humidity)\b/i.test(query)) {
    return null;
  }
  const city = query
    .toLowerCase()
    .replace(/[?!.,]/g, " ")
    .split(/\s+/)
    .filter((w) => w && !WEATHER_WORDS.has(w))
    .join(" ")
    .trim();
  return city || null;
}

function weatherText(code: number): string {
  const map: Record<number, string> = {
    0: "clear sky",
    1: "mainly clear",
    2: "partly cloudy",
    3: "overcast",
    45: "fog",
    48: "freezing fog",
    51: "light drizzle",
    53: "drizzle",
    55: "heavy drizzle",
    61: "light rain",
    63: "rain",
    65: "heavy rain",
    66: "freezing rain",
    67: "freezing rain",
    71: "light snow",
    73: "snow",
    75: "heavy snow",
    80: "rain showers",
    81: "rain showers",
    82: "heavy rain showers",
    95: "thunderstorm",
    96: "thunderstorm with hail",
    99: "thunderstorm with hail",
  };
  return map[code] || "unclear weather";
}

interface GeoResult {
  results?: { name?: string; latitude?: number; longitude?: number; country?: string }[];
}

async function weatherResult(query: string): Promise<SearchResult | null> {
  const city = weatherCity(query);
  if (!city) return null;
  const geoRes = await fetchWithTimeout(
    `https://geocoding-api.open-meteo.com/v1/search?name=${encodeURIComponent(city)}&count=1&language=en&format=json`,
  );
  if (!geoRes.ok) return null;
  const geo = (await geoRes.json()) as GeoResult;
  const place = geo.results?.[0];
  if (!place || typeof place.latitude !== "number" || typeof place.longitude !== "number") return null;

  const wxRes = await fetchWithTimeout(
    `https://api.open-meteo.com/v1/forecast?latitude=${place.latitude}&longitude=${place.longitude}` +
      "&current=temperature_2m,apparent_temperature,relative_humidity_2m,weather_code,wind_speed_10m" +
      "&daily=temperature_2m_max,temperature_2m_min&timezone=auto&forecast_days=1",
  );
  if (!wxRes.ok) return null;
  const wx = (await wxRes.json()) as {
    current?: {
      temperature_2m?: number;
      apparent_temperature?: number;
      relative_humidity_2m?: number;
      weather_code?: number;
      wind_speed_10m?: number;
    };
    daily?: { temperature_2m_max?: number[]; temperature_2m_min?: number[] };
  };
  const cur = wx.current || {};
  const name = place.name || city;
  const bits: string[] = [];
  if (typeof cur.temperature_2m === "number") bits.push(`${Math.round(cur.temperature_2m)}°C`);
  if (typeof cur.apparent_temperature === "number") bits.push(`feels like ${Math.round(cur.apparent_temperature)}°C`);
  if (typeof cur.weather_code === "number") bits.push(weatherText(cur.weather_code));
  if (typeof cur.relative_humidity_2m === "number") bits.push(`humidity ${Math.round(cur.relative_humidity_2m)}%`);
  if (typeof cur.wind_speed_10m === "number") bits.push(`wind ${Math.round(cur.wind_speed_10m)} km/h`);
  const maxT = wx.daily?.temperature_2m_max?.[0];
  const minT = wx.daily?.temperature_2m_min?.[0];
  if (typeof maxT === "number" && typeof minT === "number") {
    bits.push(`today ${Math.round(minT)}°C to ${Math.round(maxT)}°C`);
  }
  if (!bits.length) return null;
  return {
    title: `Live weather in ${name}`,
    url: `https://open-meteo.com/`,
    snippet: `${name}: ${bits.join(", ")}.`,
  };
}

async function duckDuckGoInstant(query: string): Promise<SearchResult[]> {
  const res = await fetchWithTimeout(
    `https://api.duckduckgo.com/?q=${encodeURIComponent(query)}&format=json&no_html=1&skip_disambig=1`,
  );
  if (!res.ok) return [];
  const data = (await res.json()) as {
    AbstractText?: string;
    AbstractURL?: string;
    Heading?: string;
    RelatedTopics?: { Text?: string; FirstURL?: string }[];
  };
  const out: SearchResult[] = [];
  if (data.AbstractText) {
    out.push({
      title: clean(data.Heading || "Instant answer", 140),
      url: String(data.AbstractURL || "").slice(0, 300),
      snippet: clean(data.AbstractText, 320),
    });
  }
  for (const topic of (data.RelatedTopics || []).slice(0, 3)) {
    if (topic && topic.Text) {
      out.push({ title: clean(topic.Text, 80), url: String(topic.FirstURL || "").slice(0, 300), snippet: clean(topic.Text, 320) });
    }
  }
  return out;
}

async function wikipediaResults(query: string): Promise<SearchResult[]> {
  const out: SearchResult[] = [];
  const searchRes = await fetchWithTimeout(
    `https://en.wikipedia.org/w/api.php?action=query&list=search&srsearch=${encodeURIComponent(query)}&format=json&srlimit=2&origin=*`,
  );
  if (searchRes.ok) {
    const data = (await searchRes.json()) as { query?: { search?: { title?: string; snippet?: string }[] } };
    const hits = data.query?.search || [];
    for (const hit of hits) {
      if (!hit.title) continue;
      out.push({
        title: clean(hit.title, 140),
        url: `https://en.wikipedia.org/wiki/${encodeURIComponent(hit.title.replace(/ /g, "_"))}`,
        snippet: clean(hit.snippet, 320),
      });
    }
    const first = hits[0]?.title;
    if (first) {
      try {
        const sumRes = await fetchWithTimeout(
          `https://en.wikipedia.org/api/rest_v1/page/summary/${encodeURIComponent(first.replace(/ /g, "_"))}?redirect=true`,
        );
        if (sumRes.ok) {
          const summary = (await sumRes.json()) as { extract?: string; content_urls?: { desktop?: { page?: string } } };
          if (summary.extract) {
            out.unshift({
              title: clean(first, 140),
              url: String(summary.content_urls?.desktop?.page || out[0].url).slice(0, 300),
              snippet: clean(summary.extract, 360),
            });
          }
        }
      } catch {
        // The search snippet is enough.
      }
    }
  }
  return out;
}

async function googleNews(query: string): Promise<SearchResult[]> {
  const res = await fetchWithTimeout(
    `https://news.google.com/rss/search?q=${encodeURIComponent(query)}&hl=en-IN&gl=IN&ceid=IN:en`,
    { headers: { "user-agent": "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/126 Mobile Safari/537.36" } },
  );
  if (!res.ok) return [];
  const xml = await res.text();
  const items = xml.split("<item>").slice(1, 6);
  const out: SearchResult[] = [];
  for (const item of items) {
    const title = item.match(/<title>([\s\S]*?)<\/title>/)?.[1] || "";
    const link = item.match(/<link>([\s\S]*?)<\/link>/)?.[1] || "";
    const date = item.match(/<pubDate>([\s\S]*?)<\/pubDate>/)?.[1] || "";
    const decodedTitle = clean(title.replace(/<!\[CDATA\[|\]\]>/g, ""), 160);
    if (!decodedTitle) continue;
    const dateText = date ? ` (${clean(date, 30)})` : "";
    out.push({
      title: decodedTitle,
      url: clean(link, 300),
      snippet: `${decodedTitle}${dateText}`.slice(0, 320),
    });
  }
  return out;
}
