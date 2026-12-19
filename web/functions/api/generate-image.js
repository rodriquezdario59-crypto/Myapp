const json = (data, status = 200) =>
  new Response(JSON.stringify(data), {
    status,
    headers: {
      "Content-Type": "application/json; charset=utf-8",
      "Cache-Control": "no-store",
      "X-Content-Type-Options": "nosniff"
    }
  });

export async function onRequestPost({ request, env }) {
  if (!env.AI) {
    return json({
      error: "El motor de imágenes todavía no está activado en Cloudflare Pages. Falta añadir la conexión Workers AI y volver a publicar."
    }, 503);
  }

  let body;
  try {
    body = await request.json();
  } catch {
    return json({ error: "La solicitud no contiene datos válidos." }, 400);
  }

  const prompt = typeof body.prompt === "string" ? body.prompt.trim() : "";
  const aspect = ["9:16", "1:1", "16:9"].includes(body.aspect) ? body.aspect : "1:1";

  if (!prompt) return json({ error: "Escribe una descripción para la imagen." }, 400);
  if (prompt.length > 1800) return json({ error: "La descripción es demasiado larga (máximo 1.800 caracteres)." }, 400);

  const framing = {
    "9:16": "Vertical portrait composition, tall 9:16 framing.",
    "1:1": "Square 1:1 composition.",
    "16:9": "Wide landscape 16:9 composition."
  }[aspect];

  try {
    const result = await env.AI.run("@cf/black-forest-labs/flux-1-schnell", {
      prompt: framing + " " + prompt,
      steps: 4
    });

    if (!result || typeof result.image !== "string" || !result.image.length) {
      return json({ error: "El motor respondió, pero no entregó una imagen. Inténtalo de nuevo." }, 502);
    }

    return json({
      image: result.image,
      mimeType: "image/jpeg",
      model: "FLUX.1 schnell",
      aspect,
      generatedAt: new Date().toISOString()
    });
  } catch (error) {
    const message = String(error && error.message ? error.message : error);
    return json({
      error: message.includes("limit") || message.includes("quota")
        ? "Se alcanzó el límite gratuito diario de Cloudflare Workers AI. La cuota se restablece diariamente."
        : "No se pudo generar la imagen. Revisa la conexión Workers AI de Cloudflare y vuelve a intentarlo."
    }, 502);
  }
}

export async function onRequestGet() {
  return json({
    service: "MYAPP AI STUDIO Image API",
    model: "@cf/black-forest-labs/flux-1-schnell",
    status: "configured-by-cloudflare-binding",
    method: "POST"
  });
}
