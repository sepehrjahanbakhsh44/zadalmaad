const JSON_HEADERS = {
  "content-type": "application/json; charset=utf-8",
  "cache-control": "no-store"
};

function response(data, status = 200) {
  return new Response(JSON.stringify(data), { status, headers: JSON_HEADERS });
}

function clean(value, max) {
  return typeof value === "string" ? value.trim().slice(0, max) : "";
}

function repoPath(env, path) {
  return `https://api.github.com/repos/${env.GITHUB_OWNER}/${env.GITHUB_REPO}/contents/${path}`;
}

async function githubRequest(env, path, options = {}) {
  if (!env.GITHUB_TOKEN) throw new Error("GITHUB_TOKEN is not configured");
  return fetch(repoPath(env, path), {
    ...options,
    headers: {
      "Accept": "application/vnd.github+json",
      "Authorization": `Bearer ${env.GITHUB_TOKEN}`,
      "X-GitHub-Api-Version": "2022-11-28",
      "User-Agent": "ZadAlMaad-Announcements",
      ...(options.headers || {})
    }
  });
}

async function readFeed(env) {
  const url = `https://raw.githubusercontent.com/${env.GITHUB_OWNER}/${env.GITHUB_REPO}/${env.GITHUB_BRANCH}/${env.GITHUB_ANNOUNCEMENTS_PATH}`;
  const res = await fetch(url, { headers: { "cache-control": "no-cache" } });
  if (!res.ok) {
    if (res.status === 404) return { schemaVersion: 1, updatedAt: null, announcements: [] };
    throw new Error(`Feed read failed: ${res.status}`);
  }
  const feed = await res.json();
  if (!Array.isArray(feed.announcements)) feed.announcements = [];
  return feed;
}

async function writeContent(env, path, contentBase64, message, sha) {
  const payload = {
    message,
    content: contentBase64,
    branch: env.GITHUB_BRANCH
  };
  if (sha) payload.sha = sha;
  const res = await githubRequest(env, path, {
    method: "PUT",
    headers: { "content-type": "application/json" },
    body: JSON.stringify(payload)
  });
  if (!res.ok) throw new Error(`GitHub write failed (${res.status}): ${(await res.text()).slice(0, 500)}`);
  return res.json();
}

function utf8Base64(text) {
  const bytes = new TextEncoder().encode(text);
  let binary = "";
  for (let i = 0; i < bytes.length; i += 0x8000) {
    binary += String.fromCharCode(...bytes.subarray(i, i + 0x8000));
  }
  return btoa(binary);
}

function decodeBase64Utf8(value) {
  const binary = atob(value.replace(/\s/g, ""));
  const bytes = Uint8Array.from(binary, c => c.charCodeAt(0));
  return new TextDecoder().decode(bytes);
}

function safeImageExtension(mime) {
  if (mime === "image/png") return "png";
  if (mime === "image/webp") return "webp";
  return "jpg";
}

async function getContentSha(env, path) {
  const res = await githubRequest(env, path, { method: "GET" });
  if (res.status === 404) return null;
  if (!res.ok) throw new Error(`Could not inspect GitHub file ${path}: ${res.status}`);
  const file = await res.json();
  return file.sha || null;
}

async function getFeedFile(env) {
  const res = await githubRequest(env, env.GITHUB_ANNOUNCEMENTS_PATH);
  if (res.status === 404) return { feed: { schemaVersion: 1, updatedAt: null, announcements: [] }, sha: null };
  if (!res.ok) throw new Error(`Could not read feed from GitHub: ${res.status}`);
  const file = await res.json();
  return { feed: JSON.parse(decodeBase64Utf8(file.content)), sha: file.sha };
}

