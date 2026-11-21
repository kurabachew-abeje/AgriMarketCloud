import { withSupabase } from "npm:@supabase/server@1.9.2";

type JsonRecord = Record<string, unknown>;
type PaymentRecord = {
  paymentId: string;
  requestId: string;
  status: string;
  amountMinor: number;
  currency: string;
  merchantReference: string;
  providerReference: string | null;
  checkoutUrl: string | null;
  expiresAt: string | null;
  email: string;
  displayName: string;
};
type RefundRecord = {
  orderId: string;
  orderAction: string;
  paymentReference: string;
  refundReference: string;
  providerReference: string | null;
  amountMinor: number;
  status: string;
};
type PublicPayment = Pick<PaymentRecord, "paymentId" | "requestId" | "status" | "amountMinor" | "currency" | "checkoutUrl" | "expiresAt">;
type PublicRefund = Pick<RefundRecord, "orderId" | "orderAction" | "amountMinor" | "status">;

class ApiError extends Error {
  constructor(readonly statusCode: number, message: string) {
    super(message);
  }
}

const CHAPA_API = "https://api.chapa.co/v1";

function json(body: unknown, status = 200): Response {
  return Response.json(body, {
    status,
    headers: { "Cache-Control": "no-store" },
  });
}

function userIdFromContext(ctx: { userClaims?: JsonRecord }): string {
  const id = ctx.userClaims?.sub;
  if (typeof id !== "string" || !/^[0-9a-f-]{36}$/i.test(id)) {
    throw new ApiError(401, "Sign in to continue.");
  }
  return id;
}

function asRecord(value: unknown): JsonRecord {
  return value !== null && typeof value === "object" && !Array.isArray(value)
    ? value as JsonRecord
    : {};
}

function asPayment(value: unknown): PaymentRecord {
  const data = asRecord(value);
  return {
    paymentId: String(data.paymentId ?? ""),
    requestId: String(data.requestId ?? ""),
    status: String(data.status ?? ""),
    amountMinor: Number(data.amountMinor ?? 0),
    currency: String(data.currency ?? "ETB"),
    merchantReference: String(data.merchantReference ?? ""),
    providerReference: typeof data.providerReference === "string" ? data.providerReference : null,
    checkoutUrl: typeof data.checkoutUrl === "string" ? data.checkoutUrl : null,
    expiresAt: typeof data.expiresAt === "string" ? data.expiresAt : null,
    email: String(data.email ?? ""),
    displayName: String(data.displayName ?? ""),
  };
}

function asRefund(value: unknown): RefundRecord {
  const data = asRecord(value);
  return {
    orderId: String(data.orderId ?? ""),
    orderAction: String(data.orderAction ?? ""),
    paymentReference: String(data.paymentReference ?? ""),
    refundReference: String(data.refundReference ?? ""),
    providerReference: typeof data.providerReference === "string" ? data.providerReference : null,
    amountMinor: Number(data.amountMinor ?? 0),
    status: String(data.status ?? ""),
  };
}

function publicPayment(payment: PaymentRecord): PublicPayment {
  return {
    paymentId: payment.paymentId,
    requestId: payment.requestId,
    status: payment.status,
    amountMinor: payment.amountMinor,
    currency: payment.currency,
    checkoutUrl: payment.checkoutUrl,
    expiresAt: payment.expiresAt,
  };
}

function publicRefund(refund: RefundRecord): PublicRefund {
  return {
    orderId: refund.orderId,
    orderAction: refund.orderAction,
    amountMinor: refund.amountMinor,
    status: refund.status,
  };
}

async function rpc<T>(admin: any, name: string, args: JsonRecord): Promise<T> {
  const { data, error } = await admin.rpc(name, args);
  if (error) {
    console.error("Payment database operation failed", name, error.code ?? "");
    if (error.code === "P0001" || error.code === "23514" || error.code === "23505") {
      throw new ApiError(409, String(error.message ?? "The request could not be completed."));
    }
    throw new ApiError(503, "Payment service is temporarily unavailable. Try again shortly.");
  }
  return data as T;
}

function chapaSecret(): string {
  const key = Deno.env.get("CHAPA_SECRET_KEY")?.trim();
  if (!key) throw new ApiError(503, "Online payments are not configured yet.");
  return key;
}

function moneyFromMinor(amountMinor: number): string {
  if (!Number.isSafeInteger(amountMinor) || amountMinor < 100) {
    throw new ApiError(409, "The checkout amount is invalid.");
  }
  return (amountMinor / 100).toFixed(2);
}

