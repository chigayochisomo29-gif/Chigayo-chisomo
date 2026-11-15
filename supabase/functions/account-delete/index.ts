import { serve } from "https://deno.land/std@0.177.0/http/server.ts";
import {
  corsHeaders,
  getServiceSupabase,
  isVerifiedAdmin,
  jsonResponse,
  MASTER_ADMIN_EMAIL,
  requireAuthenticatedUser,
} from "../_shared/paychangu.ts";

serve(async (req) => {
  if (req.method === "OPTIONS") {
    return new Response("ok", { headers: corsHeaders });
  }

  try {
    const supabase = getServiceSupabase();
    const { user, error: authErr } = await requireAuthenticatedUser(req, supabase);
    if (!user) {
      return jsonResponse({ error: authErr || "Unauthorized" }, 401);
    }

    const body = req.method === "POST" ? await req.json().catch(() => ({})) : {};
    const requestedTargetId = String(body.target_user_id || "").trim();
    const targetUserId = requestedTargetId || user.id;

    if (targetUserId !== user.id) {
      const adminOk = await isVerifiedAdmin(supabase, user.id, user.email);
      if (!adminOk) {
        return jsonResponse({ error: "Forbidden: You can only delete your own account." }, 403);
      }
    }

    // Protect Master Admin account from accidental deletion
    const { data: targetProfile } = await supabase
      .from("profiles")
      .select("email, role")
      .eq("id", targetUserId)
      .maybeSingle();

    if (
      String(targetProfile?.email ?? "").toLowerCase() === MASTER_ADMIN_EMAIL ||
      (targetUserId === user.id && String(user.email ?? "").toLowerCase() === MASTER_ADMIN_EMAIL)
    ) {
      return jsonResponse({ error: "Master Platform Administrator account cannot be deleted." }, 403);
    }

    // Delete dependent records that may reference user_id as TEXT
    await supabase.from("songs").delete().eq("artist_id", targetUserId);
    await supabase.from("artists").delete().or(`id.eq.${targetUserId},profile_id.eq.${targetUserId}`);
    await supabase.from("artist_follows").delete().eq("user_id", targetUserId);
    await supabase.from("verification_requests").delete().eq("user_id", targetUserId);
    await supabase.from("user_notifications").delete().eq("user_id", targetUserId);
    await supabase.from("user_reports").delete().eq("user_id", targetUserId);

    // Delete canonical Supabase Auth user (cascades profiles, account_settings, liked_songs, user_playlists, listening_history)
    const { error: deleteErr } = await supabase.auth.admin.deleteUser(targetUserId);
    if (deleteErr) {
      return jsonResponse({ error: deleteErr.message || "Failed to delete Supabase Auth user." }, 500);
    }

    return jsonResponse({
      success: true,
      deleted_user_id: targetUserId,
      message: "Account permanently deleted from Supabase Auth and database.",
    }, 200);
  } catch (err: any) {
    return jsonResponse({ error: err?.message || "Account deletion failed." }, 500);
  }
});
