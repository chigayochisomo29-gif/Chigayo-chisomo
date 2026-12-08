-- ==============================================================================
-- ZEST MEDIA MALAWI — MASTER IDEMPOTENT SUPABASE BACKEND SETUP
-- Project URL: https://wzqunphckmivzqucgbvh.supabase.co
-- Master Admin: chigayochisomo29@gmail.com
--
-- Safe to execute multiple times in Supabase Dashboard -> SQL Editor.
-- Preserves all existing users, artists, songs, and transactions while
-- resolving schema order, policy conflicts, signup triggers, and PayChangu tables.
-- ==============================================================================

CREATE EXTENSION IF NOT EXISTS "uuid-ossp";

-- ------------------------------------------------------------------------------
-- 1. CORE TYPES, PROFILES & SETTINGS
-- ------------------------------------------------------------------------------
DO $$ BEGIN
    CREATE TYPE public.app_role AS ENUM ('admin', 'artist', 'listener');
EXCEPTION
    WHEN duplicate_object THEN NULL;
END $$;

CREATE TABLE IF NOT EXISTS public.profiles (
    id UUID PRIMARY KEY REFERENCES auth.users(id) ON DELETE CASCADE,
    email TEXT UNIQUE NOT NULL,
    full_name TEXT NOT NULL,
    username TEXT,
    role public.app_role NOT NULL DEFAULT 'listener',
    avatar_url TEXT,
    cover_url TEXT,
    bio TEXT,
    is_verified BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT TIMEZONE('utc'::text, NOW()),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT TIMEZONE('utc'::text, NOW())
);

ALTER TABLE public.profiles
    ADD COLUMN IF NOT EXISTS username TEXT,
    ADD COLUMN IF NOT EXISTS cover_url TEXT,
    ADD COLUMN IF NOT EXISTS bio TEXT,
    ADD COLUMN IF NOT EXISTS is_verified BOOLEAN NOT NULL DEFAULT FALSE;

CREATE TABLE IF NOT EXISTS public.account_settings (
    user_id UUID PRIMARY KEY REFERENCES auth.users(id) ON DELETE CASCADE,
    audio_quality TEXT DEFAULT 'High (320 kbps)',
    download_wifi_only BOOLEAN DEFAULT TRUE,
    crossfade_seconds INT DEFAULT 3,
    autoplay_similar BOOLEAN DEFAULT TRUE,
    new_release_notifications BOOLEAN DEFAULT TRUE,
    live_news_notifications BOOLEAN DEFAULT TRUE,
    private_listening BOOLEAN DEFAULT FALSE,
    ad_free_subscription BOOLEAN DEFAULT FALSE,
    notify_milestones BOOLEAN DEFAULT TRUE,
    allow_listener_notes BOOLEAN DEFAULT TRUE,
    public_discoverable BOOLEAN DEFAULT TRUE,
    app_language TEXT NOT NULL DEFAULT 'English',
    data_saver_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    is_dark_theme BOOLEAN NOT NULL DEFAULT TRUE,
    share_listening_activity BOOLEAN NOT NULL DEFAULT TRUE,
    airtel_money_phone TEXT,
    tnm_mpamba_phone TEXT,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT TIMEZONE('utc'::text, NOW())
);

ALTER TABLE public.account_settings
    ADD COLUMN IF NOT EXISTS app_language TEXT NOT NULL DEFAULT 'English',
    ADD COLUMN IF NOT EXISTS data_saver_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS is_dark_theme BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN IF NOT EXISTS share_listening_activity BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN IF NOT EXISTS airtel_money_phone TEXT,
    ADD COLUMN IF NOT EXISTS tnm_mpamba_phone TEXT;

-- ------------------------------------------------------------------------------
-- 2. SAFE MASTER ADMIN CHECK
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
-- 3. ARTISTS, ANALYTICS & STORAGE TABLES
-- ------------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.artists (
    id TEXT PRIMARY KEY,
    profile_id UUID REFERENCES public.profiles(id) ON DELETE SET NULL,
    artist_name TEXT NOT NULL,
    bio TEXT,
    avatar_url TEXT,
    banner_url TEXT,
    verified BOOLEAN NOT NULL DEFAULT FALSE,
    followers_count INT NOT NULL DEFAULT 0,
    monthly_listeners INT NOT NULL DEFAULT 0,
    primary_genre TEXT NOT NULL DEFAULT 'Afro-Pop',
    top_city TEXT NOT NULL DEFAULT 'Blantyre',
    airtel_money_phone TEXT,
    airtel_money_name TEXT,
    tnm_mpamba_phone TEXT,
    tnm_mpamba_name TEXT,
    primary_payment_method TEXT DEFAULT 'TNM_MPAMBA',
    available_balance_mwk BIGINT NOT NULL DEFAULT 0,
    pending_withdrawals_mwk BIGINT NOT NULL DEFAULT 0,
    total_royalties_earned_mwk BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT TIMEZONE('utc'::text, NOW())
);

CREATE TABLE IF NOT EXISTS public.artist_analytics (
    id TEXT PRIMARY KEY,
    artist_id TEXT NOT NULL REFERENCES public.artists(id) ON DELETE CASCADE,
    total_plays BIGINT NOT NULL DEFAULT 0,
    unique_listeners INT NOT NULL DEFAULT 0,
    weekly_plays INT NOT NULL DEFAULT 0,
    monthly_plays INT NOT NULL DEFAULT 0,
    most_popular_song_id TEXT,
    royalties_accrued_mwk BIGINT NOT NULL DEFAULT 0,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT TIMEZONE('utc'::text, NOW())
);

CREATE TABLE IF NOT EXISTS public.admin_platform_analytics (
    id TEXT PRIMARY KEY,
    total_platform_streams BIGINT NOT NULL DEFAULT 1489200,
    total_registered_users INT NOT NULL DEFAULT 14890,
    total_active_listeners INT NOT NULL DEFAULT 9420,
    advertising_revenue_mwk BIGINT NOT NULL DEFAULT 485000,
    subscription_revenue_mwk BIGINT NOT NULL DEFAULT 285000,
    artist_royalties_owed_mwk BIGINT NOT NULL DEFAULT 345000,
    platform_profit_mwk BIGINT NOT NULL DEFAULT 425000,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT TIMEZONE('utc'::text, NOW())
);

INSERT INTO public.admin_platform_analytics (id) VALUES ('default')
ON CONFLICT (id) DO NOTHING;

CREATE TABLE IF NOT EXISTS public.songs (
    id TEXT PRIMARY KEY,
    artist_id TEXT NOT NULL,
    artist_name TEXT NOT NULL,
    title TEXT NOT NULL,
    genre TEXT NOT NULL DEFAULT 'Afro-Pop',
    release_year TEXT NOT NULL DEFAULT '2026',
    audio_bucket TEXT NOT NULL DEFAULT 'private-uploads' CHECK (audio_bucket IN ('music', 'private-uploads')),
    audio_object_path TEXT NOT NULL,
    artwork_bucket TEXT NOT NULL DEFAULT 'artwork',
    artwork_object_path TEXT,
    audio_url TEXT NOT NULL,
    cover_url TEXT,
    file_size_bytes BIGINT NOT NULL DEFAULT 0 CHECK (file_size_bytes >= 0),
    artwork_size_bytes BIGINT NOT NULL DEFAULT 0 CHECK (artwork_size_bytes >= 0),
    audio_format TEXT NOT NULL DEFAULT 'mp3',
    duration_seconds INTEGER NOT NULL DEFAULT 0 CHECK (duration_seconds >= 0),
    content_hash TEXT,
    upload_date TIMESTAMPTZ NOT NULL DEFAULT TIMEZONE('utc'::text, NOW()),
    approval_status TEXT NOT NULL DEFAULT 'PENDING' CHECK (approval_status IN ('PENDING', 'APPROVED', 'REJECTED')),
    publication_status TEXT NOT NULL DEFAULT 'UNPUBLISHED' CHECK (publication_status IN ('UNPUBLISHED', 'PUBLISHED', 'ARCHIVED')),
    approved BOOLEAN NOT NULL DEFAULT FALSE,
    plays_count BIGINT NOT NULL DEFAULT 0,
    likes_count INTEGER NOT NULL DEFAULT 0,
    lyrics TEXT,
    rejection_reason TEXT,
    reviewed_by UUID,
    reviewed_at TIMESTAMPTZ,
    CONSTRAINT unique_storage_object UNIQUE (audio_bucket, audio_object_path),
    CONSTRAINT unique_artist_content_hash UNIQUE (artist_id, content_hash)
);