async function publish(env, input) {
  const title = clean(input.title, 100);
  const body = clean(input.body, 5000);
  if (!title || !body) return response({ error: "عنوان و متن اعلان الزامی است." }, 400);

  const requestedId = clean(input.id, 80);
  if (requestedId && !/^[A-Za-z0-9_-]{1,80}$/.test(requestedId)) {
    return response({ error: "شناسه اعلان معتبر نیست." }, 400);
  }
  const id = requestedId || crypto.randomUUID();
  let imageUrl = clean(input.imageUrl, 2048);
  if (imageUrl && (!imageUrl.startsWith("https://") ||
      !imageUrl.startsWith(`https://raw.githubusercontent.com/${env.GITHUB_OWNER}/${env.GITHUB_REPO}/`))) {
    return response({ error: "نشانی تصویر باید از مخزن رسمی اعلان‌ها باشد." }, 400);
  }
  const rawImageBase64 = typeof input.imageBase64 === "string" ? input.imageBase64.trim() : "";
  if (rawImageBase64.length > 5_600_000) return response({ error: "حجم تصویر بیش از حد مجاز است." }, 413);
  const imageBase64 = rawImageBase64;
  const mime = clean(input.imageMimeType, 40) || "image/jpeg";

  if (imageBase64) {
    if (!["image/jpeg", "image/png", "image/webp"].includes(mime)) {
      return response({ error: "فرمت تصویر باید JPG، PNG یا WebP باشد." }, 400);
    }
    const encodedImage = imageBase64.replace(/^data:image\/[^;]+;base64,/, "");
    if (!/^[A-Za-z0-9+/]+={0,2}$/.test(encodedImage)) return response({ error: "داده تصویر معتبر نیست." }, 400);
    const raw = atob(encodedImage);
    if (raw.length > 4 * 1024 * 1024) return response({ error: "حجم تصویر باید کمتر از ۴ مگابایت باشد." }, 413);
    const ext = safeImageExtension(mime);
    const imagePath = `announcement-images/${id}.${ext}`;
    const existingImageSha = await getContentSha(env, imagePath);
    await writeContent(env, imagePath, encodedImage, `Add announcement image ${id}`, existingImageSha);
    imageUrl = `https://raw.githubusercontent.com/${env.GITHUB_OWNER}/${env.GITHUB_REPO}/${env.GITHUB_BRANCH}/${imagePath}`;
  }

  const { feed, sha } = await getFeedFile(env);
  const now = new Date().toISOString();
  const item = { id, title, body, imageUrl: imageUrl || null, publishedAt: now, published: true };
  if (!Array.isArray(feed.announcements)) feed.announcements = [];
  const index = feed.announcements.findIndex(x => x.id === id);
  if (index >= 0) feed.announcements[index] = item;
  else feed.announcements.unshift(item);
  feed.schemaVersion = 1;
  feed.updatedAt = now;
  feed.announcements = feed.announcements.filter(x => x && x.published === true).slice(0, 100);
  await writeContent(env, env.GITHUB_ANNOUNCEMENTS_PATH, utf8Base64(JSON.stringify(feed, null, 2) + "\n"), `Publish announcement: ${title}`, sha);
  return response({ ok: true, announcement: item });
}

async function assist(env, input) {
  if (!env.OPENAI_API_KEY) throw new Error("OPENAI_API_KEY is not configured");
  const title = clean(input.title, 100);
  const body = clean(input.body, 5000);
  const prompt = [
    "You are the Persian-language editorial assistant for the ZadAlMaad Islamic calendar app.",
    "Improve the supplied announcement in clear, respectful, accurate Persian. Do not invent religious quotations, dates, rulings, sources, or facts. Preserve the author's meaning. If the input is ambiguous, keep it conservative.",
    "Return only a JSON object with string keys title and body. Do not add markdown fences.",
    "Draft title: " + title,
    "Draft body: " + body
  ].join("\n\n");
  const content = [{ type: "input_text", text: prompt }];
  const rawImageDataUrl = typeof input.imageDataUrl === "string" ? input.imageDataUrl.trim() : "";
  if (rawImageDataUrl.length > 5_600_000) return response({ error: "حجم تصویر بیش از حد مجاز است." }, 413);
  if (rawImageDataUrl && !/^data:image\/(jpeg|png|webp);base64,/i.test(rawImageDataUrl)) {
    return response({ error: "فرمت تصویر باید JPG، PNG یا WebP باشد." }, 400);
  }
  if (rawImageDataUrl) content.push({ type: "input_image", image_url: rawImageDataUrl });
  const res = await fetch("https://api.openai.com/v1/responses", {
    method: "POST",
    headers: {
      "Authorization": `Bearer ${env.OPENAI_API_KEY}`,
      "content-type": "application/json"
    },
    body: JSON.stringify({
      model: env.OPENAI_MODEL || "gpt-4.1-mini",
      input: [{ role: "user", content }],
      max_output_tokens: 1200
    })
  });
  if (!res.ok) throw new Error(`OpenAI request failed (${res.status}): ${(await res.text()).slice(0, 400)}`);
  const data = await res.json();
  const text = (data.output || []).flatMap(x => x.content || []).filter(x => x.type === "output_text").map(x => x.text).join("\n");
  const start = text.indexOf("{");
  const end = text.lastIndexOf("}");
  if (start < 0 || end <= start) throw new Error("AI response did not contain valid JSON");
  const suggestion = JSON.parse(text.slice(start, end + 1));
  return response({
    ok: true,
    suggestion: {
      title: clean(suggestion.title, 100),
      body: clean(suggestion.body, 5000)
    }
  });
}

