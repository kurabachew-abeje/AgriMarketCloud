import { createClient } from "npm:@supabase/supabase-js@2";

type JsonRecord = Record<string, unknown>;
type FirebaseAccount = {
  project_id: string;
  client_email: string;
  private_key: string;
};

const TOKEN_ENDPOINT = "https://oauth2.googleapis.com/token";
const FCM_SCOPE = "https://www.googleapis.com/auth/firebase.messaging";
const MAX_BATCH_SIZE = 50;

let cachedAccessToken: { token: string; expiresAt: number } | null = null;

function asRecord(value: unknown): JsonRecord {
  return value !== null && typeof value === "object" && !Array.isArray(value)
    ? value as JsonRecord
    : {};
}

function json(body: unknown, status = 200): Response {
  return Response.json(body, {
    status,
    headers: { "Cache-Control": "no-store" },
  });
}

function constantTimeEqual(left: string, right: string): boolean {
  if (left.length !== right.length) return false;
  let difference = 0;
  for (let index = 0; index < left.length; index++) {
    difference |= left.charCodeAt(index) ^ right.charCodeAt(index);
  }
  return difference === 0;
}

function base64Url(bytes: Uint8Array): string {
  let binary = "";
  for (const byte of bytes) binary += String.fromCharCode(byte);
  return btoa(binary).replace(/=/g, "").replace(/\+/g, "-").replace(/\//g, "_");
}

function encodeJson(value: JsonRecord): string {
  return base64Url(new TextEncoder().encode(JSON.stringify(value)));
}

function serviceClient() {
  const url = Deno.env.get("SUPABASE_URL")?.trim();
  const serviceKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")?.trim();
  if (!url || !serviceKey) throw new Error("Supabase service credentials are unavailable.");
  return createClient(url, serviceKey, {
    auth: { autoRefreshToken: false, persistSession: false },
  });
}

function firebaseAccount(): FirebaseAccount {
  const jsonValue = Deno.env.get("FIREBASE_SERVICE_ACCOUNT_JSON");
  if (!jsonValue) throw new Error("Firebase server credentials are not configured.");
  const account = asRecord(JSON.parse(jsonValue));
  const projectId = String(account.project_id ?? "");
  const clientEmail = String(account.client_email ?? "");
  const privateKey = String(account.private_key ?? "");
  if (
    !/^[a-z0-9][a-z0-9-]{4,62}$/.test(projectId) ||
    !/^[^\s@]+@[^\s@]+$/.test(clientEmail) ||
    !privateKey.includes("BEGIN PRIVATE KEY")
  ) {
    throw new Error("Firebase server credentials are invalid.");
  }
  return { project_id: projectId, client_email: clientEmail, private_key: privateKey };
}

function pemToBytes(privateKey: string): ArrayBuffer {
  const encoded = privateKey
    .replace(/\\n/g, "\n")
    .replace(/-----BEGIN PRIVATE KEY-----/g, "")
    .replace(/-----END PRIVATE KEY-----/g, "")
    .replace(/\s/g, "");
  const binary = atob(encoded);
  const buffer = new ArrayBuffer(binary.length);
  const bytes = new Uint8Array(buffer);
  for (let index = 0; index < binary.length; index++) {
    bytes[index] = binary.charCodeAt(index);
  }
  return buffer;
}

async function signedServiceAssertion(account: FirebaseAccount): Promise<string> {
  const now = Math.floor(Date.now() / 1000);
  const header = encodeJson({ alg: "RS256", typ: "JWT" });
  const claims = encodeJson({
    iss: account.client_email,
    scope: FCM_SCOPE,
    aud: TOKEN_ENDPOINT,
    iat: now,
    exp: now + 3600,
  });
  const unsigned = `${header}.${claims}`;
  const key = await crypto.subtle.importKey(
    "pkcs8",
    pemToBytes(account.private_key),
    { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
    false,
    ["sign"],
  );
  const signature = new Uint8Array(
    await crypto.subtle.sign("RSASSA-PKCS1-v1_5", key, new TextEncoder().encode(unsigned)),
  );
  return `${unsigned}.${base64Url(signature)}`;
}

async function fcmAccessToken(account: FirebaseAccount): Promise<string> {
  if (cachedAccessToken && cachedAccessToken.expiresAt > Date.now() + 60_000) {
    return cachedAccessToken.token;
  }
  const assertion = await signedServiceAssertion(account);
  const body = new URLSearchParams({
    grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer",
    assertion,
  });
  const response = await fetch(TOKEN_ENDPOINT, {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body,
    signal: AbortSignal.timeout(15_000),
  });
  const payload = asRecord(await response.json().catch(() => ({})));
  const token = String(payload.access_token ?? "");
  if (!response.ok || !token) throw new Error("Firebase OAuth authentication failed.");
  const expiresIn = Number(payload.expires_in ?? 3600);
  cachedAccessToken = {
    token,
    expiresAt: Date.now() + Math.max(60, expiresIn) * 1000,
  };
  return token;
}

function fcmError(payload: JsonRecord): { status: string; code: string } {
  const error = asRecord(payload.error);
  const details = Array.isArray(error.details) ? error.details.map(asRecord) : [];
  const fcmDetail = details.find((detail) => String(detail["@type"] ?? "").includes("FcmError"));
  return {
    status: String(error.status ?? ""),
    code: String(fcmDetail?.errorCode ?? ""),
  };
}

async function sendOne(
  admin: ReturnType<typeof serviceClient>,
  account: FirebaseAccount,
  token: string,
  item: JsonRecord,
): Promise<"sent" | "retry" | "failed" | "unregistered"> {
  const accessToken = await fcmAccessToken(account);
  const title = String(item.title ?? "AgriMarket update").slice(0, 150);
  const body = String(item.body ?? "").slice(0, 1000);
  const data = {
    notificationId: String(item.notification_id ?? ""),
    type: String(item.notification_type ?? "notification").slice(0, 80),
    referenceId: String(item.reference_id ?? "").slice(0, 200),
  };

  const response = await fetch(
    `https://fcm.googleapis.com/v1/projects/${encodeURIComponent(account.project_id)}/messages:send`,
    {
      method: "POST",
      headers: {
        Authorization: `Bearer ${accessToken}`,
        "Content-Type": "application/json",
      },
      body: JSON.stringify({ message: { token, notification: { title, body }, data } }),
      signal: AbortSignal.timeout(15_000),
    },
  );
  if (response.ok) return "sent";

  const payload = asRecord(await response.json().catch(() => ({})));
  const providerError = fcmError(payload);
  if (providerError.status === "UNREGISTERED" || providerError.code === "UNREGISTERED") {
    await admin.from("fcm_tokens").delete().eq("id", item.token_id);
    return "unregistered";
  }
  if (response.status === 429 || response.status >= 500 || response.status === 401 || response.status === 403) {
    return "retry";
  }
  return "failed";
}

async function markResult(
  admin: ReturnType<typeof serviceClient>,
  deliveryId: string,
  result: "sent" | "retry" | "failed",
) {
  const { error } = await admin.rpc("finish_notification_push_delivery", {
    p_delivery_id: deliveryId,
    p_success: result === "sent",
    p_retryable: result === "retry",
    p_error: result === "sent" ? null : result === "retry" ? "Provider temporarily unavailable." : "Provider rejected the push payload.",
  });
  if (error) throw new Error("Push delivery state could not be saved.");
}

Deno.serve(async (request) => {
  if (request.method !== "POST") return json({ error: "Method not allowed." }, 405);
  const expectedSecret = Deno.env.get("FCM_DISPATCH_SECRET")?.trim() ?? "";
  const suppliedSecret = request.headers.get("x-dispatch-secret") ?? "";
  if (!expectedSecret || !constantTimeEqual(expectedSecret, suppliedSecret)) {
    return json({ error: "Unauthorized." }, 401);
  }

  try {
    const account = firebaseAccount();
    // Acquire credentials before claiming outbox rows. A configuration or
    // OAuth failure therefore leaves every delivery available for retry.
    await fcmAccessToken(account);
    const admin = serviceClient();
    const { data, error } = await admin.rpc("claim_notification_push_batch", {
      p_limit: MAX_BATCH_SIZE,
    });
    if (error) throw new Error("Push outbox could not be claimed.");
    const items = Array.isArray(data) ? data.map(asRecord) : [];

    let sent = 0;
    let retried = 0;
    let failed = 0;
    let removedTokens = 0;
    for (const item of items) {
      const deliveryId = String(item.delivery_id ?? "");
      const token = String(item.token ?? "");
      if (!deliveryId || !token) {
        if (deliveryId) await markResult(admin, deliveryId, "failed");
        failed++;
        continue;
      }
      try {
        const result = await sendOne(admin, account, token, item);
        if (result === "unregistered") {
          // The token deletion cascades its outbox rows, including this item.
          removedTokens++;
        } else {
          await markResult(admin, deliveryId, result);
          if (result === "sent") sent++;
          else if (result === "retry") retried++;
          else failed++;
        }
      } catch (error) {
        console.error("FCM delivery failed", deliveryId, error instanceof Error ? error.message : "unknown");
        await markResult(admin, deliveryId, "retry");
        retried++;
      }
    }
    return json({ claimed: items.length, sent, retried, failed, removedTokens });
  } catch (error) {
    console.error("FCM dispatch failed", error instanceof Error ? error.message : "unknown");
    return json({ error: "Push dispatch is temporarily unavailable." }, 503);
  }
});
