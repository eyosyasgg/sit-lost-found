// This function alone can call the private desktop RPC. Never forward a client
// operation, hash, identity or role directly to the privileged RPC.
const base = Deno.env.get("SUPABASE_URL")!;
const secret = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!;
const utf8 = new TextEncoder();
const encode = (b: Uint8Array) => btoa(String.fromCharCode(...b));
const decode = (s: string) => Uint8Array.from(atob(s), c => c.charCodeAt(0));
const reply = (data: unknown, status = 200) => Response.json(data, {
  status, headers: { "Cache-Control": "no-store" }
});

async function derive(password: string, salt: Uint8Array, iterations: number) {
  const key = await crypto.subtle.importKey("raw", utf8.encode(password), "PBKDF2", false, ["deriveBits"]);
  return new Uint8Array(await crypto.subtle.deriveBits({
    name: "PBKDF2", hash: "SHA-256", iterations, salt: new Uint8Array(salt)
  }, key, 256));
}

Deno.serve(async req => {
  if (req.method !== "POST") return reply({}, 405);
  try {
    if (!req.headers.get("content-type")?.startsWith("application/json")) throw 400;
    const size = Number(req.headers.get("content-length"));
    if (!size || size > 32768) throw 413;
    const input = await req.json();
    if (!input || typeof input !== "object") throw 400;
    const source = req.headers.get("x-forwarded-for")?.split(",")[0].trim() || "unknown";
    const session = req.headers.get("x-sit-session") || "";
    const rpc = async (op: string, body: object, token = session) => {
      const res = await fetch(base + "/rest/v1/rpc/sit_desktop", {
        method: "POST", headers: { apikey: secret, Authorization: "Bearer " + secret,
          "Content-Type": "application/json" },
        body: JSON.stringify({ op, body, token, source }),
        signal: AbortSignal.timeout(10000)
      });
      if (!res.ok) throw 503;
      const result = await res.json();
      if (result.error) throw result.error;
      return result;
    };
    const field = (name: string, limit = 160, optional = false) => {
      const v = input[name] ?? "";
      if (typeof v !== "string" || v.includes("\0") || v.length > limit || (!optional && !v.trim())) throw 400;
      return v.trim();
    };
    const action = field("action", 16);
    if (action === "login" || action === "register") {
      const email = field("email", 254).toLowerCase();
      const pw = input.password;
      if (!email.includes("@") || typeof pw !== "string" || !pw || pw.length > 1024) throw 400;
      if (action === "login") {
        const user = await rpc("credentials", { email }, "");
        const parts = user.hash?.split("$");
        const rounds = parts ? Number(parts[1]) : 600000;
        if (parts && (parts[0] !== "v1" || !Number.isInteger(rounds) || rounds < 100000 || rounds > 2000000)) throw 401;
        const actual = await derive(pw, parts ? decode(parts[2]) : new Uint8Array(16), rounds);
        const expected = parts ? decode(parts[3]) : new Uint8Array(32);
        let mismatch = expected.length ^ actual.length;
        for (let i = 0; i < actual.length; i++) mismatch |= actual[i] ^ expected[i];
        if (!user.id || mismatch) throw 401;
        const token = crypto.randomUUID() + crypto.randomUUID();
        const account = await rpc("session", { id: user.id, hash: user.hash }, token);
        return reply({ token, account });
      }
      const room = input.dorm_number;
      const block = field("dorm_block", 80, true);
      if (pw.length < 12 || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email) ||
          !Number.isInteger(room) || room < 0 || room > 999999 || (!block && room)) throw 400;
      const account = { email, full_name: field("full_name"), student_id: field("student_id", 64),
        phone: field("phone", 48), telegram: "@" + field("telegram", 80).replace(/^@/, ""),
        dorm_block: block || "Off-Campus", dorm_number: room };
      const salt = crypto.getRandomValues(new Uint8Array(16));
      const hash = ["v1", 600000, encode(salt), encode(await derive(pw, salt, 600000))].join("$");
      return reply(await rpc("register", { ...account, hash }, ""));
    }
    if (!/^[a-f0-9-]{72}$/.test(session)) throw 401;
    switch (action) {
      case "logout": return reply(await rpc("logout", {}));
      case "feed": {
        const offset = input.offset ?? 0;
        if (!Number.isInteger(offset) || offset < 0 || offset > 1000000) throw 400;
        return reply(await rpc("feed", { offset }));
      }
      case "resolve": return reply(await rpc("resolve", { id: field("id") }));
      case "reserve": {
        const extension = field("extension", 3);
        if (!["jpg", "png"].includes(extension)) throw 400;
        return reply(await rpc("reserve", { extension }));
      }
      case "insert": {
        const kind = field("report_type");
        if (kind !== "LOST" && kind !== "FOUND") throw 400;
        const image = field("image_url", 2048, true);
        if (image && !/^sit-photo:[a-f0-9-]{36}\.(png|jpg)$/.test(image)) {
          if (!URL.canParse(image) || !["http:", "https:"].includes(new URL(image).protocol) || /\s/.test(image)) throw 400;
        }
        const detail = kind === "LOST"
          ? { last_seen_time: field("last_seen_time", 300), urgent: input.urgent === true }
          : { dropoff_location: field("dropoff_location", 300),
              verification_question: field("verification_question", 400, true) || null };
        return reply(await rpc("insert", { ...detail, report_type: kind, title: field("title"),
          description: field("description", 4000), category_tag: field("category_tag", 80),
          location: field("location", 300), image_url: image || null }));
      }
      default: throw 400;
    }
  } catch (error) {
    const status = typeof error === "number" && error >= 400 && error <= 599 ? error : 500;
    return reply({ error: status }, status);
  }
});
