import { createClient } from "npm:@supabase/supabase-js@2";

const cors = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
};

async function sha256(value: string): Promise<string> {
  const bytes = new TextEncoder().encode(value);
  const digest = await crypto.subtle.digest("SHA-256", bytes);
  return Array.from(new Uint8Array(digest)).map((b) => b.toString(16).padStart(2, "0")).join("");
}

Deno.serve(async (req) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: cors });
  const json = (body: unknown, status = 200) =>
    new Response(JSON.stringify(body), { status, headers: { ...cors, "Content-Type": "application/json" } });
  if (req.method !== "POST") return json({ error: "Method not allowed" }, 405);

  try {
    const url = Deno.env.get("SUPABASE_URL");
    const serviceKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
    if (!url || !serviceKey) return json({ error: "Server is not configured" }, 500);

    const form = await req.formData();
    const code = String(form.get("code") || "");
    const supabase = createClient(url, serviceKey);
    const { data: config, error: configError } = await supabase
      .from("verzu_developer_config").select("code_hash").eq("id", 1).single();
    if (configError || !config?.code_hash) return json({ error: "Developer access is not configured" }, 500);

    const candidate = await sha256(code);
    if (candidate.length !== config.code_hash.length ||
        !candidate.split("").every((ch, i) => ch === config.code_hash[i])) {
      return json({ error: "Неверный код разработчика" }, 401);
    }

    if (String(form.get("action") || "") === "verify") return json({ ok: true });

    const title = String(form.get("title") || "").trim().slice(0, 120);
    const artist = String(form.get("artist") || "Неизвестный исполнитель").trim().slice(0, 120);
    const audio = form.get("audio");
    const cover = String(form.get("cover") || "").trim().slice(0, 1000);

    if (!title || !(audio instanceof File)) return json({ error: "Укажи название и выбери аудиофайл" }, 400);
    if (audio.size < 1 || audio.size > 50 * 1024 * 1024) return json({ error: "Файл должен быть меньше 50 МБ" }, 400);
    if (!audio.type.startsWith("audio/") && !/\.(mp3|m4a|aac|ogg|wav|flac)$/i.test(audio.name)) {
      return json({ error: "Поддерживаются MP3, M4A, AAC, OGG, WAV и FLAC" }, 400);
    }

    const ext = (audio.name.split(".").pop() || "mp3").toLowerCase().replace(/[^a-z0-9]/g, "") || "mp3";
    const path = `${crypto.randomUUID()}.${ext}`;
    const { error: uploadError } = await supabase.storage.from("verzu-tracks").upload(path, audio, {
      contentType: audio.type || "audio/mpeg", upsert: false,
    });
    if (uploadError) return json({ error: uploadError.message }, 500);

    const { data: publicData } = supabase.storage.from("verzu-tracks").getPublicUrl(path);
    const { data, error: insertError } = await supabase.from("community_tracks").insert({
      title, artist, audio_path: path, cover_url: cover || null,
    }).select("id,title,artist,audio_path,cover_url,created_at").single();
    if (insertError) {
      await supabase.storage.from("verzu-tracks").remove([path]);
      return json({ error: insertError.message }, 500);
    }
    return json({ track: { ...data, audio_url: publicData.publicUrl } }, 201);
  } catch (error) {
    return json({ error: error instanceof Error ? error.message : "Upload failed" }, 500);
  }
});
