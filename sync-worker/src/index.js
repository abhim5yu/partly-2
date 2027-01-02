const API = "https://api.github.com";
const PART_FIELDS = ["partNumber", "name", "model", "variant", "price", "rawBarcodeValue", "addedAt", "editedAt", "lastUsedAt", "usageCount"];

function json(data, status = 200) {
  return new Response(JSON.stringify(data), {
    status,
    headers: { "content-type": "application/json; charset=utf-8", "cache-control": "no-store" }
  });
}

async function github(path, token, init = {}) {
  return fetch(API + path, {
    ...init,
    headers: {
      "Accept": "application/vnd.github+json",
      "Authorization": `Bearer ${token}`,
      "X-GitHub-Api-Version": "2022-11-28",
      "User-Agent": "PartsPicker-Sync",
      ...(init.headers || {})
    }
  });
}

function normalizePart(value) {
  if (!value || typeof value !== "object" || Array.isArray(value)) return null;
  const partNumber = String(value.partNumber || "").trim();
  if (!partNumber || partNumber.length > 64) return null;
  const clean = { partNumber };
  for (const field of PART_FIELDS.slice(1)) {
    if (field in value) {
      if (["addedAt", "editedAt", "lastUsedAt", "usageCount"].includes(field)) {
        const n = Number(value[field]);
        if (Number.isFinite(n)) clean[field] = n;
      } else {
        clean[field] = String(value[field] ?? "").slice(0, 500);
      }
    }
  }
  return clean;
}

function encodeBase64Utf8(value) {
  const bytes = new TextEncoder().encode(value);
  let binary = "";
  for (let i = 0; i < bytes.length; i += 0x8000) {
    binary += String.fromCharCode(...bytes.subarray(i, i + 0x8000));
  }
  return btoa(binary);
}

function decodeBase64Utf8(value) {
  const binary = atob(value.replace(/\n/g, ""));
  const bytes = Uint8Array.from(binary, c => c.charCodeAt(0));
  return new TextDecoder().decode(bytes);
}


async function readUserFile(file, token, repoPath) {
  let encoded = String(file.content || "");
  if (!encoded.trim()) {
    if (!file.sha) throw new Error("GitHub file content is missing.");
    const blobPath = repoPath.replace("/contents/", "/git/blobs/") + file.sha;
    const blobResponse = await github(blobPath, token);
    if (!blobResponse.ok) throw new Error("Could not retrieve the complete GitHub data blob.");
    const blob = await blobResponse.json();
    if (blob.encoding !== "base64" || typeof blob.content !== "string" || !blob.content.trim()) {
      throw new Error("GitHub returned an unsupported data encoding.");
    }
    encoded = blob.content;
  }
  const parsed = JSON.parse(decodeBase64Utf8(encoded));
  if (!parsed || typeof parsed !== "object" || !Array.isArray(parsed.parts)) {
    throw new Error("Existing GitHub data does not contain a valid parts array.");
  }
  const normalized = parsed.parts.map(normalizePart);
  if (normalized.some(part => !part)) {
    throw new Error("Existing GitHub data contains invalid part records.");
  }
  return normalized;
}