function minorFromProviderAmount(value: unknown): number | null {
  const raw = String(value ?? "").trim();
  if (!/^\d+(?:\.\d{1,2})?$/.test(raw)) return null;
  const [whole, fraction = ""] = raw.split(".");
  const cents = Number(`${whole}${fraction.padEnd(2, "0")}`);
  return Number.isSafeInteger(cents) ? cents : null;
}

async function chapaRequest(
  method: string,
  path: string,
  body?: unknown,
  formBody = false,
): Promise<{ response: Response; payload: JsonRecord }> {
  const headers: Record<string, string> = {
    Authorization: `Bearer ${chapaSecret()}`,
    Accept: "application/json",
  };
  let requestBody: string | undefined;
  if (body !== undefined) {
    if (formBody && body instanceof URLSearchParams) {
      headers["Content-Type"] = "application/x-www-form-urlencoded";
      requestBody = body.toString();
    } else {
      headers["Content-Type"] = "application/json";
      requestBody = JSON.stringify(body);
    }
  }

  let response: Response;
  try {
    response = await fetch(`${CHAPA_API}${path}`, {
      method,
      headers,
      body: requestBody,
      signal: AbortSignal.timeout(20_000),
    });
  } catch (error) {
    console.error("Chapa network request failed", error instanceof Error ? error.name : "unknown");
    throw new ApiError(503, "Chapa could not be reached. Your checkout is saved; try again shortly.");
  }

  let payload: JsonRecord = {};
  try {
    payload = asRecord(await response.json());
  } catch {
    // Non-JSON provider responses are treated as provider failures below.
  }
  return { response, payload };
}

async function requireActiveProfile(admin: any, userId: string): Promise<{ role: string; email: string; displayName: string }> {
  const { data, error } = await admin
    .from("profiles")
    .select("role,is_active,email,display_name")
    .eq("id", userId)
    .maybeSingle();
  if (error || !data || data.is_active !== true) {
    throw new ApiError(403, "Your account is not active.");
  }
  return {
    role: String(data.role ?? "").toUpperCase(),
    email: String(data.email ?? ""),
    displayName: String(data.display_name ?? ""),
  };
}

async function getPayment(admin: any, buyerId: string, paymentId: string): Promise<PaymentRecord> {
  const value = await rpc<unknown>(admin, "get_checkout_payment", {
    p_buyer_id: buyerId,
    p_payment_id: paymentId,
  });
  const payment = asPayment(value);
  if (!payment.paymentId) throw new ApiError(404, "Checkout was not found.");
  return payment;
}

async function initializePayment(admin: any, buyerId: string, payment: PaymentRecord): Promise<PaymentRecord> {
  if (payment.status === "success" || payment.checkoutUrl) return payment;
  if (payment.status !== "initializing") {
    throw new ApiError(409, "This checkout is no longer active.");
  }

  const nameParts = payment.displayName.trim().split(/\s+/).filter(Boolean);
  const returnUrl = Deno.env.get("CHAPA_RETURN_URL")?.trim();
  const payload: JsonRecord = {
    amount: moneyFromMinor(payment.amountMinor),
    currency: payment.currency,
    email: payment.email,
    first_name: nameParts[0] ?? "AgriMarket",
    last_name: nameParts.slice(1).join(" ") || "Buyer",
    tx_ref: payment.merchantReference,
    customization: {
      title: "AgriMarket order",
      description: "Agricultural marketplace checkout",
    },
  };
  if (returnUrl) {
    let parsed: URL;
    try {
      parsed = new URL(returnUrl);
    } catch {
      throw new ApiError(503, "The payment return URL is not configured correctly.");
    }
    if (parsed.protocol !== "https:") {
      throw new ApiError(503, "The payment return URL must use HTTPS.");
    }
    payload.return_url = parsed.toString();
  }

  const { response, payload: provider } = await chapaRequest(
    "POST",
    "/transaction/initialize",
    payload,
  );
  const providerData = asRecord(provider.data);
  const checkoutUrl = typeof providerData.checkout_url === "string"
    ? providerData.checkout_url.trim()
    : "";
  if (!response.ok || String(provider.status ?? "").toLowerCase() !== "success" || !checkoutUrl) {
    console.error("Chapa checkout initialization failed", response.status);
    throw new ApiError(502, "Chapa could not start checkout. Try again or contact support.");
  }

  let parsedCheckoutUrl: URL;
  try {
    parsedCheckoutUrl = new URL(checkoutUrl);
  } catch {
    throw new ApiError(502, "Chapa returned an invalid checkout link.");
  }
  if (
    parsedCheckoutUrl.protocol !== "https:" ||
    parsedCheckoutUrl.hostname !== "checkout.chapa.co" ||
    parsedCheckoutUrl.username ||
    parsedCheckoutUrl.password
  ) {
    throw new ApiError(502, "Chapa returned an invalid checkout link.");
  }

  return await rpc<PaymentRecord>(admin, "save_checkout_url", {
    p_buyer_id: buyerId,
    p_payment_id: payment.paymentId,
    p_checkout_url: parsedCheckoutUrl.toString(),
    p_provider_reference: String(providerData.ref_id ?? ""),
  });
}

