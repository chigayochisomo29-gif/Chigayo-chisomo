-- ==============================================================================
-- ZEST MEDIA MALAWI — COMPLETE BACKEND REPAIR, PERSISTENCE & ZERO-TRUST RLS
-- Target Project: https://wzqunphckmivzqucgbvh.supabase.co
-- Master Admin: chigayochisomo29@gmail.com
-- Safe & Idempotent: Preserves all existing users, artists, songs, and records.
-- ==============================================================================

CREATE EXTENSION IF NOT EXISTS "uuid-ossp";

-- ------------------------------------------------------------------------------
-- 1. SAFE MASTER ADMIN CHECK (NEVER TRUSTS CLIENT-EDITABLE user_metadata)
-- ------------------------------------------------------------------------------
CREATE OR REPLACE FUNCTION public.is_master_admin()
RETURNS BOOLEAN
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
BEGIN
    IF auth.role() = 'service_role' THEN
        RETURN TRUE;
    END IF;

    IF LOWER(COALESCE(auth.jwt() ->> 'email', '')) = 'chigayochisomo29@gmail.com' THEN
        RETURN TRUE;
    END IF;

    IF auth.uid() IS NULL THEN
        RETURN FALSE;
    END IF;

    RETURN EXISTS (
        SELECT 1
        FROM public.profiles p
        WHERE p.id = auth.uid()
          AND p.role = 'admin'::public.app_role
    );
END;
$$;

-- ------------------------------------------------------------------------------
-- 2. EXTEND EXISTING TABLES ADDITIVELY (PRESERVING EXISTING DATA)
-- ------------------------------------------------------------------------------
ALTER TABLE public.profiles
    ADD COLUMN IF NOT EXISTS username TEXT;

ALTER TABLE public.account_settings
    ADD COLUMN IF NOT EXISTS app_language TEXT NOT NULL DEFAULT 'English',
    ADD COLUMN IF NOT EXISTS data_saver_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS is_dark_theme BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN IF NOT EXISTS share_listening_activity BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN IF NOT EXISTS airtel_money_phone TEXT,
    ADD COLUMN IF NOT EXISTS tnm_mpamba_phone TEXT;

ALTER TABLE public.songs
    ADD COLUMN IF NOT EXISTS rejection_reason TEXT,
    ADD COLUMN IF NOT EXISTS reviewed_by UUID,
    ADD COLUMN IF NOT EXISTS reviewed_at TIMESTAMPTZ;

