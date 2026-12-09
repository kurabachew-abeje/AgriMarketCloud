import { createClient } from "npm:@supabase/supabase-js@2";

type JsonRecord = Record<string, unknown>;
type EmailJob = {
  outbox_id: string;
  submission_id: string;
  recipient_email: string;
  applicant_name: string;
  decision: "approved" | "rejected" | "document_correction_required";
  review_reason: string | null;
  attempts: number;
  claim_token: string;
};

const RESEND_ENDPOINT = "https://api.resend.com/emails";
// The scheduled pg_net call has a 45-second budget. One bounded job leaves
// time for the provider request and the database completion acknowledgement.
const MAX_BATCH_SIZE = 1;
const PROVIDER_REQUEST_TIMEOUT_MS = 15_000;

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
  if (!left || left.length !== right.length) return false;
  let difference = 0;
  for (let index = 0; index < left.length; index++) {
    difference |= left.charCodeAt(index) ^ right.charCodeAt(index);
  }
  return difference === 0;
}

function serviceClient() {
  const url = Deno.env.get("SUPABASE_URL")?.trim();
  const serviceKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")?.trim();
  if (!url || !serviceKey) throw new Error("Supabase server credentials are unavailable.");
  return createClient(url, serviceKey, {
    auth: { autoRefreshToken: false, persistSession: false },
  });
}

function escapeHtml(value: string): string {
  return value.replace(/[&<>"']/g, (character) => ({
    "&": "&amp;",
    "<": "&lt;",
    ">": "&gt;",
    '"': "&quot;",
    "'": "&#39;",
  })[character] ?? character);
}

function messageFor(job: EmailJob): { subject: string; text: string; html: string } {
  const name = job.applicant_name.trim() || "Farmer applicant";
  const safeName = escapeHtml(name);
  const reason = job.review_reason?.trim() ?? "";
  const safeReason = escapeHtml(reason).replace(/\r?\n/g, "<br>");
  switch (job.decision) {
    case "approved":
      return {
        subject: "Your AgriMarket Farmer application was approved",
        text: `Hello ${name}, your Farmer application and submitted documents passed Admin review. Your account is now eligible for Farmer access. Sign in with your registered account; if it was already signed in, sign out and back in to refresh its access.`,
        html: `<p>Hello ${safeName},</p><p>Your Farmer application was approved. Your submitted documents passed Admin review, and your account is now eligible for Farmer access.</p><p>Sign in with your registered account. If you were already signed in, sign out and back in to refresh your access.</p><p>AgriMarket Support</p>`,
      };
    case "rejected":
      return {
        subject: "Update on your AgriMarket Farmer application",
        text: `Hello ${name}, your Farmer application was rejected. Reason: ${reason}. Farmer marketplace features are not available for this account. Contact AgriMarket support if you need clarification.`,
        html: `<p>Hello ${safeName},</p><p>Your Farmer application was rejected. Farmer marketplace features are not available for this account.</p><p><strong>Reason:</strong><br>${safeReason}</p><p>If you need clarification, contact AgriMarket support.</p><p>AgriMarket Support</p>`,
      };
    case "document_correction_required":
      return {
        subject: "Action required: update your AgriMarket Farmer documents",
        text: `Hello ${name}, your Farmer application needs document corrections before it can be approved. Admin note: ${reason}. Return to the app and update the requested documents using your existing account.`,
        html: `<p>Hello ${safeName},</p><p>Your Farmer application needs document corrections before it can be approved.</p><p><strong>Admin note:</strong><br>${safeReason}</p><p>Return to the app and update the requested documents using your existing account.</p><p>AgriMarket Support</p>`,
      };
  }
}