async function startCheckout(admin: any, buyerId: string, body: JsonRecord): Promise<PaymentRecord> {
  const requestId = String(body.requestId ?? "");
  if (!/^[0-9a-f-]{36}$/i.test(requestId)) {
    throw new ApiError(400, "The checkout request is invalid. Please retry.");
  }
  if (!Array.isArray(body.items) || body.items.length < 1 || body.items.length > 50) {
    throw new ApiError(400, "Your cart must contain between 1 and 50 products.");
  }
  const items = body.items.map((entry) => {
    const item = asRecord(entry);
    const productId = String(item.product_id ?? item.productId ?? "");
    const quantity = Number(item.quantity);
    if (!/^[0-9a-f-]{36}$/i.test(productId) || !Number.isFinite(quantity) || quantity <= 0) {
      throw new ApiError(400, "Your cart contains an invalid item.");
    }
    return { product_id: productId, quantity };
  });

  const value = await rpc<unknown>(admin, "prepare_checkout_payment", {
    p_buyer_id: buyerId,
    p_request_id: requestId,
    p_items: items,
  });
  return initializePayment(admin, buyerId, asPayment(value));
}

async function verifyPayment(admin: any, buyerId: string, paymentId: string): Promise<PaymentRecord> {
  let payment = await getPayment(admin, buyerId, paymentId);
  if (!['initializing', 'pending'].includes(payment.status)) return payment;
  if (payment.expiresAt && Date.parse(String(payment.expiresAt)) <= Date.now()) {
    return cancelPayment(admin, buyerId, paymentId);
  }
  if (payment.status === "initializing" && !payment.checkoutUrl) {
    return initializePayment(admin, buyerId, payment);
  }

  const { response, payload } = await chapaRequest(
    "GET",
    `/transaction/verify/${encodeURIComponent(payment.merchantReference)}`,
  );
  if (!response.ok || String(payload.status ?? "").toLowerCase() !== "success") {
    throw new ApiError(502, "Chapa could not verify this payment yet. Please try again.");
  }
  const data = asRecord(payload.data);
  const providerStatus = String(data.status ?? payload.status ?? "").toLowerCase();
  if (providerStatus === "success") {
    const paidMinor = minorFromProviderAmount(data.amount);
    const paidCurrency = String(data.currency ?? "").toUpperCase();
    const paidReference = String(data.tx_ref ?? data.trx_ref ?? data.merchant_reference ?? "");
    if (
      paidMinor !== payment.amountMinor ||
      paidCurrency !== payment.currency ||
      paidReference !== payment.merchantReference
    ) {
      console.error("Chapa verification details did not match checkout", payment.paymentId);
      throw new ApiError(409, "The provider details do not match this checkout. The order remains held for support review.");
    }
    payment = await rpc<PaymentRecord>(admin, "finalize_checkout_payment", {
      p_buyer_id: buyerId,
      p_payment_id: payment.paymentId,
      p_status: "success",
      p_provider_reference: String(data.ref_id ?? ""),
    });
    return payment;
  }

  const providerReference = String(data.tx_ref ?? data.trx_ref ?? data.merchant_reference ?? "");
  if (providerReference && providerReference !== payment.merchantReference) {
    throw new ApiError(409, "The provider reference does not match this checkout. The order remains held for support review.");
  }
  const terminalStatus = new Map<string, string>([
    ["cancelled", "cancelled"],
    ["canceled", "cancelled"],
    ["incomplete", "incomplete"],
  ]).get(providerStatus);
  if (terminalStatus) {
    payment = await rpc<PaymentRecord>(admin, "finalize_checkout_payment", {
      p_buyer_id: buyerId,
      p_payment_id: payment.paymentId,
      p_status: terminalStatus,
      p_provider_reference: String(data.ref_id ?? ""),
    });
    return payment;
  }
  return payment;
}