ALTER TABLE public.songs
    ADD COLUMN IF NOT EXISTS rejection_reason TEXT,
    ADD COLUMN IF NOT EXISTS reviewed_by UUID,
    ADD COLUMN IF NOT EXISTS reviewed_at TIMESTAMPTZ;

CREATE INDEX IF NOT EXISTS idx_songs_artist ON public.songs(artist_id);
CREATE INDEX IF NOT EXISTS idx_songs_status ON public.songs(approval_status, publication_status);
CREATE INDEX IF NOT EXISTS idx_songs_plays ON public.songs(plays_count DESC);

CREATE TABLE IF NOT EXISTS public.upload_jobs (
    id TEXT PRIMARY KEY,
    song_id TEXT NOT NULL,
    artist_id TEXT NOT NULL,
    title TEXT NOT NULL,
    audio_bucket TEXT NOT NULL,
    audio_object_path TEXT NOT NULL,
    artwork_object_path TEXT,
    content_hash TEXT NOT NULL,
    file_size_bytes BIGINT NOT NULL DEFAULT 0,
    state TEXT NOT NULL DEFAULT 'FAILED',
    error_message TEXT,
    retry_count INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT TIMEZONE('utc'::text, NOW()),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT TIMEZONE('utc'::text, NOW())
);

-- ------------------------------------------------------------------------------
-- 4. SOCIAL GRAPH, PLAYLISTS, COMMENTS, HISTORY & MESSAGING
-- ------------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.liked_songs (
    song_id TEXT NOT NULL,
    user_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT TIMEZONE('utc'::text, NOW()),
    PRIMARY KEY (song_id, user_id)
);

CREATE TABLE IF NOT EXISTS public.artist_follows (
    id TEXT PRIMARY KEY,
    user_id TEXT NOT NULL,
    artist_id TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT TIMEZONE('utc'::text, NOW()),
    CONSTRAINT unique_user_artist_follow UNIQUE (user_id, artist_id)
);

CREATE INDEX IF NOT EXISTS idx_artist_follows_artist ON public.artist_follows(artist_id);
CREATE INDEX IF NOT EXISTS idx_artist_follows_user ON public.artist_follows(user_id);

CREATE TABLE IF NOT EXISTS public.user_playlists (
    id TEXT PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    title TEXT NOT NULL,
    description TEXT DEFAULT '',
    created_at TIMESTAMPTZ NOT NULL DEFAULT TIMEZONE('utc'::text, NOW())
);

CREATE TABLE IF NOT EXISTS public.playlist_songs (
    playlist_id TEXT NOT NULL REFERENCES public.user_playlists(id) ON DELETE CASCADE,
    song_id TEXT NOT NULL,
    added_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    PRIMARY KEY (playlist_id, song_id)
);