async function sendEmail(job: EmailJob, apiKey: string, from: string): Promise<{
  success: boolean;
  retryable: boolean;
  ambiguous?: boolean;
  providerMessageId?: string;
}> {
  const message = messageFor(job);
  const response = await fetch(RESEND_ENDPOINT, {
    method: "POST",
    headers: {
      Authorization: `Bearer ${apiKey}`,
      "Content-Type": "application/json",
      // Provider-level idempotency protects retries if the worker loses the
      // response after the provider accepted the same email.
      "Idempotency-Key": `farmer-verification/${job.submission_id}/${job.decision}`,
    },
    body: JSON.stringify({
      from,
      to: [job.recipient_email],
      subject: message.subject,
      text: message.text,
      html: message.html,
    }),
    signal: AbortSignal.timeout(PROVIDER_REQUEST_TIMEOUT_MS),
  });

  const payload = asRecord(await response.json().catch(() => ({})));
  if (response.ok && typeof payload.id === "string" && payload.id) {
    return { success: true, retryable: false, providerMessageId: payload.id };
  }

  if (response.ok) {
    return { success: false, retryable: true, ambiguous: true };
  }

  const errorRecord = asRecord(payload.error);
  const providerCode = String(errorRecord.name ?? errorRecord.code ?? "");
  const retryable = response.status === 408 || response.status === 429 || response.status >= 500 ||
    (response.status === 409 && providerCode === "concurrent_idempotent_requests");
  return { success: false, retryable };
}

Deno.serve(async (request) => {
  if (request.method !== "POST") return json({ error: "Method not allowed." }, 405);

  const expectedSecret = Deno.env.get("FARMER_VERIFICATION_EMAIL_SECRET")?.trim() ?? "";
  const suppliedSecret = request.headers.get("x-dispatch-secret") ?? "";
  if (!constantTimeEqual(expectedSecret, suppliedSecret)) return json({ error: "Unauthorized." }, 401);

  const apiKey = Deno.env.get("RESEND_API_KEY")?.trim() ?? "";
  const from = Deno.env.get("FARMER_VERIFICATION_EMAIL_FROM")?.trim() ?? "";
  if (!apiKey || !from || /[\r\n]/.test(from)) {
    return json({ error: "Transactional email is not configured." }, 503);
  }

  try {
    const admin = serviceClient();
    const { data, error } = await admin.rpc("claim_farmer_verification_email_batch", {
      p_limit: MAX_BATCH_SIZE,
    });
    if (error) throw new Error("Email outbox could not be claimed.");
    if (!Array.isArray(data)) throw new Error("Email outbox returned an invalid claim response.");
    const jobs = data as EmailJob[];
    if (jobs.some((job) => typeof job.claim_token !== "string" || !job.claim_token)) {
      throw new Error("Email outbox returned a job without a claim token.");
    }
    let accepted = 0;
    let retried = 0;
    let failed = 0;

    for (const job of jobs) {
      let result: Awaited<ReturnType<typeof sendEmail>>;
      try {
        result = await sendEmail(job, apiKey, from);
      } catch {
        result = { success: false, retryable: true, ambiguous: true };
      }

      if (result.ambiguous) {
        console.warn("Email provider acceptance could not be confirmed; the outcome is ambiguous.");
      } else if (!result.success && result.retryable) {
        console.warn("Email provider returned a retryable response; awaiting outbox acknowledgement.");
      } else if (!result.success) {
        console.error("Email provider rejected the notification.");
      }

      const { data: finishAcknowledged, error: finishError } = await admin.rpc("finish_farmer_verification_email_delivery", {
        p_outbox_id: job.outbox_id,
        p_claim_token: job.claim_token,
        p_success: result.success,
        p_retryable: result.retryable,
        p_provider_message_id: result.providerMessageId ?? null,
        p_error: result.success ? null : result.ambiguous
          ? "Provider acceptance could not be confirmed; the outcome is ambiguous."
          : result.retryable
          ? "Email provider temporarily unavailable."
          : "Email provider rejected the notification request.",
      });
      if (finishError) throw new Error("Email delivery status could not be saved.");
      if (finishAcknowledged !== true) {
        console.warn("Farmer verification email completion was not recorded because the claim is no longer current.");
        return json({ error: "Email delivery claim is no longer current; completion was not recorded." }, 409);
      }

      if (!result.success && result.retryable && job.attempts < 8) {
        console.warn(result.ambiguous
          ? "Ambiguous provider outcome was recorded for retry with the same idempotency key."
          : "Retryable provider response was recorded for retry.");
      } else if (!result.success && result.retryable) {
        console.error("Email retry limit reached; the notification was marked failed.");
      }

      if (result.success) accepted++;
      else if (result.retryable && job.attempts < 8) retried++;
      else failed++;
    }

    return json({ claimed: jobs.length, accepted, retried, failed });
  } catch (error) {
    console.error("Farmer verification email dispatch failed", error instanceof Error ? error.message : "unknown");
    return json({ error: "Email dispatch is temporarily unavailable." }, 503);
  }
});