async function cancelPayment(admin: any, buyerId: string, paymentId: string): Promise<PaymentRecord> {
  let payment = await getPayment(admin, buyerId, paymentId);
  if (payment.status === "initializing") {
    try {
      payment = await initializePayment(admin, buyerId, payment);
    } catch {
      // Continue by cancelling the provider reference directly. Initialization
      // may have succeeded even when its response was lost.
      payment = await getPayment(admin, buyerId, paymentId);
    }
  }
  if (!['initializing', 'pending'].includes(payment.status)) {
    throw new ApiError(409, "This checkout is no longer active.");
  }
  if (payment.status === "pending" && !payment.checkoutUrl) {
    throw new ApiError(409, "Wait for secure checkout to finish preparing before cancelling it.");
  }
  const { response: cancelResponse } = await chapaRequest(
    "PUT",
    `/transaction/cancel/${encodeURIComponent(payment.merchantReference)}`,
  );
  const { response: verifyResponse, payload } = await chapaRequest(
    "GET",
    `/transaction/verify/${encodeURIComponent(payment.merchantReference)}`,
  );
  if (!verifyResponse.ok || String(payload.status ?? "").toLowerCase() !== "success") {
    throw new ApiError(502, "Chapa could not verify the checkout after cancellation. The order remains held; try again shortly.");
  }
  const data = asRecord(payload.data);
  const providerStatus = String(data.status ?? payload.status ?? "").toLowerCase();
  const paidReference = String(data.tx_ref ?? data.trx_ref ?? data.merchant_reference ?? "");
  if (paidReference && paidReference !== payment.merchantReference) {
    throw new ApiError(409, "The provider reference does not match this checkout. The order remains held for support review.");
  }
  if (providerStatus === "success") {
    const paidMinor = minorFromProviderAmount(data.amount);
    const paidCurrency = String(data.currency ?? "").toUpperCase();
    if (
      paidMinor !== payment.amountMinor ||
      paidCurrency !== payment.currency ||
      paidReference !== payment.merchantReference
    ) {
      throw new ApiError(409, "The provider details do not match this checkout. The order remains held for support review.");
    }
    return await rpc<PaymentRecord>(admin, "finalize_checkout_payment", {
      p_buyer_id: buyerId,
      p_payment_id: payment.paymentId,
      p_status: "success",
      p_provider_reference: String(data.ref_id ?? ""),
    });
  }

  const terminalStatus = providerStatus === "cancelled" || providerStatus === "canceled"
    ? "cancelled"
    : providerStatus === "incomplete"
    ? "incomplete"
    : cancelResponse.ok && providerStatus === "failed"
    ? "failed"
    : null;
  if (terminalStatus) {
    return await rpc<PaymentRecord>(admin, "finalize_checkout_payment", {
      p_buyer_id: buyerId,
      p_payment_id: payment.paymentId,
      p_status: terminalStatus,
      p_provider_reference: String(data.ref_id ?? "") || payment.providerReference,
    });
  }
  if (!cancelResponse.ok) {
    throw new ApiError(409, "Chapa could not cancel this checkout. Verify its status before retrying.");
  }
  throw new ApiError(409, "Chapa has not confirmed that this checkout ended. The order remains held; check again shortly.");
}

async function requestOrderRefund(
  admin: any,
  userId: string,
  orderId: string,
  orderAction: "rejected" | "cancelled",
): Promise<RefundRecord> {
  const value = await rpc<unknown>(admin, "prepare_order_refund", {
    p_user_id: userId,
    p_order_id: orderId,
    p_order_action: orderAction,
  });
  const refund = asRefund(value);
  if (refund.status !== "initializing") return refund;

  const form = new URLSearchParams({
    reason: orderAction === "rejected"
      ? `Farmer rejected order ${orderId}`
      : `Buyer cancelled order ${orderId}`,
    amount: moneyFromMinor(refund.amountMinor),
    reference: refund.refundReference,
  });
  const { response, payload } = await chapaRequest(
    "POST",
    `/refund/${encodeURIComponent(refund.paymentReference)}`,
    form,
    true,
  );
  const data = asRecord(payload.data);
  const providerReference = String(data.ref_id ?? "");
  if (!response.ok || String(payload.status ?? "").toLowerCase() !== "success" || !providerReference) {
    if (response.status >= 400 && response.status < 500) {
      await rpc(admin, "finalize_order_refund", {
        p_user_id: userId,
        p_order_id: orderId,
        p_status: "failed",
      });
    }
    console.error("Chapa refund initialization failed", response.status);
    throw new ApiError(502, "Chapa could not start the refund. The order was left unchanged.");
  }
  return await rpc<RefundRecord>(admin, "save_order_refund", {
    p_user_id: userId,
    p_order_id: orderId,
    p_provider_reference: providerReference,
  });
}