CREATE TABLE IF NOT EXISTS public.user_listening_history (
    id TEXT PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    song_id TEXT NOT NULL,
    played_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_listening_history_user ON public.user_listening_history(user_id, played_at DESC);

CREATE TABLE IF NOT EXISTS public.song_comments (
    id TEXT PRIMARY KEY,
    song_id TEXT NOT NULL,
    user_id TEXT NOT NULL,
    user_name TEXT NOT NULL,
    text TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_song_comments_song ON public.song_comments(song_id, created_at DESC);

CREATE TABLE IF NOT EXISTS public.artist_messages (
    id TEXT PRIMARY KEY,
    artist_id TEXT NOT NULL,
    artist_name TEXT NOT NULL DEFAULT '',
    title TEXT NOT NULL,
    content TEXT NOT NULL,
    category TEXT NOT NULL DEFAULT 'EXECUTIVE',
    metric_highlight TEXT,
    sent_by_admin BOOLEAN NOT NULL DEFAULT TRUE,
    is_read BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- ------------------------------------------------------------------------------
-- 5. MONETIZATION, ROYALTY ENGINE & PAYCHANGU TABLES
-- ------------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.artist_wallets (
    artist_id TEXT PRIMARY KEY,
    available_balance NUMERIC(12, 2) NOT NULL DEFAULT 0.00 CHECK (available_balance >= 0.00),
    pending_balance NUMERIC(12, 2) NOT NULL DEFAULT 0.00 CHECK (pending_balance >= 0.00),
    lifetime_earnings NUMERIC(12, 2) NOT NULL DEFAULT 0.00 CHECK (lifetime_earnings >= 0.00),
    total_withdrawn NUMERIC(12, 2) NOT NULL DEFAULT 0.00 CHECK (total_withdrawn >= 0.00),
    currency VARCHAR(6) NOT NULL DEFAULT 'MWK',
    is_frozen BOOLEAN NOT NULL DEFAULT FALSE,
    last_reconciled_at TIMESTAMPTZ DEFAULT NOW(),
    created_at TIMESTAMPTZ DEFAULT NOW(),
    updated_at TIMESTAMPTZ DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS public.payment_methods (
    id TEXT PRIMARY KEY,
    artist_id TEXT NOT NULL REFERENCES public.artist_wallets(artist_id) ON DELETE CASCADE,
    provider VARCHAR(20) NOT NULL CHECK (provider IN ('AIRTEL_MONEY', 'TNM_MPAMBA')),
    phone_number VARCHAR(20) NOT NULL,
    account_name VARCHAR(120) NOT NULL,
    is_verified BOOLEAN NOT NULL DEFAULT FALSE,
    is_default BOOLEAN NOT NULL DEFAULT FALSE,
    verification_method VARCHAR(30) DEFAULT 'OTP_AND_KYC',
    verified_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ DEFAULT NOW(),
    CONSTRAINT valid_malawi_phone CHECK (
        (provider = 'AIRTEL_MONEY' AND phone_number ~ '^((\+?265)|0)?(99|98)[0-9]{7}$') OR
        (provider = 'TNM_MPAMBA' AND phone_number ~ '^((\+?265)|0)?(88|31)[0-9]{7}$')
    )
);

CREATE TABLE IF NOT EXISTS public.royalty_transactions (
    id TEXT PRIMARY KEY,
    artist_id TEXT NOT NULL REFERENCES public.artist_wallets(artist_id) ON DELETE CASCADE,
    song_id TEXT NOT NULL,
    song_title TEXT NOT NULL,
    stream_count BIGINT NOT NULL CHECK (stream_count > 0),
    rate_per_stream NUMERIC(8, 4) NOT NULL DEFAULT 3.5000,
    gross_amount NUMERIC(12, 2) NOT NULL,
    platform_fee NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    net_royalty NUMERIC(12, 2) NOT NULL,
    period_label VARCHAR(60) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'CREDITED' CHECK (status IN ('PENDING_AUDIT', 'CREDITED', 'HELD')),
    created_at TIMESTAMPTZ DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS public.withdrawal_requests (
    id TEXT PRIMARY KEY,
    artist_id TEXT NOT NULL REFERENCES public.artist_wallets(artist_id) ON DELETE RESTRICT,
    amount NUMERIC(12, 2) NOT NULL CHECK (amount >= 500.00),
    fee NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    net_disbursement NUMERIC(12, 2) NOT NULL,
    payment_method VARCHAR(20) NOT NULL CHECK (payment_method IN ('AIRTEL_MONEY', 'TNM_MPAMBA')),
    phone_number VARCHAR(20) NOT NULL,
    account_holder_name VARCHAR(120) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'APPROVED', 'PROCESSING', 'COMPLETED', 'REJECTED', 'FAILED')),
    reference_id VARCHAR(64) UNIQUE NOT NULL,
    idempotency_key VARCHAR(128) UNIQUE NOT NULL,
    admin_notes TEXT,
    failure_reason TEXT,
    retry_eligible BOOLEAN NOT NULL DEFAULT FALSE,
    requested_at TIMESTAMPTZ DEFAULT NOW(),
    processed_at TIMESTAMPTZ
);

CREATE TABLE IF NOT EXISTS public.payout_transactions (
    id TEXT PRIMARY KEY,
    withdrawal_id TEXT NOT NULL,
    provider VARCHAR(20) NOT NULL CHECK (provider IN ('AIRTEL_MONEY', 'TNM_MPAMBA')),
    external_reference VARCHAR(120) UNIQUE,
    amount NUMERIC(12, 2) NOT NULL,
    fee NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    status VARCHAR(20) NOT NULL DEFAULT 'INITIATED' CHECK (status IN ('INITIATED', 'SENT', 'SUCCESS', 'FAILED')),
    idempotency_key VARCHAR(128) UNIQUE NOT NULL,
    gateway_mode VARCHAR(20) NOT NULL DEFAULT 'SANDBOX' CHECK (gateway_mode IN ('SANDBOX', 'PRODUCTION')),
    raw_response JSONB,
    retry_count INT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ DEFAULT NOW(),
    updated_at TIMESTAMPTZ DEFAULT NOW()
);

-- Allow payout_transactions to track both ARTIST (withdrawal_requests) and PLATFORM (withdrawal_transactions) disbursements
ALTER TABLE public.payout_transactions
    DROP CONSTRAINT IF EXISTS payout_transactions_withdrawal_id_fkey;

CREATE TABLE IF NOT EXISTS public.payment_webhooks (
    id TEXT PRIMARY KEY,
    provider VARCHAR(20) NOT NULL,
    event_type VARCHAR(60) NOT NULL,
    external_reference VARCHAR(120),
    signature VARCHAR(256),
    payload JSONB NOT NULL,
    processed BOOLEAN NOT NULL DEFAULT FALSE,
    received_at TIMESTAMPTZ DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS public.artist_monetization (
    artist_id TEXT PRIMARY KEY,
    status VARCHAR(30) NOT NULL DEFAULT 'NOT_ELIGIBLE' CHECK (
        status IN ('NOT_ELIGIBLE', 'ELIGIBLE', 'PENDING_REVIEW', 'APPROVED', 'REJECTED', 'SUSPENDED')
    ),
    is_monetized BOOLEAN NOT NULL DEFAULT FALSE,
    followers_at_evaluation INT NOT NULL DEFAULT 0,
    listeners_at_evaluation BIGINT NOT NULL DEFAULT 0,
    approved_at TIMESTAMPTZ,
    approved_by TEXT,
    suspended_at TIMESTAMPTZ,
    suspension_reason TEXT,
    created_at TIMESTAMPTZ DEFAULT NOW(),
    updated_at TIMESTAMPTZ DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS public.monetization_applications (
    id TEXT PRIMARY KEY,
    artist_id TEXT NOT NULL,
    artist_name VARCHAR(120) NOT NULL,
    artist_email VARCHAR(120) NOT NULL,
    followers_count INT NOT NULL CHECK (followers_count >= 20000),
    total_listeners BIGINT NOT NULL CHECK (total_listeners >= 800000),
    primary_genre VARCHAR(60) NOT NULL DEFAULT 'Afro-Pop',
    contact_phone VARCHAR(30) NOT NULL,
    mobile_money_provider VARCHAR(30) NOT NULL CHECK (mobile_money_provider IN ('AIRTEL_MONEY', 'TNM_MPAMBA')),
    national_id_or_passport VARCHAR(60),
    statement_note TEXT,
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING_REVIEW' CHECK (
        status IN ('PENDING_REVIEW', 'APPROVED', 'REJECTED', 'SUSPENDED')
    ),
    applied_at TIMESTAMPTZ DEFAULT NOW(),
    reviewed_at TIMESTAMPTZ,
    reviewed_by TEXT,
    admin_notes TEXT
);

CREATE TABLE IF NOT EXISTS public.monetization_earnings (
    id TEXT PRIMARY KEY,
    artist_id TEXT NOT NULL UNIQUE REFERENCES public.artist_monetization(artist_id) ON DELETE CASCADE,
    total_earnings NUMERIC(14, 2) NOT NULL DEFAULT 0.00 CHECK (total_earnings >= 0.00),
    available_balance NUMERIC(14, 2) NOT NULL DEFAULT 0.00 CHECK (available_balance >= 0.00),
    total_withdrawn NUMERIC(14, 2) NOT NULL DEFAULT 0.00 CHECK (total_withdrawn >= 0.00),
    currency VARCHAR(6) NOT NULL DEFAULT 'MWK',
    last_calculated_at TIMESTAMPTZ DEFAULT NOW(),
    updated_at TIMESTAMPTZ DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS public.monetization_transactions (
    id TEXT PRIMARY KEY,
    artist_id TEXT NOT NULL REFERENCES public.artist_monetization(artist_id) ON DELETE CASCADE,
    application_id TEXT,
    amount NUMERIC(14, 2) NOT NULL CHECK (amount > 0.00),
    transaction_type VARCHAR(40) NOT NULL CHECK (
        transaction_type IN ('ROYALTY_CREDIT', 'AD_REVENUE_SHARE', 'STREAM_BONUS', 'WITHDRAWAL_DISBURSEMENT')
    ),
    status VARCHAR(30) NOT NULL DEFAULT 'COMPLETED' CHECK (
        status IN ('PENDING', 'COMPLETED', 'HELD', 'REVERSED')
    ),
    reference TEXT NOT NULL UNIQUE,
    created_at TIMESTAMPTZ DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS public.monetization_audit_log (
    id TEXT PRIMARY KEY,
    application_id TEXT,
    artist_id TEXT NOT NULL,
    action_type VARCHAR(40) NOT NULL CHECK (
        action_type IN ('APPLICATION_SUBMITTED', 'APPLICATION_APPROVED', 'APPLICATION_REJECTED', 'MONETIZATION_SUSPENDED', 'MONETIZATION_REACTIVATED')
    ),
    performed_by TEXT NOT NULL,
    notes TEXT,
    created_at TIMESTAMPTZ DEFAULT NOW()
);

-- ------------------------------------------------------------------------------
-- 6. PLATFORM SETTINGS, ADS, REVENUE WALLET, PLATFORM WITHDRAWALS & PAYCHANGU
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

CREATE TABLE IF NOT EXISTS public.ad_campaigns (
    id TEXT PRIMARY KEY,
    title TEXT NOT NULL,
    description TEXT NOT NULL,
    advertiser_name TEXT NOT NULL,
    placement TEXT NOT NULL CHECK (placement IN ('DISCOVER_BANNER', 'SPONSORED_CARD', 'FEED_INLINE', 'PLAYER_BANNER')),
    action_label TEXT NOT NULL,
    target_url TEXT NOT NULL,
    cpm_mwk NUMERIC(10, 2) NOT NULL DEFAULT 850.00,
    cpc_mwk NUMERIC(10, 2) NOT NULL DEFAULT 120.00,
    budget_mwk NUMERIC(12, 2) NOT NULL DEFAULT 500000.00,
    spent_mwk NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT TIMEZONE('utc'::text, NOW())
);

CREATE TABLE IF NOT EXISTS public.ad_event_logs (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    campaign_id TEXT NOT NULL REFERENCES public.ad_campaigns(id) ON DELETE CASCADE,
    event_type TEXT NOT NULL CHECK (event_type IN ('IMPRESSION', 'CLICK')),
    placement TEXT NOT NULL,
    user_id TEXT,
    ip_hash TEXT,
    revenue_mwk NUMERIC(10, 4) NOT NULL DEFAULT 0.0000,
    created_at TIMESTAMPTZ NOT NULL DEFAULT TIMEZONE('utc'::text, NOW())
);

CREATE INDEX IF NOT EXISTS idx_ad_event_logs_campaign ON public.ad_event_logs(campaign_id);
CREATE INDEX IF NOT EXISTS idx_ad_event_logs_created ON public.ad_event_logs(created_at);

CREATE TABLE IF NOT EXISTS public.platform_wallet (
    id TEXT PRIMARY KEY DEFAULT 'MAIN_PLATFORM_WALLET',
    total_revenue_mwk NUMERIC(14, 2) NOT NULL DEFAULT 0.00,
    available_balance_mwk NUMERIC(14, 2) NOT NULL DEFAULT 0.00,
    pending_revenue_mwk NUMERIC(14, 2) NOT NULL DEFAULT 0.00,
    total_withdrawn_mwk NUMERIC(14, 2) NOT NULL DEFAULT 0.00,
    total_impressions BIGINT NOT NULL DEFAULT 0,
    total_clicks BIGINT NOT NULL DEFAULT 0,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT TIMEZONE('utc'::text, NOW())
);

CREATE TABLE IF NOT EXISTS public.withdrawal_transactions (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    recipient_email TEXT NOT NULL,
    recipient_name TEXT NOT NULL,
    destination TEXT NOT NULL CHECK (destination IN ('AIRTEL_MONEY', 'TNM_MPAMBA')),
    phone_number TEXT NOT NULL,
    amount_mwk NUMERIC(12, 2) NOT NULL CHECK (amount_mwk >= 500.00),
    fee_mwk NUMERIC(10, 2) NOT NULL DEFAULT 0.00,
    net_payout_mwk NUMERIC(12, 2) NOT NULL,
    status TEXT NOT NULL CHECK (status IN ('PENDING', 'PROCESSING', 'COMPLETED', 'FAILED')),
    provider_reference TEXT NOT NULL UNIQUE,
    external_reference TEXT,
    idempotency_key TEXT NOT NULL UNIQUE,
    gateway_mode VARCHAR(20) NOT NULL DEFAULT 'SANDBOX',
    notes TEXT,
    failure_reason TEXT,
    completed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT TIMEZONE('utc'::text, NOW()),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT TIMEZONE('utc'::text, NOW())
);

ALTER TABLE public.withdrawal_transactions
    DROP CONSTRAINT IF EXISTS withdrawal_transactions_amount_mwk_check,
    ADD CONSTRAINT withdrawal_transactions_amount_mwk_check CHECK (amount_mwk >= 500.00),
    ADD COLUMN IF NOT EXISTS external_reference TEXT,
    ADD COLUMN IF NOT EXISTS gateway_mode VARCHAR(20) NOT NULL DEFAULT 'SANDBOX',
    ADD COLUMN IF NOT EXISTS notes TEXT,
    ADD COLUMN IF NOT EXISTS completed_at TIMESTAMPTZ;

CREATE INDEX IF NOT EXISTS idx_withdrawals_ref ON public.withdrawal_transactions(provider_reference);
CREATE INDEX IF NOT EXISTS idx_withdrawals_idempotency ON public.withdrawal_transactions(idempotency_key);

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

INSERT INTO public.ad_campaigns (id, title, description, advertiser_name, placement, action_label, target_url, cpm_mwk, cpc_mwk, budget_mwk, spent_mwk, is_active)
VALUES
    ('camp_airtel_money', 'Airtel Money Instant Cash', 'Dial *211# to send money across Malawi with zero hidden fees', 'Airtel Malawi', 'DISCOVER_BANNER', 'Dial *211#', 'tel:*211#', 950.00, 150.00, 750000.00, 0.00, TRUE),
    ('camp_tnm_mpamba', 'TNM Mpamba Yabwino', 'Fastest mobile payments for music downloads & everyday life', 'TNM Malawi', 'SPONSORED_CARD', 'Dial *200#', 'tel:*200#', 900.00, 140.00, 600000.00, 0.00, TRUE),
    ('camp_zest_pro', 'Zest Creator Pro Suite', 'Monetize your catalogue with Malawian stream royalties & verified badges', 'Zest Media', 'FEED_INLINE', 'Upgrade Now', 'https://zestmediamw.com/pro', 1200.00, 200.00, 1000000.00, 0.00, TRUE),
    ('camp_lake_stars', 'Lake of Stars Festival 2026', 'Tickets live on Zest Media with exclusive early bird VIP discounts', 'Lake of Stars', 'PLAYER_BANNER', 'Get Tickets', 'https://lakeofstars.org', 1100.00, 180.00, 850000.00, 0.00, TRUE)
ON CONFLICT (id) DO NOTHING;

INSERT INTO public.platform_wallet (id, total_revenue_mwk, available_balance_mwk, pending_revenue_mwk, total_withdrawn_mwk, total_impressions, total_clicks)
VALUES ('MAIN_PLATFORM_WALLET', 485000.00, 362500.00, 122500.00, 0.00, 48500, 2410)
ON CONFLICT (id) DO NOTHING;

-- ------------------------------------------------------------------------------
-- 7. STORAGE BUCKETS & SAFE POLICIES
-- ------------------------------------------------------------------------------
INSERT INTO storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
VALUES
    ('music', 'music', TRUE, 104857600, ARRAY['audio/mpeg', 'audio/mp3', 'audio/wav', 'audio/x-wav', 'audio/aac', 'audio/mp4', 'audio/m4a', 'audio/ogg', 'audio/flac']),
    ('artwork', 'artwork', TRUE, 10485760, ARRAY['image/jpeg', 'image/png', 'image/webp']),
    ('artist-profiles', 'artist-profiles', TRUE, 10485760, ARRAY['image/jpeg', 'image/png', 'image/webp']),
    ('private-uploads', 'private-uploads', FALSE, 104857600, ARRAY['audio/mpeg', 'audio/mp3', 'audio/wav', 'audio/x-wav', 'audio/aac', 'audio/mp4', 'audio/m4a', 'audio/ogg', 'audio/flac'])
ON CONFLICT (id) DO UPDATE SET
    file_size_limit = EXCLUDED.file_size_limit,
    allowed_mime_types = EXCLUDED.allowed_mime_types;

DROP POLICY IF EXISTS "Public read music bucket" ON storage.objects;
CREATE POLICY "Public read music bucket" ON storage.objects FOR SELECT USING (bucket_id = 'music');

DROP POLICY IF EXISTS "Public read artwork bucket" ON storage.objects;
CREATE POLICY "Public read artwork bucket" ON storage.objects FOR SELECT USING (bucket_id = 'artwork');

DROP POLICY IF EXISTS "Public read artist-profiles bucket" ON storage.objects;
CREATE POLICY "Public read artist-profiles bucket" ON storage.objects FOR SELECT USING (bucket_id = 'artist-profiles');

DROP POLICY IF EXISTS "Artists read own private uploads or admin reads all" ON storage.objects;
CREATE POLICY "Artists read own private uploads or admin reads all" ON storage.objects FOR SELECT
USING (bucket_id = 'private-uploads' AND ((storage.foldername(name))[1] = auth.uid()::text OR public.is_master_admin()));

DROP POLICY IF EXISTS "Artists upload to own folder in private-uploads, artwork, artist-profiles" ON storage.objects;
CREATE POLICY "Artists upload to own folder in private-uploads, artwork, artist-profiles" ON storage.objects FOR INSERT
WITH CHECK (
    auth.role() = 'authenticated' AND (
        (bucket_id IN ('private-uploads', 'artwork', 'artist-profiles') AND (storage.foldername(name))[1] = auth.uid()::text)
        OR public.is_master_admin()
    )
);

DROP POLICY IF EXISTS "Artists manage own files or admin manages all" ON storage.objects;
CREATE POLICY "Artists manage own files or admin manages all" ON storage.objects FOR UPDATE
USING ((storage.foldername(name))[1] = auth.uid()::text OR public.is_master_admin());

DROP POLICY IF EXISTS "Artists delete own unpublished or admin deletes all" ON storage.objects;
CREATE POLICY "Artists delete own unpublished or admin deletes all" ON storage.objects FOR DELETE
USING (
    (bucket_id IN ('private-uploads', 'artwork', 'artist-profiles') AND (storage.foldername(name))[1] = auth.uid()::text)
    OR public.is_master_admin()
);

-- ------------------------------------------------------------------------------
-- 8. SAFE SIGNUP TRIGGER (FIXES "Database error saving new user" & PROVISIONING)
-- ------------------------------------------------------------------------------
CREATE OR REPLACE FUNCTION public.handle_zest_auth_user()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_email TEXT;
    v_name TEXT;
    v_username TEXT;
    v_avatar TEXT;
    v_role public.app_role;
    v_is_verified BOOLEAN;
BEGIN
    v_email := LOWER(TRIM(COALESCE(NEW.email, '')));
    v_name := COALESCE(
        NULLIF(TRIM(NEW.raw_user_meta_data ->> 'full_name'), ''),
        NULLIF(TRIM(NEW.raw_user_meta_data ->> 'name'), ''),
        NULLIF(SPLIT_PART(v_email, '@', 1), ''),
        'Zest Listener'
    );
    v_username := COALESCE(
        NULLIF(TRIM(NEW.raw_user_meta_data ->> 'username'), ''),
        NULLIF(SPLIT_PART(v_email, '@', 1), ''),
        'zestuser'
    );
    v_avatar := COALESCE(
        NULLIF(NEW.raw_user_meta_data ->> 'avatar_url', ''),
        NULLIF(NEW.raw_user_meta_data ->> 'picture', '')
    );

    IF v_email = 'chigayochisomo29@gmail.com' THEN
        v_role := 'admin'::public.app_role;
        v_is_verified := TRUE;
    ELSIF LOWER(COALESCE(NEW.raw_user_meta_data ->> 'role', 'listener')) = 'artist' THEN
        v_role := 'artist'::public.app_role;
        v_is_verified := FALSE;
    ELSE
        v_role := 'listener'::public.app_role;
        v_is_verified := FALSE;
    END IF;

    -- Guard against stale/orphaned profile rows holding the same email under a deleted auth user ID
    IF v_email <> '' THEN
        DELETE FROM public.profiles p
        WHERE LOWER(p.email) = v_email
          AND p.id <> NEW.id
          AND NOT EXISTS (SELECT 1 FROM auth.users u WHERE u.id = p.id);
    END IF;

    INSERT INTO public.profiles (id, email, full_name, username, role, avatar_url, is_verified)
    VALUES (NEW.id, COALESCE(NEW.email, v_email), v_name, v_username, v_role, v_avatar, v_is_verified)
    ON CONFLICT (id) DO UPDATE SET
        email = EXCLUDED.email,
        full_name = COALESCE(NULLIF(public.profiles.full_name, ''), EXCLUDED.full_name),
        username = COALESCE(NULLIF(public.profiles.username, ''), EXCLUDED.username),
        avatar_url = COALESCE(public.profiles.avatar_url, EXCLUDED.avatar_url),
        updated_at = TIMEZONE('utc'::text, NOW());

    INSERT INTO public.account_settings (user_id)
    VALUES (NEW.id)
    ON CONFLICT (user_id) DO NOTHING;

    IF v_role = 'artist'::public.app_role THEN
        INSERT INTO public.artists (
            id, profile_id, artist_name, bio, avatar_url, verified,
            followers_count, monthly_listeners, primary_genre, top_city
        ) VALUES (
            NEW.id::text, NEW.id, v_name, '', v_avatar, v_is_verified,
            0, 0, 'Afro-Pop', 'Blantyre'
        )
        ON CONFLICT (id) DO UPDATE SET
            profile_id = COALESCE(public.artists.profile_id, EXCLUDED.profile_id),
            artist_name = COALESCE(NULLIF(public.artists.artist_name, ''), EXCLUDED.artist_name);

        INSERT INTO public.artist_wallets (artist_id)
        VALUES (NEW.id::text)
        ON CONFLICT (artist_id) DO NOTHING;

        INSERT INTO public.artist_monetization (artist_id, status, is_monetized)
        VALUES (NEW.id::text, 'NOT_ELIGIBLE', FALSE)
        ON CONFLICT (artist_id) DO NOTHING;
    END IF;

    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS on_auth_user_created_zest ON auth.users;
CREATE TRIGGER on_auth_user_created_zest
AFTER INSERT OR UPDATE OF email_confirmed_at, raw_user_meta_data ON auth.users
FOR EACH ROW
EXECUTE FUNCTION public.handle_zest_auth_user();

-- ------------------------------------------------------------------------------
-- 9. ENABLE RLS & IDEMPOTENT ZERO-TRUST POLICIES ACROSS ALL TABLES
-- ------------------------------------------------------------------------------
ALTER TABLE public.profiles ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.account_settings ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.artists ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.artist_analytics ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.admin_platform_analytics ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.songs ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.upload_jobs ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.liked_songs ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.artist_follows ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.user_playlists ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.playlist_songs ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.user_listening_history ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.song_comments ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.artist_messages ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.artist_wallets ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.payment_methods ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.royalty_transactions ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.withdrawal_requests ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.payout_transactions ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.payment_webhooks ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.artist_monetization ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.monetization_applications ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.monetization_earnings ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.monetization_transactions ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.monetization_audit_log ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.platform_settings ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.paychangu_integration_status ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.paychangu_transactions ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.ad_campaigns ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.ad_event_logs ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.platform_wallet ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.withdrawal_transactions ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.verification_requests ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.admin_approval_logs ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.user_notifications ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.user_reports ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.news_articles ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.brand_sponsorships ENABLE ROW LEVEL SECURITY;

-- Profiles
DROP POLICY IF EXISTS "Admins have full access to all profiles" ON public.profiles;
CREATE POLICY "Admins have full access to all profiles" ON public.profiles FOR ALL USING (public.is_master_admin()) WITH CHECK (public.is_master_admin());
DROP POLICY IF EXISTS "Users can view their own profile" ON public.profiles;
CREATE POLICY "Users can view their own profile" ON public.profiles FOR SELECT USING (auth.uid() = id);
DROP POLICY IF EXISTS "Users can insert their own profile" ON public.profiles;
CREATE POLICY "Users can insert their own profile" ON public.profiles FOR INSERT
WITH CHECK (auth.uid() = id AND (role <> 'admin'::public.app_role OR LOWER(COALESCE(auth.jwt() ->> 'email', '')) = 'chigayochisomo29@gmail.com'));
DROP POLICY IF EXISTS "Users can update their own profile details" ON public.profiles;
CREATE POLICY "Users can update their own profile details" ON public.profiles FOR UPDATE
USING (auth.uid() = id)
WITH CHECK (
    auth.uid() = id
    AND (role = (SELECT p.role FROM public.profiles p WHERE p.id = auth.uid()) OR public.is_master_admin())
    AND (is_verified = (SELECT p.is_verified FROM public.profiles p WHERE p.id = auth.uid()) OR public.is_master_admin())
);

-- Account settings
DROP POLICY IF EXISTS "Admin has full access to settings" ON public.account_settings;
CREATE POLICY "Admin has full access to settings" ON public.account_settings FOR ALL USING (public.is_master_admin()) WITH CHECK (public.is_master_admin());
DROP POLICY IF EXISTS "Users can view and update their own settings only" ON public.account_settings;
CREATE POLICY "Users can view and update their own settings only" ON public.account_settings FOR ALL
USING (user_id = auth.uid())
WITH CHECK (
    user_id = auth.uid()
    AND (ad_free_subscription = COALESCE((SELECT s.ad_free_subscription FROM public.account_settings s WHERE s.user_id = auth.uid()), FALSE) OR public.is_master_admin() OR ad_free_subscription = FALSE)
);

-- Artists & analytics
DROP POLICY IF EXISTS "Admin has full access to artists" ON public.artists;
CREATE POLICY "Admin has full access to artists" ON public.artists FOR ALL USING (public.is_master_admin()) WITH CHECK (public.is_master_admin());
DROP POLICY IF EXISTS "Public can view basic artist profiles for streaming" ON public.artists;
CREATE POLICY "Public can view basic artist profiles for streaming" ON public.artists FOR SELECT USING (true);
DROP POLICY IF EXISTS "Artists can insert own artist record" ON public.artists;
CREATE POLICY "Artists can insert own artist record" ON public.artists FOR INSERT
WITH CHECK (public.is_master_admin() OR (auth.uid() IS NOT NULL AND (profile_id = auth.uid() OR id = auth.uid()::text) AND verified = FALSE));
DROP POLICY IF EXISTS "Artists can only update their own artist details & wallets" ON public.artists;
CREATE POLICY "Artists can only update their own artist details & wallets" ON public.artists FOR UPDATE
USING (profile_id = auth.uid() OR id = auth.uid()::text)
WITH CHECK ((profile_id = auth.uid() OR id = auth.uid()::text) AND (verified = (SELECT a.verified FROM public.artists a WHERE a.id = artists.id) OR public.is_master_admin()));

DROP POLICY IF EXISTS "Admin full access to all artist analytics" ON public.artist_analytics;
CREATE POLICY "Admin full access to all artist analytics" ON public.artist_analytics FOR ALL USING (public.is_master_admin()) WITH CHECK (public.is_master_admin());
DROP POLICY IF EXISTS "Artist can ONLY select their own analytics" ON public.artist_analytics;
CREATE POLICY "Artist can ONLY select their own analytics" ON public.artist_analytics FOR SELECT
USING (EXISTS (SELECT 1 FROM public.artists a WHERE a.id = artist_analytics.artist_id AND (a.profile_id = auth.uid() OR a.id = auth.uid()::text)));
DROP POLICY IF EXISTS "Admin only access to platform analytics" ON public.admin_platform_analytics;
CREATE POLICY "Admin only access to platform analytics" ON public.admin_platform_analytics FOR ALL USING (public.is_master_admin()) WITH CHECK (public.is_master_admin());

-- Songs & upload jobs
DROP POLICY IF EXISTS "Public can view published approved songs" ON public.songs;
CREATE POLICY "Public can view published approved songs" ON public.songs FOR SELECT USING (approval_status = 'APPROVED' AND publication_status = 'PUBLISHED');
DROP POLICY IF EXISTS "Artists can manage own songs" ON public.songs;
CREATE POLICY "Artists can manage own songs" ON public.songs FOR ALL USING (auth.uid()::text = artist_id) WITH CHECK (auth.uid()::text = artist_id);
DROP POLICY IF EXISTS "Master admin can manage all songs" ON public.songs;
CREATE POLICY "Master admin can manage all songs" ON public.songs FOR ALL USING (public.is_master_admin()) WITH CHECK (public.is_master_admin());
DROP POLICY IF EXISTS "Artists manage own upload jobs" ON public.upload_jobs;
CREATE POLICY "Artists manage own upload jobs" ON public.upload_jobs FOR ALL USING (auth.uid()::text = artist_id OR public.is_master_admin()) WITH CHECK (auth.uid()::text = artist_id OR public.is_master_admin());

-- Listener library, comments, follows, history
DROP POLICY IF EXISTS "Users manage their own liked songs" ON public.liked_songs;
CREATE POLICY "Users manage their own liked songs" ON public.liked_songs FOR ALL USING (auth.uid() = user_id) WITH CHECK (auth.uid() = user_id);
DROP POLICY IF EXISTS "Anyone can view artist follows" ON public.artist_follows;
CREATE POLICY "Anyone can view artist follows" ON public.artist_follows FOR SELECT USING (true);
DROP POLICY IF EXISTS "Users manage their own follows" ON public.artist_follows;
CREATE POLICY "Users manage their own follows" ON public.artist_follows FOR ALL USING (auth.uid()::text = user_id::text) WITH CHECK (auth.uid()::text = user_id::text);
DROP POLICY IF EXISTS "Users manage their own playlists" ON public.user_playlists;
CREATE POLICY "Users manage their own playlists" ON public.user_playlists FOR ALL USING (auth.uid() = user_id) WITH CHECK (auth.uid() = user_id);
DROP POLICY IF EXISTS "Users manage songs in own playlists" ON public.playlist_songs;
CREATE POLICY "Users manage songs in own playlists" ON public.playlist_songs FOR ALL
USING (public.is_master_admin() OR EXISTS (SELECT 1 FROM public.user_playlists p WHERE p.id = playlist_songs.playlist_id AND p.user_id = auth.uid()))
WITH CHECK (public.is_master_admin() OR EXISTS (SELECT 1 FROM public.user_playlists p WHERE p.id = playlist_songs.playlist_id AND p.user_id = auth.uid()));
DROP POLICY IF EXISTS "Users manage own listening history" ON public.user_listening_history;
CREATE POLICY "Users manage own listening history" ON public.user_listening_history FOR ALL USING (auth.uid() = user_id OR public.is_master_admin()) WITH CHECK (auth.uid() = user_id OR public.is_master_admin());
DROP POLICY IF EXISTS "Public read song comments" ON public.song_comments;
CREATE POLICY "Public read song comments" ON public.song_comments FOR SELECT USING (true);
DROP POLICY IF EXISTS "Authenticated users insert own comments" ON public.song_comments;
CREATE POLICY "Authenticated users insert own comments" ON public.song_comments FOR INSERT WITH CHECK (auth.uid() IS NOT NULL AND auth.uid()::text = user_id);
DROP POLICY IF EXISTS "Users delete own comments or admin deletes" ON public.song_comments;
CREATE POLICY "Users delete own comments or admin deletes" ON public.song_comments FOR DELETE USING (auth.uid()::text = user_id OR public.is_master_admin());

-- Artist messages
DROP POLICY IF EXISTS "Admin has full access to all artist messages" ON public.artist_messages;
CREATE POLICY "Admin has full access to all artist messages" ON public.artist_messages FOR ALL USING (public.is_master_admin()) WITH CHECK (public.is_master_admin());
DROP POLICY IF EXISTS "Artists can only view their own private messages" ON public.artist_messages;
CREATE POLICY "Artists can only view their own private messages" ON public.artist_messages FOR SELECT
USING (auth.uid()::text = artist_id OR EXISTS (SELECT 1 FROM public.artists a WHERE a.id = artist_messages.artist_id AND a.profile_id = auth.uid()));
DROP POLICY IF EXISTS "Artists can only update their own messages" ON public.artist_messages;
CREATE POLICY "Artists can only update their own messages" ON public.artist_messages FOR UPDATE
USING (auth.uid()::text = artist_id OR EXISTS (SELECT 1 FROM public.artists a WHERE a.id = artist_messages.artist_id AND a.profile_id = auth.uid()))
WITH CHECK (auth.uid()::text = artist_id OR EXISTS (SELECT 1 FROM public.artists a WHERE a.id = artist_messages.artist_id AND a.profile_id = auth.uid()));

-- Wallets & Payouts
DROP POLICY IF EXISTS "Artists can view own wallet" ON public.artist_wallets;
CREATE POLICY "Artists can view own wallet" ON public.artist_wallets FOR SELECT USING (auth.uid()::text = artist_id OR public.is_master_admin());
DROP POLICY IF EXISTS "Admin can update wallets" ON public.artist_wallets;
CREATE POLICY "Admin can update wallets" ON public.artist_wallets FOR ALL USING (public.is_master_admin()) WITH CHECK (public.is_master_admin());
DROP POLICY IF EXISTS "Artists manage own payment methods" ON public.payment_methods;
CREATE POLICY "Artists manage own payment methods" ON public.payment_methods FOR ALL USING (auth.uid()::text = artist_id OR public.is_master_admin()) WITH CHECK (auth.uid()::text = artist_id OR public.is_master_admin());
DROP POLICY IF EXISTS "Artists view own royalty transactions" ON public.royalty_transactions;
CREATE POLICY "Artists view own royalty transactions" ON public.royalty_transactions FOR SELECT USING (auth.uid()::text = artist_id OR public.is_master_admin());
DROP POLICY IF EXISTS "Artists view and create own withdrawal requests" ON public.withdrawal_requests;
CREATE POLICY "Artists view and create own withdrawal requests" ON public.withdrawal_requests FOR SELECT USING (auth.uid()::text = artist_id OR public.is_master_admin());
DROP POLICY IF EXISTS "Artists can insert withdrawal request" ON public.withdrawal_requests;
CREATE POLICY "Artists can insert withdrawal request" ON public.withdrawal_requests FOR INSERT WITH CHECK (auth.uid()::text = artist_id);
DROP POLICY IF EXISTS "Admin can manage all withdrawal requests" ON public.withdrawal_requests;
CREATE POLICY "Admin can manage all withdrawal requests" ON public.withdrawal_requests FOR UPDATE USING (public.is_master_admin());
DROP POLICY IF EXISTS "Admin only payout transactions" ON public.payout_transactions;
CREATE POLICY "Admin only payout transactions" ON public.payout_transactions FOR ALL USING (public.is_master_admin()) WITH CHECK (public.is_master_admin());
DROP POLICY IF EXISTS "Admin and service role webhooks" ON public.payment_webhooks;
CREATE POLICY "Admin and service role webhooks" ON public.payment_webhooks FOR ALL USING (public.is_master_admin()) WITH CHECK (public.is_master_admin());

-- Monetization
DROP POLICY IF EXISTS artist_view_own_monetization ON public.artist_monetization;
CREATE POLICY artist_view_own_monetization ON public.artist_monetization FOR SELECT USING (auth.uid()::text = artist_id);
DROP POLICY IF EXISTS artist_view_own_applications ON public.monetization_applications;
CREATE POLICY artist_view_own_applications ON public.monetization_applications FOR SELECT USING (auth.uid()::text = artist_id);
DROP POLICY IF EXISTS artist_insert_own_application ON public.monetization_applications;
CREATE POLICY artist_insert_own_application ON public.monetization_applications FOR INSERT WITH CHECK (auth.uid()::text = artist_id AND followers_count >= 20000 AND total_listeners >= 800000);
DROP POLICY IF EXISTS artist_view_own_earnings ON public.monetization_earnings;
CREATE POLICY artist_view_own_earnings ON public.monetization_earnings FOR SELECT USING (auth.uid()::text = artist_id);
DROP POLICY IF EXISTS artist_view_own_transactions ON public.monetization_transactions;
CREATE POLICY artist_view_own_transactions ON public.monetization_transactions FOR SELECT USING (auth.uid()::text = artist_id);
DROP POLICY IF EXISTS admin_manage_all_monetization ON public.artist_monetization;
CREATE POLICY admin_manage_all_monetization ON public.artist_monetization FOR ALL USING (public.is_master_admin()) WITH CHECK (public.is_master_admin());
DROP POLICY IF EXISTS admin_manage_all_applications ON public.monetization_applications;
CREATE POLICY admin_manage_all_applications ON public.monetization_applications FOR ALL USING (public.is_master_admin()) WITH CHECK (public.is_master_admin());
DROP POLICY IF EXISTS admin_manage_all_earnings ON public.monetization_earnings;
CREATE POLICY admin_manage_all_earnings ON public.monetization_earnings FOR ALL USING (public.is_master_admin()) WITH CHECK (public.is_master_admin());
DROP POLICY IF EXISTS admin_manage_all_transactions ON public.monetization_transactions;
CREATE POLICY admin_manage_all_transactions ON public.monetization_transactions FOR ALL USING (public.is_master_admin()) WITH CHECK (public.is_master_admin());
DROP POLICY IF EXISTS admin_manage_all_audit_logs ON public.monetization_audit_log;
CREATE POLICY admin_manage_all_audit_logs ON public.monetization_audit_log FOR ALL USING (public.is_master_admin()) WITH CHECK (public.is_master_admin());

-- Platform settings, PayChangu, Ads, Platform wallet, Verification, News
DROP POLICY IF EXISTS "Public read safe platform settings" ON public.platform_settings;
CREATE POLICY "Public read safe platform settings" ON public.platform_settings FOR SELECT USING (true);
DROP POLICY IF EXISTS "Admin update platform settings" ON public.platform_settings;
CREATE POLICY "Admin update platform settings" ON public.platform_settings FOR ALL USING (public.is_master_admin()) WITH CHECK (public.is_master_admin());
DROP POLICY IF EXISTS "Admin view and update paychangu status" ON public.paychangu_integration_status;
CREATE POLICY "Admin view and update paychangu status" ON public.paychangu_integration_status FOR ALL USING (public.is_master_admin()) WITH CHECK (public.is_master_admin());
DROP POLICY IF EXISTS "Users read own paychangu transactions" ON public.paychangu_transactions;
CREATE POLICY "Users read own paychangu transactions" ON public.paychangu_transactions FOR SELECT USING (auth.uid() = user_id OR public.is_master_admin());
DROP POLICY IF EXISTS "Admin and service role manage paychangu transactions" ON public.paychangu_transactions;
CREATE POLICY "Admin and service role manage paychangu transactions" ON public.paychangu_transactions FOR ALL USING (public.is_master_admin()) WITH CHECK (public.is_master_admin());

DROP POLICY IF EXISTS "Public can view active campaigns" ON public.ad_campaigns;
CREATE POLICY "Public can view active campaigns" ON public.ad_campaigns FOR SELECT USING (is_active = TRUE);
DROP POLICY IF EXISTS "Master admin can manage campaigns" ON public.ad_campaigns;
CREATE POLICY "Master admin can manage campaigns" ON public.ad_campaigns FOR ALL USING (public.is_master_admin()) WITH CHECK (public.is_master_admin());
DROP POLICY IF EXISTS "Master admin can view ad logs" ON public.ad_event_logs;
CREATE POLICY "Master admin can view ad logs" ON public.ad_event_logs FOR SELECT USING (public.is_master_admin());
DROP POLICY IF EXISTS "System can insert ad logs" ON public.ad_event_logs;
CREATE POLICY "System can insert ad logs" ON public.ad_event_logs FOR INSERT WITH CHECK (TRUE);

DROP POLICY IF EXISTS "Master admin can view and update platform wallet" ON public.platform_wallet;
CREATE POLICY "Master admin can view and update platform wallet" ON public.platform_wallet FOR ALL USING (public.is_master_admin()) WITH CHECK (public.is_master_admin());
DROP POLICY IF EXISTS "Master admin can manage withdrawals" ON public.withdrawal_transactions;
CREATE POLICY "Master admin can manage withdrawals" ON public.withdrawal_transactions FOR ALL USING (public.is_master_admin()) WITH CHECK (public.is_master_admin());

DROP POLICY IF EXISTS "Users view own verification requests" ON public.verification_requests;
CREATE POLICY "Users view own verification requests" ON public.verification_requests FOR SELECT USING (auth.uid()::text = user_id OR public.is_master_admin());
DROP POLICY IF EXISTS "Users submit own verification requests" ON public.verification_requests;
CREATE POLICY "Users submit own verification requests" ON public.verification_requests FOR INSERT WITH CHECK (auth.uid()::text = user_id AND status = 'PENDING' AND reviewed_by_admin_id IS NULL);
DROP POLICY IF EXISTS "Admin manages all verification requests" ON public.verification_requests;
CREATE POLICY "Admin manages all verification requests" ON public.verification_requests FOR ALL USING (public.is_master_admin()) WITH CHECK (public.is_master_admin());

DROP POLICY IF EXISTS "Admin full access to approval logs" ON public.admin_approval_logs;
CREATE POLICY "Admin full access to approval logs" ON public.admin_approval_logs FOR ALL USING (public.is_master_admin()) WITH CHECK (public.is_master_admin());
DROP POLICY IF EXISTS "Users view own approval logs" ON public.admin_approval_logs;
CREATE POLICY "Users view own approval logs" ON public.admin_approval_logs FOR SELECT USING (auth.uid()::text = target_user_id);

DROP POLICY IF EXISTS "Users read own notifications" ON public.user_notifications;
CREATE POLICY "Users read own notifications" ON public.user_notifications FOR SELECT USING (auth.uid()::text = user_id OR public.is_master_admin());
DROP POLICY IF EXISTS "Users mark own notifications read" ON public.user_notifications;
CREATE POLICY "Users mark own notifications read" ON public.user_notifications FOR UPDATE USING (auth.uid()::text = user_id) WITH CHECK (auth.uid()::text = user_id);
DROP POLICY IF EXISTS "Admin manages all notifications" ON public.user_notifications;
CREATE POLICY "Admin manages all notifications" ON public.user_notifications FOR ALL USING (public.is_master_admin()) WITH CHECK (public.is_master_admin());

DROP POLICY IF EXISTS "Users submit and read own reports" ON public.user_reports;
CREATE POLICY "Users submit and read own reports" ON public.user_reports FOR SELECT USING (auth.uid()::text = user_id OR public.is_master_admin());
DROP POLICY IF EXISTS "Users insert own reports" ON public.user_reports;
CREATE POLICY "Users insert own reports" ON public.user_reports FOR INSERT WITH CHECK (auth.uid() IS NOT NULL AND auth.uid()::text = user_id AND is_resolved = FALSE);
DROP POLICY IF EXISTS "Admin manages all reports" ON public.user_reports;
CREATE POLICY "Admin manages all reports" ON public.user_reports FOR ALL USING (public.is_master_admin()) WITH CHECK (public.is_master_admin());

DROP POLICY IF EXISTS "Public view news articles" ON public.news_articles;
CREATE POLICY "Public view news articles" ON public.news_articles FOR SELECT USING (TRUE);
DROP POLICY IF EXISTS "Admin manage news articles" ON public.news_articles;
CREATE POLICY "Admin manage news articles" ON public.news_articles FOR ALL USING (public.is_master_admin()) WITH CHECK (public.is_master_admin());

DROP POLICY IF EXISTS "Admin manage brand sponsorships" ON public.brand_sponsorships;
CREATE POLICY "Admin manage brand sponsorships" ON public.brand_sponsorships FOR ALL USING (public.is_master_admin()) WITH CHECK (public.is_master_admin());

-- ------------------------------------------------------------------------------
-- 10. SECURE RPCs (PLAY COUNT, REVIEWS, MONETIZATION, WITHDRAWALS)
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
        RETURN jsonb_build_object('success', FALSE, 'error', 'Song not found or not published');
    END IF;

    IF auth.uid() IS NOT NULL THEN
        INSERT INTO public.user_listening_history (id, user_id, song_id)
        VALUES ('lh_' || substr(md5(random()::text || clock_timestamp()::text), 1, 16), auth.uid(), p_song_id);
    END IF;

    RETURN jsonb_build_object('success', TRUE, 'song_id', p_song_id, 'plays_count', v_plays);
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

    RETURN jsonb_build_object('success', TRUE, 'request_id', p_request_id, 'decision', v_clean_decision, 'reviewed_at', NOW());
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

    RETURN jsonb_build_object('success', TRUE, 'song_id', p_song_id, 'decision', v_clean_decision);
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
        v_app.artist_id, v_clean_decision, (v_clean_decision = 'APPROVED'),
        v_app.followers_count, v_app.total_listeners,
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

    RETURN jsonb_build_object('success', TRUE, 'application_id', p_app_id, 'decision', v_clean_decision);
END;
$$;

CREATE OR REPLACE FUNCTION public.submit_monetization_application(
    p_artist_id TEXT,
    p_artist_name TEXT,
    p_artist_email TEXT,
    p_phone TEXT,
    p_provider TEXT,
    p_national_id TEXT DEFAULT NULL,
    p_notes TEXT DEFAULT NULL
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_followers INT;
    v_listeners BIGINT;
    v_existing_pending INT;
    v_app_id TEXT;
BEGIN
    SELECT followers_count, monthly_listeners INTO v_followers, v_listeners
    FROM public.artists
    WHERE id = p_artist_id;

    IF v_followers IS NULL THEN
        RAISE EXCEPTION 'Artist record not found.';
    END IF;

    IF v_followers < 20000 OR v_listeners < 800000 THEN
        RAISE EXCEPTION 'Ineligible: Minimum 20,000 followers and 800,000 listeners required. (Current: % followers, % listeners)', v_followers, v_listeners;
    END IF;

    SELECT COUNT(*) INTO v_existing_pending
    FROM public.monetization_applications
    WHERE artist_id = p_artist_id AND status = 'PENDING_REVIEW';

    IF v_existing_pending > 0 THEN
        RAISE EXCEPTION 'A monetization application for this artist is already pending administrative review.';
    END IF;

    v_app_id := 'mon_app_' || substr(md5(random()::text || clock_timestamp()::text), 1, 16);

    INSERT INTO public.monetization_applications (
        id, artist_id, artist_name, artist_email, followers_count, total_listeners,
        contact_phone, mobile_money_provider, national_id_or_passport, statement_note, status
    ) VALUES (
        v_app_id, p_artist_id, p_artist_name, p_artist_email, v_followers, v_listeners,
        p_phone, p_provider, p_national_id, p_notes, 'PENDING_REVIEW'
    );

    INSERT INTO public.artist_monetization (
        artist_id, status, is_monetized, followers_at_evaluation, listeners_at_evaluation, updated_at
    ) VALUES (
        p_artist_id, 'PENDING_REVIEW', FALSE, v_followers, v_listeners, NOW()
    ) ON CONFLICT (artist_id) DO UPDATE SET
        status = 'PENDING_REVIEW',
        followers_at_evaluation = v_followers,
        listeners_at_evaluation = v_listeners,
        updated_at = NOW();

    INSERT INTO public.monetization_audit_log (
        id, application_id, artist_id, action_type, performed_by, notes
    ) VALUES (
        'audit_' || substr(md5(random()::text), 1, 12),
        v_app_id, p_artist_id, 'APPLICATION_SUBMITTED', p_artist_email,
        'Applied with ' || v_followers || ' followers and ' || v_listeners || ' listeners'
    );

    RETURN jsonb_build_object(
        'success', TRUE,
        'application_id', v_app_id,
        'status', 'PENDING_REVIEW',
        'message', 'Monetization application submitted successfully for administrator review.'
    );
END;
$$;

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
        RETURN jsonb_build_object('success', FALSE, 'error', 'Duplicate withdrawal request detected');
    END IF;

    INSERT INTO public.artist_wallets (artist_id)
    VALUES (p_artist_id)
    ON CONFLICT (artist_id) DO NOTHING;

    SELECT * INTO v_wallet FROM public.artist_wallets WHERE artist_id = p_artist_id FOR UPDATE;
    IF v_wallet.is_frozen THEN
        RETURN jsonb_build_object('success', FALSE, 'error', 'Wallet is temporarily frozen by administration');
    END IF;

    IF v_wallet.available_balance < p_amount THEN
        RETURN jsonb_build_object('success', FALSE, 'error', 'Insufficient available balance');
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
        'success', TRUE,
        'withdrawal_id', v_req_id,
        'reference_id', v_ref_id,
        'amount', p_amount,
        'status', 'PENDING'
    );
END;
$$;