async function editImage(env, input) {
  if (!env.OPENAI_API_KEY) throw new Error("OPENAI_API_KEY is not configured");
  const rawImageDataUrl = typeof input.imageDataUrl === "string" ? input.imageDataUrl.trim() : "";
  if (rawImageDataUrl.length > 5_600_000) return response({ error: "حجم تصویر بیش از حد مجاز است." }, 413);
  const imageDataUrl = rawImageDataUrl;
  if (!imageDataUrl.startsWith("data:image/")) {
    return response({ error: "ابتدا یک تصویر معتبر انتخاب کنید." }, 400);
  }
  const prompt = clean(input.prompt, 2000) || "Improve this image for a polished, respectful Persian Islamic calendar app announcement. Preserve the subject and any meaningful religious details. Improve composition, lighting, clarity, and visual balance. Do not add text, logos, religious symbols, or factual claims that are not present in the source.";
  const res = await fetch("https://api.openai.com/v1/images/edits", {
    method: "POST",
    headers: {
      "Authorization": `Bearer ${env.OPENAI_API_KEY}`,
      "content-type": "application/json"
    },
    body: JSON.stringify({
      model: env.OPENAI_IMAGE_MODEL || "gpt-image-2.6-flare",
      images: [{ image_url: imageDataUrl }],
      prompt,
      size: "auto",
      quality: "medium",
      output_format: "jpeg"
    })
  });
  if (!res.ok) throw new Error(`OpenAI image edit failed (${res.status}): ${(await res.text()).slice(0, 400)}`);
  const data = await res.json();
  const edited = data.data?.[0]?.b64_json;
  if (!edited) throw new Error("OpenAI image edit returned no image data");
  return response({ ok: true, imageBase64: edited, imageMimeType: "image/jpeg" });
}

async function removeAnnouncement(env, input) {
  const id = clean(input.id, 80);
  if (!id) return response({ error: "شناسه اعلان الزامی است." }, 400);
  const { feed, sha } = await getFeedFile(env);
  const before = feed.announcements.length;
  feed.announcements = feed.announcements.filter(x => x.id !== id);
  if (feed.announcements.length === before) return response({ error: "اعلان پیدا نشد." }, 404);
  feed.updatedAt = new Date().toISOString();
  await writeContent(env, env.GITHUB_ANNOUNCEMENTS_PATH, utf8Base64(JSON.stringify(feed, null, 2) + "\n"), `Delete announcement ${id}`, sha);
  return response({ ok: true, id });
}

function authorized(request, env) {
  const expected = env.ADMIN_API_TOKEN;
  const supplied = request.headers.get("authorization") || "";
  return Boolean(expected && supplied === `Bearer ${expected}`);
}

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    if (request.method === "OPTIONS") {
      return new Response(null, { status: 204, headers: {
        "Access-Control-Allow-Origin": "*",
        "Access-Control-Allow-Methods": "GET,POST,OPTIONS",
        "Access-Control-Allow-Headers": "Content-Type,Authorization"
      }});
    }
    try {
      if (request.method === "GET" && url.pathname === "/announcements") {
        const feed = await readFeed(env);
        return response(feed);
      }
      if (request.method === "GET" && url.pathname === "/health") return response({ ok: true, service: "zadalmaad-announcements" });
      if (request.method === "POST" && url.pathname.startsWith("/admin/")) {
        if (!authorized(request, env)) return response({ error: "دسترسی مدیر تأیید نشد." }, 401);
        const input = await request.json();
        if (url.pathname === "/admin/assist") return await assist(env, input);
        if (url.pathname === "/admin/image-edit") return await editImage(env, input);
        if (url.pathname === "/admin/publish") return await publish(env, input);
        if (url.pathname === "/admin/delete") return await removeAnnouncement(env, input);
      }
      return response({ error: "Not found" }, 404);
    } catch (error) {
      return response({ error: error?.message || "Internal error" }, 500);
    }
  }
};