async function handleSync(request, env) {
  const auth = request.headers.get("Authorization") || "";
  const match = auth.match(/^Bearer\s+(.+)$/i);
  if (!match) return json({ error: "GitHub sign-in is required." }, 401);

  const userResponse = await github("/user", match[1]);
  if (!userResponse.ok) return json({ error: "GitHub authentication failed." }, 401);
  const user = await userResponse.json();
  const username = String(user.login || "");
  if (!/^[A-Za-z0-9-]{1,39}$/.test(username)) return json({ error: "Invalid GitHub account." }, 400);

  const path = `/repos/${env.REPO_OWNER}/${env.REPO_NAME}/contents/users/${username}.json`;
  if (request.method === "GET") {
    const response = await github(path, env.GITHUB_TOKEN);
    if (response.status === 404) return json({ ok: true, username, parts: [] });
    if (!response.ok) return json({ error: "Could not read the user's GitHub data." }, 502);
    const file = await response.json();
    try {
      const parts = await readUserFile(file, env.GITHUB_TOKEN, path);
      return json({ ok: true, username, parts });
    } catch {
      return json({ error: "Existing user data is unreadable. No data was changed." }, 500);
    }
  }

  let payload;
  try { payload = await request.json(); }
  catch { return json({ error: "Invalid JSON body." }, 400); }
  if (!Array.isArray(payload.parts) || payload.parts.length > 5000) {
    return json({ error: "Expected a parts array (maximum 5,000 records)." }, 400);
  }

  const incoming = payload.parts.map(normalizePart).filter(Boolean);
  if (incoming.length !== payload.parts.length) {
    return json({ error: "One or more part records are invalid." }, 400);
  }

  const headers = { "Content-Type": "application/json" };
  for (let attempt = 0; attempt < 3; attempt++) {
    const currentResponse = await github(path, env.GITHUB_TOKEN);
    let existing = [];
    let sha;
    if (currentResponse.status === 200) {
      const file = await currentResponse.json();
      sha = file.sha;
      try {
        existing = await readUserFile(file, env.GITHUB_TOKEN, path);
      } catch {
        return json({ error: "Existing user data is unreadable; no changes were made." }, 500);
      }
    } else if (currentResponse.status !== 404) {
      return json({ error: "Could not read the user's GitHub data." }, 502);
    }

    const merged = new Map();
    for (const part of existing) merged.set(part.partNumber.trim().toUpperCase(), part);
    for (const part of incoming) {
      const key = part.partNumber.trim().toUpperCase();
      const previous = merged.get(key) || {};
      merged.set(key, { ...previous, ...part, partNumber: part.partNumber });
    }

    const content = JSON.stringify({
      schemaVersion: 1,
      username,
      updatedAt: new Date().toISOString(),
      parts: [...merged.values()]
    }, null, 2);
    const body = { message: `Sync parts for ${username}`, content: encodeBase64Utf8(content) };
    if (sha) body.sha = sha;
    const writeResponse = await github(path, env.GITHUB_TOKEN, {
      method: "PUT",
      headers,
      body: JSON.stringify(body)
    });
    if (writeResponse.ok) {
      return json({ ok: true, username, file: `users/${username}.json`, count: merged.size });
    }
    if (writeResponse.status !== 409 && writeResponse.status !== 422) {
      return json({ error: "GitHub could not save the user's data." }, 502);
    }
  }
  return json({ error: "Sync conflicted with another update. Retry shortly." }, 409);
}

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    if (request.method === "OPTIONS") {
      return new Response(null, { status: 204, headers: {
        "Access-Control-Allow-Origin": "*",
        "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
        "Access-Control-Allow-Headers": "Authorization, Content-Type",
        "Access-Control-Max-Age": "86400"
      }});
    }
    if (url.pathname === "/health" && request.method === "GET") return json({ ok: true });
    if (request.method === "GET" && url.pathname === "/public/latest-release") {
      const upstream = await fetch("https://api.github.com/repos/abhim5yu/partly-2/releases/latest", { headers: {
        "Accept": "application/vnd.github+json", "User-Agent": "PartsPicker-Sync", "Authorization": `Bearer ${env.GITHUB_TOKEN}`, "X-GitHub-Api-Version": "2022-11-28"
      }});
      return new Response(await upstream.text(), { status: upstream.status, headers: {
        "content-type": upstream.headers.get("content-type") || "application/json", "cache-control": "no-store"
      }});
    }
    if (request.method === "GET" && url.pathname === "/public/latest-pr") {
      const upstream = await fetch("https://api.github.com/repos/abhim5yu/partly-2/pulls?state=open&sort=updated&direction=desc&per_page=1", { headers: {
        "Accept": "application/vnd.github+json", "User-Agent": "PartsPicker-Sync"
      }});
      return new Response(await upstream.text(), { status: upstream.status, headers: {
        "content-type": upstream.headers.get("content-type") || "application/json", "cache-control": "no-store"
      }});
    }

    if (url.pathname === "/oauth/user" && request.method === "GET") {
      const auth = request.headers.get("Authorization") || "";
      if (!/^Bearer\s+.+$/i.test(auth)) return json({ error: "GitHub sign-in is required." }, 401);
      const upstream = await fetch("https://api.github.com/user", { headers: {
        "Accept": "application/vnd.github+json",
        "Authorization": auth,
        "X-GitHub-Api-Version": "2022-11-28",
        "User-Agent": "PartsPicker-Sync"
      }});
      return new Response(await upstream.text(), { status: upstream.status, headers: {
        "content-type": upstream.headers.get("content-type") || "application/json",
        "cache-control": "no-store"
      }});
    }
    if (request.method === "POST" && (url.pathname === "/oauth/device" || url.pathname === "/oauth/token")) {
      const upstreamPath = url.pathname === "/oauth/device"
        ? "/login/device/code"
        : "/login/oauth/access_token";
      const upstream = await fetch("https://github.com" + upstreamPath, {
        method: "POST",
        headers: {
          "Accept": "application/json",
          "Content-Type": "application/json",
          "User-Agent": "PartsPicker-Sync"
        },
        body: await request.text()
      });
      const responseText = await upstream.text();
      return new Response(responseText, {
        status: upstream.status,
        headers: { "content-type": upstream.headers.get("content-type") || "application/json", "cache-control": "no-store" }
      });
    }
    if (url.pathname === "/sync" && (request.method === "GET" || request.method === "POST")) {
      if (!env.GITHUB_TOKEN || !env.REPO_OWNER || !env.REPO_NAME) {
        return json({ error: "Sync service is not configured." }, 503);
      }
      return handleSync(request, env);
    }
    return json({ error: "Not found." }, 404);
  }
};
