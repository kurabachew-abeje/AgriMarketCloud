import { withSupabase } from "npm:@supabase/server@1.9.2";

type JsonRecord = Record<string, unknown>;

class ApiError extends Error {
  constructor(readonly statusCode: number, message: string) {
    super(message);
  }
}

function json(body: unknown, status = 200): Response {
  return Response.json(body, {
    status,
    headers: {
      "Cache-Control": "no-store",
      "Access-Control-Allow-Origin": "*",
      "Access-Control-Allow-Headers": "authorization, apikey, content-type, x-client-info",
      "Access-Control-Allow-Methods": "POST, OPTIONS",
    },
  });
}

function asRecord(value: unknown): JsonRecord {
  return value !== null && typeof value === "object" && !Array.isArray(value)
    ? value as JsonRecord
    : {};
}

function userIdFromContext(ctx: { userClaims?: unknown }): string {
  const id = asRecord(ctx.userClaims).sub;
  if (typeof id !== "string" || !/^[0-9a-f-]{36}$/i.test(id)) {
    throw new ApiError(401, "Sign in to continue.");
  }
  return id;
}

Deno.serve(
  withSupabase({ auth: "user" }, async (request, ctx) => {
    if (request.method === "OPTIONS") return json({ ok: true });
    if (request.method !== "POST") return json({ error: "Method not allowed." }, 405);

    let createdUserId: string | null = null;
    try {
      const callerId = userIdFromContext(ctx);
      const admin = ctx.supabaseAdmin;
      const { data: caller, error: callerError } = await admin
        .from("profiles")
        .select("role,is_active")
        .eq("id", callerId)
        .maybeSingle();
      if (callerError || caller?.role !== "ADMIN" || caller?.is_active !== true) {
        throw new ApiError(403, "Only an active administrator can create accounts.");
      }

      const body = asRecord(await request.json());
      if (body.action !== "create_user") throw new ApiError(400, "Unsupported account action.");
      const email = String(body.email ?? "").trim().toLowerCase();
      const password = String(body.password ?? "");
      const displayName = String(body.displayName ?? "").trim();
      const role = String(body.role ?? "").trim().toUpperCase();
      if (email.length > 254 || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
        throw new ApiError(400, "Enter a valid email address.");
      }
      if (password.length < 8 || new TextEncoder().encode(password).length > 72) {
        throw new ApiError(400, "Password must contain 8 to 72 UTF-8 bytes.");
      }
      if (!displayName || displayName.length > 50) {
        throw new ApiError(400, "Display name must contain 1 to 50 characters.");
      }
      if (!["BUYER", "FARMER", "EXPERT", "ADMIN"].includes(role)) {
        throw new ApiError(400, "Select a valid account role.");
      }
      if (role === "FARMER") {
        throw new ApiError(
          409,
          "Farmer accounts must apply through document verification and receive approval before Farmer access is granted."
        );
      }

      const { data: authResult, error: createError } = await admin.auth.admin.createUser({
        email,
        password,
        email_confirm: true,
        user_metadata: { display_name: displayName },
      });
      if (createError || !authResult.user) {
        const status = createError?.status === 422 ? 409 : 400;
        throw new ApiError(status, "The account could not be created. Check that the email is not already registered.");
      }
      createdUserId = authResult.user.id;

      // The database trigger always creates new profiles as BUYER. Only this
      // authenticated admin operation assigns an elevated role afterwards.
      const { data: profile, error: roleError } = await admin
        .from("profiles")
        .update({ role, display_name: displayName })
        .eq("id", createdUserId)
        .select("id,email,display_name,role,is_active")
        .maybeSingle();
      if (roleError || !profile) {
        await admin.from("profiles").delete().eq("id", createdUserId);
        await admin.auth.admin.deleteUser(createdUserId);
        createdUserId = null;
        throw new ApiError(503, "The account profile could not be completed. Try again or contact support.");
      }

      createdUserId = null;
      return json({
        id: profile.id,
        email: profile.email,
        displayName: profile.display_name,
        role: profile.role,
        isActive: profile.is_active,
      });
    } catch (error) {
      if (error instanceof ApiError) return json({ error: error.message }, error.statusCode);
      if (error instanceof SyntaxError) return json({ error: "Request body must be valid JSON." }, 400);
      if (createdUserId) {
        const admin = ctx.supabaseAdmin;
        try {
          await admin.from("profiles").delete().eq("id", createdUserId);
          await admin.auth.admin.deleteUser(createdUserId);
        } catch {
          console.error("Admin user rollback failed", createdUserId);
        }
      }
      console.error("Admin account action failed", error instanceof Error ? error.message : "unknown");
      return json({ error: "Account service is temporarily unavailable. Try again shortly." }, 503);
    }
  }),
);
