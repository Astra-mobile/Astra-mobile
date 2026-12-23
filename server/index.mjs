import http from "node:http";

const PORT = Number(process.env.PORT || 3000);
const API_KEY = process.env.OPENAI_API_KEY || "";
const MODEL = process.env.OPENAI_MODEL || "gpt-4.1-mini";
const APP_TOKEN = process.env.APP_ACCESS_TOKEN || "";

const requests = new Map();

function send(res, status, data) {
  res.writeHead(status, {
    "Content-Type": "application/json; charset=utf-8",
    "Cache-Control": "no-store"
  });
  res.end(JSON.stringify(data));
}

function allowed(req) {
  if (!APP_TOKEN) return false;
  return req.headers.authorization === `Bearer ${APP_TOKEN}`;
}

const server = http.createServer(async (req, res) => {
  if (req.method === "OPTIONS") {
    res.writeHead(204);
    return res.end();
  }

  if (req.url === "/health" && req.method === "GET") {
    return send(res, 200, {
      service: "Astra Mobile",
      status: "online",
      aiConfigured: Boolean(API_KEY)
    });
  }

  if (req.url !== "/v1/chat" || req.method !== "POST") {
    return send(res, 404, { error: "Rota não encontrada." });
  }

  if (!allowed(req)) {
    return send(res, 401, { error: "Acesso não autorizado." });
  }

  const ip = req.socket.remoteAddress || "unknown";
  const now = Date.now();
  const previous = requests.get(ip) || [];
  const recent = previous.filter(time => now - time < 60000);

  if (recent.length >= 20) {
    return send(res, 429, { error: "Limite temporário de solicitações." });
  }

  recent.push(now);
  requests.set(ip, recent);

  try {
    let body = "";
    for await (const chunk of req) {
      body += chunk;
      if (body.length > 30000) {
        return send(res, 413, { error: "Mensagem muito grande." });
      }
    }

    const data = JSON.parse(body);
    const messages = data.messages;

    if (!Array.isArray(messages) || messages.length === 0 ||
        messages.length > 20) {
      return send(res, 400, { error: "Histórico inválido." });
    }

    const valid = messages.every(m =>
      ["system", "user", "assistant"].includes(m.role) &&
      typeof m.content === "string" &&
      m.content.length <= 6000
    );

    if (!valid) {
      return send(res, 400, { error: "Formato de mensagem inválido." });
    }

    if (!API_KEY) {
      return send(res, 503, {
        error: "IA ainda não configurada.",
        code: "AI_NOT_CONFIGURED"
      });
    }

    const response = await fetch(
      "https://api.openai.com/v1/chat/completions",
      {
        method: "POST",
        headers: {
          "Authorization": `Bearer ${API_KEY}`,
          "Content-Type": "application/json"
        },
        body: JSON.stringify({
          model: MODEL,
          messages,
          temperature: 0.7
        })
      }
    );

    const result = await response.json();

    if (!response.ok) {
      return send(res, response.status, {
        error: result.error?.message || "Falha no serviço de IA."
      });
    }

    return send(res, 200, {
      reply: result.choices?.[0]?.message?.content || ""
    });
  } catch (error) {
    return send(res, 500, { error: "Erro interno do servidor." });
  }
});

server.listen(PORT, "0.0.0.0", () => {
  console.log(`Astra Backend ativo na porta ${PORT}`);
});