-- ------------------------------------------------------------------------------
-- 3. PLATFORM SETTINGS & PAYCHANGU GATEWAY INTEGRATION STATUS
-- ------------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.platform_settings (
    id TEXT PRIMARY KEY DEFAULT 'default',
    is_ads_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    admob_app_id TEXT NOT NULL DEFAULT 'ca-app-pub-1000215601760664~6465692106',
    admob_banner_unit_id TEXT NOT NULL DEFAULT 'ca-app-pub-1000215601760664/6465692106',
    admob_interstitial_unit_id TEXT NOT NULL DEFAULT 'ca-app-pub-1000215601760664/6465692106',
    royalty_rate_per_stream NUMERIC(8, 2) NOT NULL DEFAULT 3.50,
    min_withdrawal_mwk NUMERIC(12, 2) NOT NULL DEFAULT 2000.00,
    gateway_mode TEXT NOT NULL DEFAULT 'SANDBOX' CHECK (gateway_mode IN ('SANDBOX', 'PRODUCTION')),
    airtel_disbursements_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    tnm_mpamba_disbursements_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    vip_price_mwk INT NOT NULL DEFAULT 2500,
    verification_fee_mwk INT NOT NULL DEFAULT 3000,
    updated_by UUID,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

INSERT INTO public.platform_settings (id) VALUES ('default')
ON CONFLICT (id) DO NOTHING;

ALTER TABLE public.platform_settings ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "Public read safe platform settings" ON public.platform_settings;
CREATE POLICY "Public read safe platform settings"
ON public.platform_settings FOR SELECT
USING (true);

DROP POLICY IF EXISTS "Admin update platform settings" ON public.platform_settings;
CREATE POLICY "Admin update platform settings"
ON public.platform_settings FOR ALL
USING (public.is_master_admin())
WITH CHECK (public.is_master_admin());

-- Non-secret PayChangu gateway status table (secret keys ONLY live in Edge Function Secrets)
CREATE TABLE IF NOT EXISTS public.paychangu_integration_status (
    id TEXT PRIMARY KEY DEFAULT 'default',
    is_configured BOOLEAN NOT NULL DEFAULT FALSE,
    mode TEXT NOT NULL DEFAULT 'test' CHECK (mode IN ('test', 'live')),
    public_key_configured BOOLEAN NOT NULL DEFAULT FALSE,
    secret_key_configured BOOLEAN NOT NULL DEFAULT FALSE,
    webhook_secret_configured BOOLEAN NOT NULL DEFAULT FALSE,
    active_operators JSONB NOT NULL DEFAULT '[]'::jsonb,
    last_checked_at TIMESTAMPTZ,
    last_error TEXT,
    updated_by UUID,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

INSERT INTO public.paychangu_integration_status (id) VALUES ('default')
ON CONFLICT (id) DO NOTHING;

ALTER TABLE public.paychangu_integration_status ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "Admin view and update paychangu status" ON public.paychangu_integration_status;
CREATE POLICY "Admin view and update paychangu status"
ON public.paychangu_integration_status FOR ALL
USING (public.is_master_admin())
WITH CHECK (public.is_master_admin());

-- ------------------------------------------------------------------------------
-- 4. PAYCHANGU TRANSACTIONS LEDGER (SERVER-VERIFIED ENTITLEMENTS)
-- ------------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.paychangu_transactions (
    id TEXT PRIMARY KEY,
    tx_ref TEXT UNIQUE,
    charge_id TEXT UNIQUE,
    user_id UUID REFERENCES auth.users(id) ON DELETE SET NULL,
    purpose TEXT NOT NULL CHECK (purpose IN ('VERIFICATION_BADGE', 'VIP_PASS', 'ARTIST_PAYOUT', 'PLATFORM_PAYOUT')),
    provider TEXT,
    phone_number TEXT,
    amount_mwk NUMERIC(12, 2) NOT NULL CHECK (amount_mwk >= 0),
    currency VARCHAR(6) NOT NULL DEFAULT 'MWK',
    mode VARCHAR(12) NOT NULL DEFAULT 'test' CHECK (mode IN ('test', 'live')),
    status VARCHAR(24) NOT NULL DEFAULT 'pending' CHECK (status IN ('pending', 'successful', 'failed', 'cancelled')),
    checkout_url TEXT,
    verified_by_gateway BOOLEAN NOT NULL DEFAULT FALSE,
    verified_at TIMESTAMPTZ,
    gateway_payload JSONB,
    entitlement_granted BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_paychangu_tx_user ON public.paychangu_transactions(user_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_paychangu_tx_ref ON public.paychangu_transactions(tx_ref);
CREATE INDEX IF NOT EXISTS idx_paychangu_charge_id ON public.paychangu_transactions(charge_id);

ALTER TABLE public.paychangu_transactions ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "Users read own paychangu transactions" ON public.paychangu_transactions;
CREATE POLICY "Users read own paychangu transactions"
ON public.paychangu_transactions FOR SELECT
USING (auth.uid() = user_id OR public.is_master_admin());

DROP POLICY IF EXISTS "Admin and service role manage paychangu transactions" ON public.paychangu_transactions;
CREATE POLICY "Admin and service role manage paychangu transactions"
ON public.paychangu_transactions FOR ALL
USING (public.is_master_admin())
WITH CHECK (public.is_master_admin());

-- ------------------------------------------------------------------------------
-- 5. VERIFICATION REQUESTS, ADMIN APPROVAL LOGS & USER NOTIFICATIONS
-- ------------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.verification_requests (
    id TEXT PRIMARY KEY,
    user_id TEXT NOT NULL,
    artist_name TEXT NOT NULL,
    email TEXT NOT NULL,
    payment_method TEXT NOT NULL,
    sender_phone TEXT NOT NULL DEFAULT '',
    sender_name TEXT NOT NULL DEFAULT '',
    transaction_ref TEXT NOT NULL,
    paychangu_tx_ref TEXT,
    amount_mwk INT NOT NULL DEFAULT 3000,
    proof_note TEXT NOT NULL DEFAULT '',
    status TEXT NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED')),
    decision TEXT,
    reviewed_by_admin_id UUID,
    reviewed_at TIMESTAMPTZ,
    rejection_reason TEXT,
    submitted_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_verif_req_user ON public.verification_requests(user_id, status);

ALTER TABLE public.verification_requests ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "Users view own verification requests" ON public.verification_requests;
CREATE POLICY "Users view own verification requests"
ON public.verification_requests FOR SELECT
USING (auth.uid()::text = user_id OR public.is_master_admin());

DROP POLICY IF EXISTS "Users submit own verification requests" ON public.verification_requests;
CREATE POLICY "Users submit own verification requests"
ON public.verification_requests FOR INSERT
WITH CHECK (
    auth.uid()::text = user_id
    AND status = 'PENDING'
    AND reviewed_by_admin_id IS NULL
);

DROP POLICY IF EXISTS "Admin manages all verification requests" ON public.verification_requests;
CREATE POLICY "Admin manages all verification requests"
ON public.verification_requests FOR ALL
USING (public.is_master_admin())
WITH CHECK (public.is_master_admin());

CREATE TABLE IF NOT EXISTS public.admin_approval_logs (
    id TEXT PRIMARY KEY,
    request_id TEXT NOT NULL,
    request_type TEXT NOT NULL,
    target_user_id TEXT NOT NULL,
    decision TEXT NOT NULL,
    administrator_id UUID,
    administrator_email TEXT NOT NULL,
    rejection_reason TEXT,
    metadata JSONB NOT NULL DEFAULT '{}'::jsonb,
    reviewed_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_admin_logs_target ON public.admin_approval_logs(target_user_id, reviewed_at DESC);

ALTER TABLE public.admin_approval_logs ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "Admin full access to approval logs" ON public.admin_approval_logs;
CREATE POLICY "Admin full access to approval logs"
ON public.admin_approval_logs FOR ALL
USING (public.is_master_admin())
WITH CHECK (public.is_master_admin());

DROP POLICY IF EXISTS "Users view own approval logs" ON public.admin_approval_logs;
CREATE POLICY "Users view own approval logs"
ON public.admin_approval_logs FOR SELECT
USING (auth.uid()::text = target_user_id);

CREATE TABLE IF NOT EXISTS public.user_notifications (
    id TEXT PRIMARY KEY,
    user_id TEXT NOT NULL,
    title TEXT NOT NULL,
    message TEXT NOT NULL,
    notification_type TEXT NOT NULL DEFAULT 'SYSTEM',
    related_request_id TEXT,
    is_read BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_user_notifications_uid ON public.user_notifications(user_id, created_at DESC);

ALTER TABLE public.user_notifications ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "Users read own notifications" ON public.user_notifications;
CREATE POLICY "Users read own notifications"
ON public.user_notifications FOR SELECT
USING (auth.uid()::text = user_id OR public.is_master_admin());

DROP POLICY IF EXISTS "Users mark own notifications read" ON public.user_notifications;
CREATE POLICY "Users mark own notifications read"
ON public.user_notifications FOR UPDATE
USING (auth.uid()::text = user_id)
WITH CHECK (auth.uid()::text = user_id);

DROP POLICY IF EXISTS "Admin manages all notifications" ON public.user_notifications;
CREATE POLICY "Admin manages all notifications"
ON public.user_notifications FOR ALL
USING (public.is_master_admin())
WITH CHECK (public.is_master_admin());

-- ------------------------------------------------------------------------------
-- 6. PLAYLIST SONGS, LISTENING HISTORY, COMMENTS, REPORTS, NEWS, SPONSORSHIPS
-- ------------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.playlist_songs (
    playlist_id TEXT NOT NULL REFERENCES public.user_playlists(id) ON DELETE CASCADE,
    song_id TEXT NOT NULL,
    added_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    PRIMARY KEY (playlist_id, song_id)
);

ALTER TABLE public.playlist_songs ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "Users manage songs in own playlists" ON public.playlist_songs;
CREATE POLICY "Users manage songs in own playlists"
ON public.playlist_songs FOR ALL
USING (
    public.is_master_admin()
    OR EXISTS (
        SELECT 1 FROM public.user_playlists p
        WHERE p.id = playlist_songs.playlist_id AND p.user_id = auth.uid()
    )
)
WITH CHECK (
    public.is_master_admin()
    OR EXISTS (
        SELECT 1 FROM public.user_playlists p
        WHERE p.id = playlist_songs.playlist_id AND p.user_id = auth.uid()
    )
);

CREATE TABLE IF NOT EXISTS public.user_listening_history (
    id TEXT PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    song_id TEXT NOT NULL,
    played_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_listening_history_user ON public.user_listening_history(user_id, played_at DESC);

ALTER TABLE public.user_listening_history ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "Users manage own listening history" ON public.user_listening_history;
CREATE POLICY "Users manage own listening history"
ON public.user_listening_history FOR ALL
USING (auth.uid() = user_id OR public.is_master_admin())
WITH CHECK (auth.uid() = user_id OR public.is_master_admin());

CREATE TABLE IF NOT EXISTS public.song_comments (
    id TEXT PRIMARY KEY,
    song_id TEXT NOT NULL,
    user_id TEXT NOT NULL,
    user_name TEXT NOT NULL,
    text TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_song_comments_song ON public.song_comments(song_id, created_at DESC);

ALTER TABLE public.song_comments ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "Public read song comments" ON public.song_comments;
CREATE POLICY "Public read song comments"
ON public.song_comments FOR SELECT
USING (true);

DROP POLICY IF EXISTS "Authenticated users insert own comments" ON public.song_comments;
CREATE POLICY "Authenticated users insert own comments"
ON public.song_comments FOR INSERT
WITH CHECK (auth.uid() IS NOT NULL AND auth.uid()::text = user_id);

DROP POLICY IF EXISTS "Users delete own comments or admin deletes" ON public.song_comments;
CREATE POLICY "Users delete own comments or admin deletes"
ON public.song_comments FOR DELETE
USING (auth.uid()::text = user_id OR public.is_master_admin());

CREATE TABLE IF NOT EXISTS public.user_reports (
    id TEXT PRIMARY KEY,
    user_id TEXT NOT NULL,
    reporter_email TEXT NOT NULL DEFAULT '',
    reporter_name TEXT NOT NULL DEFAULT 'User',
    report_type TEXT NOT NULL DEFAULT 'General Support',
    track_id TEXT NOT NULL DEFAULT '',
    track_title TEXT NOT NULL DEFAULT '',
    artist_name TEXT NOT NULL DEFAULT '',
    reason TEXT NOT NULL,
    details TEXT NOT NULL DEFAULT '',
    is_resolved BOOLEAN NOT NULL DEFAULT FALSE,
    resolved_by UUID,
    resolved_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

ALTER TABLE public.user_reports ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "Users submit and read own reports" ON public.user_reports;
CREATE POLICY "Users submit and read own reports"
ON public.user_reports FOR SELECT
USING (auth.uid()::text = user_id OR public.is_master_admin());

DROP POLICY IF EXISTS "Users insert own reports" ON public.user_reports;
CREATE POLICY "Users insert own reports"
ON public.user_reports FOR INSERT
WITH CHECK (auth.uid() IS NOT NULL AND auth.uid()::text = user_id AND is_resolved = FALSE);

DROP POLICY IF EXISTS "Admin manages all reports" ON public.user_reports;
CREATE POLICY "Admin manages all reports"
ON public.user_reports FOR ALL
USING (public.is_master_admin())
WITH CHECK (public.is_master_admin());

CREATE TABLE IF NOT EXISTS public.news_articles (
    id TEXT PRIMARY KEY,
    title TEXT NOT NULL,
    summary TEXT NOT NULL DEFAULT '',
    content TEXT NOT NULL DEFAULT '',
    category TEXT NOT NULL DEFAULT 'Malawi Music',
    author TEXT NOT NULL DEFAULT 'Zest Editorial',
    image_url TEXT,
    is_live_news BOOLEAN NOT NULL DEFAULT FALSE,
    is_sponsored BOOLEAN NOT NULL DEFAULT FALSE,
    sponsor_name TEXT,
    sponsor_action_url TEXT,
    sponsor_action_label TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

ALTER TABLE public.news_articles ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "Public view news articles" ON public.news_articles;
CREATE POLICY "Public view news articles"
ON public.news_articles FOR SELECT
USING (true);

DROP POLICY IF EXISTS "Admin manage news articles" ON public.news_articles;
CREATE POLICY "Admin manage news articles"
ON public.news_articles FOR ALL
USING (public.is_master_admin())
WITH CHECK (public.is_master_admin());

CREATE TABLE IF NOT EXISTS public.brand_sponsorships (
    id TEXT PRIMARY KEY,
    sponsor_name TEXT NOT NULL,
    campaign_title TEXT NOT NULL,
    contract_amount_mwk INT NOT NULL DEFAULT 0,
    status TEXT NOT NULL DEFAULT 'ACTIVE',
    start_date TEXT NOT NULL DEFAULT '',
    end_date TEXT NOT NULL DEFAULT '',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

ALTER TABLE public.brand_sponsorships ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "Admin manage brand sponsorships" ON public.brand_sponsorships;
CREATE POLICY "Admin manage brand sponsorships"
ON public.brand_sponsorships FOR ALL
USING (public.is_master_admin())
WITH CHECK (public.is_master_admin());

-- ------------------------------------------------------------------------------
-- 7. HARDEN EXISTING RLS POLICIES (REMOVE CLIENT user_metadata ESCALATION)
-- ------------------------------------------------------------------------------
DROP POLICY IF EXISTS "Admins have full access to all profiles" ON public.profiles;
CREATE POLICY "Admins have full access to all profiles"
ON public.profiles FOR ALL
USING (public.is_master_admin())
WITH CHECK (public.is_master_admin());

DROP POLICY IF EXISTS "Users can update their own profile details" ON public.profiles;
CREATE POLICY "Users can update their own profile details"
ON public.profiles FOR UPDATE
USING (auth.uid() = id)
WITH CHECK (
    auth.uid() = id
    AND (
        role = (SELECT p.role FROM public.profiles p WHERE p.id = auth.uid())
        OR public.is_master_admin()
    )
    AND (
        is_verified = (SELECT p.is_verified FROM public.profiles p WHERE p.id = auth.uid())
        OR public.is_master_admin()
    )
);

DROP POLICY IF EXISTS "Admin has full access to artists" ON public.artists;
CREATE POLICY "Admin has full access to artists"
ON public.artists FOR ALL
USING (public.is_master_admin())
WITH CHECK (public.is_master_admin());

DROP POLICY IF EXISTS "Artists can insert own artist record" ON public.artists;
CREATE POLICY "Artists can insert own artist record"
ON public.artists FOR INSERT
WITH CHECK (
    public.is_master_admin()
    OR (auth.uid() IS NOT NULL AND (profile_id = auth.uid() OR id = auth.uid()::text) AND verified = FALSE)
);

DROP POLICY IF EXISTS "Artists can only update their own artist details & wallets" ON public.artists;
CREATE POLICY "Artists can only update their own artist details & wallets"
ON public.artists FOR UPDATE
USING (profile_id = auth.uid() OR id = auth.uid()::text)
WITH CHECK (
    (profile_id = auth.uid() OR id = auth.uid()::text)
    AND (
        verified = (SELECT a.verified FROM public.artists a WHERE a.id = artists.id)
        OR public.is_master_admin()
    )
);

DROP POLICY IF EXISTS "Admin full access to all artist analytics" ON public.artist_analytics;
CREATE POLICY "Admin full access to all artist analytics"
ON public.artist_analytics FOR ALL
USING (public.is_master_admin())
WITH CHECK (public.is_master_admin());

DROP POLICY IF EXISTS "Admin only access to platform analytics" ON public.admin_platform_analytics;
CREATE POLICY "Admin only access to platform analytics"
ON public.admin_platform_analytics FOR ALL
USING (public.is_master_admin())
WITH CHECK (public.is_master_admin());

DROP POLICY IF EXISTS "Admin has full access to settings" ON public.account_settings;
CREATE POLICY "Admin has full access to settings"
ON public.account_settings FOR ALL
USING (public.is_master_admin())
WITH CHECK (public.is_master_admin());

DROP POLICY IF EXISTS "Users can view and update their own settings only" ON public.account_settings;
CREATE POLICY "Users can view and update their own settings only"
ON public.account_settings FOR ALL
USING (user_id = auth.uid())
WITH CHECK (
    user_id = auth.uid()
    AND (
        ad_free_subscription = COALESCE((SELECT s.ad_free_subscription FROM public.account_settings s WHERE s.user_id = auth.uid()), FALSE)
        OR public.is_master_admin()
        OR ad_free_subscription = FALSE
    )
);

DROP POLICY IF EXISTS "Admin has full access to all artist messages" ON public.artist_messages;
CREATE POLICY "Admin has full access to all artist messages"
ON public.artist_messages FOR ALL
USING (public.is_master_admin())
WITH CHECK (public.is_master_admin());

DROP POLICY IF EXISTS "Artists can only view their own private messages" ON public.artist_messages;
CREATE POLICY "Artists can only view their own private messages"
ON public.artist_messages FOR SELECT
USING (
    auth.uid()::text = artist_id
    OR EXISTS (
        SELECT 1 FROM public.artists a
        WHERE a.id = artist_messages.artist_id
          AND a.profile_id = auth.uid()
    )
);

DROP POLICY IF EXISTS "Artists can only update their own messages" ON public.artist_messages;
CREATE POLICY "Artists can only update their own messages"
ON public.artist_messages FOR UPDATE
USING (
    auth.uid()::text = artist_id
    OR EXISTS (
        SELECT 1 FROM public.artists a
        WHERE a.id = artist_messages.artist_id
          AND a.profile_id = auth.uid()
    )
)
WITH CHECK (
    auth.uid()::text = artist_id
    OR EXISTS (
        SELECT 1 FROM public.artists a
        WHERE a.id = artist_messages.artist_id
          AND a.profile_id = auth.uid()
    )
);

DROP POLICY IF EXISTS "admin_manage_all_monetization" ON public.artist_monetization;
CREATE POLICY "admin_manage_all_monetization" ON public.artist_monetization
    FOR ALL USING (public.is_master_admin()) WITH CHECK (public.is_master_admin());

DROP POLICY IF EXISTS "admin_manage_all_applications" ON public.monetization_applications;
CREATE POLICY "admin_manage_all_applications" ON public.monetization_applications
    FOR ALL USING (public.is_master_admin()) WITH CHECK (public.is_master_admin());

DROP POLICY IF EXISTS "admin_manage_all_earnings" ON public.monetization_earnings;
CREATE POLICY "admin_manage_all_earnings" ON public.monetization_earnings
    FOR ALL USING (public.is_master_admin()) WITH CHECK (public.is_master_admin());

DROP POLICY IF EXISTS "admin_manage_all_transactions" ON public.monetization_transactions;
CREATE POLICY "admin_manage_all_transactions" ON public.monetization_transactions
    FOR ALL USING (public.is_master_admin()) WITH CHECK (public.is_master_admin());

DROP POLICY IF EXISTS "admin_manage_all_audit_logs" ON public.monetization_audit_log;
CREATE POLICY "admin_manage_all_audit_logs" ON public.monetization_audit_log
    FOR ALL USING (public.is_master_admin()) WITH CHECK (public.is_master_admin());

DROP POLICY IF EXISTS "Master admin can manage all songs" ON public.songs;
CREATE POLICY "Master admin can manage all songs"
ON public.songs FOR ALL
USING (public.is_master_admin())
WITH CHECK (public.is_master_admin());

DROP POLICY IF EXISTS "Users manage their own follows" ON public.artist_follows;
CREATE POLICY "Users manage their own follows"
ON public.artist_follows FOR ALL
USING (auth.uid()::text = user_id::text)
WITH CHECK (auth.uid()::text = user_id::text);

-- ------------------------------------------------------------------------------
-- 8. SERVER-SIDE SECURE RPCs (ATOMIC APPROVALS, PLAY COUNT, WITHDRAWALS)
-- ------------------------------------------------------------------------------

CREATE OR REPLACE FUNCTION public.increment_song_play(p_song_id TEXT)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_plays BIGINT;
BEGIN
    UPDATE public.songs
    SET plays_count = plays_count + 1
    WHERE id = p_song_id
      AND approval_status = 'APPROVED'
      AND publication_status = 'PUBLISHED'
    RETURNING plays_count INTO v_plays;

    IF v_plays IS NULL THEN
        RETURN jsonb_build_object('success', false, 'error', 'Song not found or not published');
    END IF;

    IF auth.uid() IS NOT NULL THEN
        INSERT INTO public.user_listening_history (id, user_id, song_id)
        VALUES ('lh_' || substr(md5(random()::text || clock_timestamp()::text), 1, 16), auth.uid(), p_song_id);
    END IF;

    RETURN jsonb_build_object('success', true, 'song_id', p_song_id, 'plays_count', v_plays);
END;
$$;

CREATE OR REPLACE FUNCTION public.admin_review_verification(
    p_request_id TEXT,
    p_decision TEXT,
    p_rejection_reason TEXT DEFAULT NULL
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_req RECORD;
    v_admin_email TEXT;
    v_clean_decision TEXT;
BEGIN
    IF NOT public.is_master_admin() THEN
        RAISE EXCEPTION 'Forbidden: Master Administrator access required';
    END IF;

    v_clean_decision := UPPER(TRIM(COALESCE(p_decision, '')));
    IF v_clean_decision NOT IN ('APPROVED', 'REJECTED') THEN
        RAISE EXCEPTION 'Invalid decision: must be APPROVED or REJECTED';
    END IF;

    SELECT * INTO v_req FROM public.verification_requests WHERE id = p_request_id FOR UPDATE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Verification request not found';
    END IF;

    v_admin_email := COALESCE(auth.jwt() ->> 'email', 'chigayochisomo29@gmail.com');

    UPDATE public.verification_requests
    SET status = v_clean_decision,
        decision = v_clean_decision,
        reviewed_by_admin_id = auth.uid(),
        reviewed_at = NOW(),
        rejection_reason = CASE WHEN v_clean_decision = 'REJECTED' THEN NULLIF(TRIM(p_rejection_reason), '') ELSE NULL END
    WHERE id = p_request_id;

    IF v_clean_decision = 'APPROVED' THEN
        UPDATE public.profiles
        SET is_verified = TRUE, updated_at = NOW()
        WHERE id::text = v_req.user_id OR LOWER(email) = LOWER(v_req.email);

        UPDATE public.artists
        SET verified = TRUE
        WHERE id = v_req.user_id OR profile_id::text = v_req.user_id;
    END IF;

    INSERT INTO public.admin_approval_logs (
        id, request_id, request_type, target_user_id, decision, administrator_id, administrator_email, rejection_reason, reviewed_at
    ) VALUES (
        'log_' || substr(md5(random()::text || clock_timestamp()::text), 1, 16),
        p_request_id, 'VERIFICATION_BADGE', v_req.user_id, v_clean_decision,
        auth.uid(), v_admin_email,
        CASE WHEN v_clean_decision = 'REJECTED' THEN p_rejection_reason ELSE NULL END,
        NOW()
    );

    INSERT INTO public.user_notifications (
        id, user_id, title, message, notification_type, related_request_id
    ) VALUES (
        'notif_' || substr(md5(random()::text || clock_timestamp()::text), 1, 16),
        v_req.user_id,
        CASE WHEN v_clean_decision = 'APPROVED' THEN 'Blue Verification Badge Approved' ELSE 'Verification Request Declined' END,
        CASE WHEN v_clean_decision = 'APPROVED'
             THEN 'Your Blue Artist Verification Badge is now active across your Zest Media Malawi profile.'
             ELSE 'Your verification request was declined: ' || COALESCE(NULLIF(TRIM(p_rejection_reason), ''), 'Payment proof could not be verified.') END,
        'VERIFICATION',
        p_request_id
    );

    RETURN jsonb_build_object(
        'success', true,
        'request_id', p_request_id,
        'decision', v_clean_decision,
        'reviewed_at', NOW()
    );
END;
$$;

CREATE OR REPLACE FUNCTION public.admin_review_song(
    p_song_id TEXT,
    p_decision TEXT,
    p_rejection_reason TEXT DEFAULT NULL
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_song RECORD;
    v_admin_email TEXT;
    v_clean_decision TEXT;
BEGIN
    IF NOT public.is_master_admin() THEN
        RAISE EXCEPTION 'Forbidden: Master Administrator access required';
    END IF;

    v_clean_decision := UPPER(TRIM(COALESCE(p_decision, '')));
    IF v_clean_decision NOT IN ('APPROVED', 'REJECTED') THEN
        RAISE EXCEPTION 'Invalid decision: must be APPROVED or REJECTED';
    END IF;

    SELECT * INTO v_song FROM public.songs WHERE id = p_song_id FOR UPDATE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Song record not found';
    END IF;

    v_admin_email := COALESCE(auth.jwt() ->> 'email', 'chigayochisomo29@gmail.com');

    UPDATE public.songs
    SET approval_status = v_clean_decision,
        publication_status = CASE WHEN v_clean_decision = 'APPROVED' THEN 'PUBLISHED' ELSE 'UNPUBLISHED' END,
        approved = (v_clean_decision = 'APPROVED'),
        rejection_reason = CASE WHEN v_clean_decision = 'REJECTED' THEN NULLIF(TRIM(p_rejection_reason), '') ELSE NULL END,
        reviewed_by = auth.uid(),
        reviewed_at = NOW()
    WHERE id = p_song_id;

    INSERT INTO public.admin_approval_logs (
        id, request_id, request_type, target_user_id, decision, administrator_id, administrator_email, rejection_reason, reviewed_at
    ) VALUES (
        'log_' || substr(md5(random()::text || clock_timestamp()::text), 1, 16),
        p_song_id, 'SONG_SUBMISSION', v_song.artist_id, v_clean_decision,
        auth.uid(), v_admin_email,
        CASE WHEN v_clean_decision = 'REJECTED' THEN p_rejection_reason ELSE NULL END,
        NOW()
    );

    INSERT INTO public.user_notifications (
        id, user_id, title, message, notification_type, related_request_id
    ) VALUES (
        'notif_' || substr(md5(random()::text || clock_timestamp()::text), 1, 16),
        v_song.artist_id,
        CASE WHEN v_clean_decision = 'APPROVED' THEN 'Track Published: ' || v_song.title ELSE 'Track Declined: ' || v_song.title END,
        CASE WHEN v_clean_decision = 'APPROVED'
             THEN 'Your upload "' || v_song.title || '" has been approved and is now streaming live.'
             ELSE 'Your upload "' || v_song.title || '" was declined: ' || COALESCE(NULLIF(TRIM(p_rejection_reason), ''), 'Review guidelines not met.') END,
        'SONG_REVIEW',
        p_song_id
    );

    RETURN jsonb_build_object('success', true, 'song_id', p_song_id, 'decision', v_clean_decision);
END;
$$;

CREATE OR REPLACE FUNCTION public.admin_review_monetization(
    p_app_id TEXT,
    p_decision TEXT,
    p_notes TEXT DEFAULT NULL
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_app RECORD;
    v_admin_email TEXT;
    v_clean_decision TEXT;
BEGIN
    IF NOT public.is_master_admin() THEN
        RAISE EXCEPTION 'Forbidden: Master Administrator access required';
    END IF;

    v_clean_decision := UPPER(TRIM(COALESCE(p_decision, '')));
    IF v_clean_decision NOT IN ('APPROVED', 'REJECTED', 'SUSPENDED') THEN
        RAISE EXCEPTION 'Invalid monetization decision';
    END IF;

    SELECT * INTO v_app FROM public.monetization_applications WHERE id = p_app_id FOR UPDATE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Monetization application not found';
    END IF;

    v_admin_email := COALESCE(auth.jwt() ->> 'email', 'chigayochisomo29@gmail.com');

    UPDATE public.monetization_applications
    SET status = v_clean_decision,
        reviewed_at = NOW(),
        reviewed_by = v_admin_email,
        admin_notes = COALESCE(NULLIF(TRIM(p_notes), ''), admin_notes)
    WHERE id = p_app_id;

    INSERT INTO public.artist_monetization (
        artist_id, status, is_monetized, followers_at_evaluation, listeners_at_evaluation,
        approved_at, approved_by, suspended_at, suspension_reason, updated_at
    ) VALUES (
        v_app.artist_id,
        v_clean_decision,
        (v_clean_decision = 'APPROVED'),
        v_app.followers_count,
        v_app.total_listeners,
        CASE WHEN v_clean_decision = 'APPROVED' THEN NOW() ELSE NULL END,
        CASE WHEN v_clean_decision = 'APPROVED' THEN v_admin_email ELSE NULL END,
        CASE WHEN v_clean_decision = 'SUSPENDED' THEN NOW() ELSE NULL END,
        CASE WHEN v_clean_decision IN ('REJECTED', 'SUSPENDED') THEN p_notes ELSE NULL END,
        NOW()
    )
    ON CONFLICT (artist_id) DO UPDATE SET
        status = EXCLUDED.status,
        is_monetized = EXCLUDED.is_monetized,
        approved_at = COALESCE(EXCLUDED.approved_at, public.artist_monetization.approved_at),
        approved_by = COALESCE(EXCLUDED.approved_by, public.artist_monetization.approved_by),
        suspended_at = EXCLUDED.suspended_at,
        suspension_reason = EXCLUDED.suspension_reason,
        updated_at = NOW();

    INSERT INTO public.admin_approval_logs (
        id, request_id, request_type, target_user_id, decision, administrator_id, administrator_email, rejection_reason, reviewed_at
    ) VALUES (
        'log_' || substr(md5(random()::text || clock_timestamp()::text), 1, 16),
        p_app_id, 'MONETIZATION', v_app.artist_id, v_clean_decision,
        auth.uid(), v_admin_email,
        CASE WHEN v_clean_decision IN ('REJECTED', 'SUSPENDED') THEN p_notes ELSE NULL END,
        NOW()
    );

    INSERT INTO public.user_notifications (
        id, user_id, title, message, notification_type, related_request_id
    ) VALUES (
        'notif_' || substr(md5(random()::text || clock_timestamp()::text), 1, 16),
        v_app.artist_id,
        'Monetization Status: ' || v_clean_decision,
        COALESCE(NULLIF(TRIM(p_notes), ''), 'Your monetization application status is now ' || v_clean_decision || '.'),
        'MONETIZATION',
        p_app_id
    );

    RETURN jsonb_build_object('success', true, 'application_id', p_app_id, 'decision', v_clean_decision);
END;
$$;

-- Harden request_artist_withdrawal to prevent calling on behalf of another artist
CREATE OR REPLACE FUNCTION public.request_artist_withdrawal(
    p_artist_id TEXT,
    p_amount NUMERIC,
    p_payment_method VARCHAR,
    p_phone_number VARCHAR,
    p_account_name VARCHAR,
    p_idempotency_key VARCHAR
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_wallet RECORD;
    v_req_id TEXT;
    v_ref_id TEXT;
BEGIN
    IF auth.uid() IS NULL THEN
        RAISE EXCEPTION 'Authentication required';
    END IF;

    IF auth.uid()::text <> p_artist_id AND NOT public.is_master_admin() THEN
        RAISE EXCEPTION 'Forbidden: You can only withdraw from your own wallet';
    END IF;

    IF EXISTS (SELECT 1 FROM public.withdrawal_requests WHERE idempotency_key = p_idempotency_key) THEN
        RETURN jsonb_build_object('success', false, 'error', 'Duplicate withdrawal request detected');
    END IF;

    SELECT * INTO v_wallet FROM public.artist_wallets WHERE artist_id = p_artist_id FOR UPDATE;
    IF NOT FOUND THEN
        RETURN jsonb_build_object('success', false, 'error', 'Artist wallet not found');
    END IF;

    IF v_wallet.is_frozen THEN
        RETURN jsonb_build_object('success', false, 'error', 'Wallet is temporarily frozen by administration');
    END IF;

    IF v_wallet.available_balance < p_amount THEN
        RETURN jsonb_build_object('success', false, 'error', 'Insufficient available balance');
    END IF;

    UPDATE public.artist_wallets
    SET available_balance = available_balance - p_amount,
        pending_balance = pending_balance + p_amount,
        updated_at = NOW()
    WHERE artist_id = p_artist_id;

    v_req_id := 'wdr_' || substr(md5(random()::text || clock_timestamp()::text), 1, 16);
    v_ref_id := 'ZM-' || to_char(NOW(), 'YYYYMMDD') || '-' || substr(md5(random()::text), 1, 8);

    INSERT INTO public.withdrawal_requests (
        id, artist_id, amount, net_disbursement, payment_method, phone_number,
        account_holder_name, status, reference_id, idempotency_key, requested_at
    ) VALUES (
        v_req_id, p_artist_id, p_amount, p_amount, p_payment_method, p_phone_number,
        p_account_name, 'PENDING', v_ref_id, p_idempotency_key, NOW()
    );

    RETURN jsonb_build_object(
        'success', true,
        'withdrawal_id', v_req_id,
        'reference_id', v_ref_id,
        'amount', p_amount,
        'status', 'PENDING'
    );
END;
$$;