async function verifyOrderRefund(admin: any, userId: string, orderId: string): Promise<RefundRecord> {
  let refund = asRefund(await rpc<unknown>(admin, "get_order_refund", {
    p_user_id: userId,
    p_order_id: orderId,
  }));
  if (!refund.orderId) throw new ApiError(404, "Refund was not found for this order.");
  if (refund.status !== "pending" || !refund.providerReference) return refund;

  const { response, payload } = await chapaRequest(
    "GET",
    `/refund/${encodeURIComponent(refund.providerReference)}/verify`,
  );
  if (!response.ok) {
    throw new ApiError(502, "Chapa could not verify this refund yet. Please try again.");
  }
  const verified = asRecord(payload.data);
  const providerStatus = String(verified.status ?? "").toLowerCase();
  if (String(payload.status ?? "").toLowerCase() !== "success") {
    throw new ApiError(502, "Chapa could not verify this refund yet. Please try again.");
  }
  if (providerStatus === "refunded") {
    const refundAmount = minorFromProviderAmount(verified.amount);
    const refundCurrency = String(verified.currency ?? "").toUpperCase();
    const paymentReference = String(verified.payment_reference ?? "");
    if (
      refundAmount !== refund.amountMinor ||
      refundCurrency !== "ETB" ||
      paymentReference !== refund.paymentReference ||
      String(verified.ref_id ?? "") !== refund.providerReference
    ) {
      throw new ApiError(409, "The provider refund details do not match this order. The order remains pending for support review.");
    }
  }
  const resultStatus = providerStatus === "refunded"
    ? "success"
    : providerStatus === "reversed" || providerStatus === "failed"
    ? "failed"
    : "pending";
  refund = asRefund(await rpc<unknown>(admin, "finalize_order_refund", {
    p_user_id: userId,
    p_order_id: orderId,
    p_status: resultStatus,
  }));
  return refund;
}

Deno.serve(
  withSupabase({ auth: "user" }, async (request, ctx) => {
    if (request.method !== "POST") return json({ error: "Method not allowed." }, 405);

    try {
      const userId = userIdFromContext(ctx);
      const admin = ctx.supabaseAdmin;
      const profile = await requireActiveProfile(admin, userId);
      const body = asRecord(await request.json());
      const action = String(body.action ?? "");

      if (["start_checkout", "resume_checkout", "verify_payment", "cancel_payment"].includes(action)) {
        if (profile.role !== "BUYER") throw new ApiError(403, "An active buyer account is required.");
      }

      if (action === "start_checkout") {
        const payment = await startCheckout(admin, userId, body);
        return json(publicPayment(payment));
      }
      if (action === "resume_checkout") {
        const payment = await getPayment(admin, userId, String(body.paymentId ?? ""));
        if (payment.expiresAt && Date.parse(payment.expiresAt) <= Date.now()) {
          return json(publicPayment(await cancelPayment(admin, userId, payment.paymentId)));
        }
        if (payment.status === "initializing") {
          return json(publicPayment(await initializePayment(admin, userId, payment)));
        }
        return json(publicPayment(payment));
      }
      if (action === "verify_payment") {
        return json(publicPayment(await verifyPayment(admin, userId, String(body.paymentId ?? ""))));
      }
      if (action === "cancel_payment") {
        return json(publicPayment(await cancelPayment(admin, userId, String(body.paymentId ?? ""))));
      }
      if (action === "reject_order") {
        if (profile.role !== "FARMER") {
          throw new ApiError(403, "An active farmer account is required.");
        }
        return json(publicRefund(await requestOrderRefund(admin, userId, String(body.orderId ?? ""), "rejected")));
      }
      if (action === "cancel_order") {
        if (profile.role !== "BUYER") {
          throw new ApiError(403, "An active buyer account is required.");
        }
        return json(publicRefund(await requestOrderRefund(admin, userId, String(body.orderId ?? ""), "cancelled")));
      }
      if (action === "verify_refund") {
        if (profile.role !== "BUYER" && profile.role !== "FARMER" && profile.role !== "ADMIN") {
          throw new ApiError(403, "This account cannot access the refund.");
        }
        return json(publicRefund(await verifyOrderRefund(admin, userId, String(body.orderId ?? ""))));
      }
      throw new ApiError(400, "Unsupported payment action.");
    } catch (error) {
      if (error instanceof ApiError) return json({ error: error.message }, error.statusCode);
      if (error instanceof SyntaxError) return json({ error: "Request body must be valid JSON." }, 400);
      console.error("Chapa payment action failed", error instanceof Error ? error.message : "unknown");
      return json({ error: "Payment service is temporarily unavailable. Try again shortly." }, 503);
    }
  }),
);
