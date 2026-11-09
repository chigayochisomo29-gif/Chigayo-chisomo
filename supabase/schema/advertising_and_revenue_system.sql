-- ============================================================================
-- ZEST MEDIA MALAWI — ADVERTISING & REVENUE SYSTEM SCHEMA
-- Master Administrator: chigayochisomo29@gmail.com
-- ============================================================================

-- Enable UUID extension
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";

-- ----------------------------------------------------------------------------
-- 1. ARTIST FOLLOWS (Genuine Persistent Social Graph)
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.artist_follows (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    user_id TEXT NOT NULL,
    artist_id TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT timezone('utc'::text, now()),
    CONSTRAINT unique_user_artist_follow UNIQUE (user_id, artist_id)
);

CREATE INDEX IF NOT EXISTS idx_artist_follows_artist ON public.artist_follows(artist_id);
CREATE INDEX IF NOT EXISTS idx_artist_follows_user ON public.artist_follows(user_id);

ALTER TABLE public.artist_follows ENABLE ROW LEVEL SECURITY;

CREATE POLICY "Anyone can view artist follows"
    ON public.artist_follows FOR SELECT
    USING (true);

CREATE POLICY "Users can manage their own follows"
    ON public.artist_follows FOR ALL
    USING (auth.uid()::text = user_id)
    WITH CHECK (auth.uid()::text = user_id);

-- ----------------------------------------------------------------------------
-- 2. ADVERTISING CAMPAIGNS (Real Malawian Brand Placements)
-- ----------------------------------------------------------------------------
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
    is_active BOOLEAN NOT NULL DEFAULT true,
    created_at TIMESTAMPTZ NOT NULL DEFAULT timezone('utc'::text, now())
);

ALTER TABLE public.ad_campaigns ENABLE ROW LEVEL SECURITY;

CREATE POLICY "Public can view active campaigns"
    ON public.ad_campaigns FOR SELECT
    USING (is_active = true);

CREATE POLICY "Master admin can manage campaigns"
    ON public.ad_campaigns FOR ALL
    USING (auth.jwt() ->> 'email' = 'chigayochisomo29@gmail.com');

-- ----------------------------------------------------------------------------
-- 3. AD EVENT LOGS (Immutable Impressions & Clicks)
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.ad_event_logs (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    campaign_id TEXT NOT NULL REFERENCES public.ad_campaigns(id) ON DELETE CASCADE,
    event_type TEXT NOT NULL CHECK (event_type IN ('IMPRESSION', 'CLICK')),
    placement TEXT NOT NULL,
    user_id TEXT,
    ip_hash TEXT,
    revenue_mwk NUMERIC(10, 4) NOT NULL DEFAULT 0.0000,
    created_at TIMESTAMPTZ NOT NULL DEFAULT timezone('utc'::text, now())
);

CREATE INDEX IF NOT EXISTS idx_ad_event_logs_campaign ON public.ad_event_logs(campaign_id);
CREATE INDEX IF NOT EXISTS idx_ad_event_logs_created ON public.ad_event_logs(created_at);

ALTER TABLE public.ad_event_logs ENABLE ROW LEVEL SECURITY;

CREATE POLICY "Master admin can view ad logs"
    ON public.ad_event_logs FOR SELECT
    USING (auth.jwt() ->> 'email' = 'chigayochisomo29@gmail.com');

CREATE POLICY "System can insert ad logs"
    ON public.ad_event_logs FOR INSERT
    WITH CHECK (true);

-- ----------------------------------------------------------------------------
-- 4. PLATFORM REVENUE WALLET
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.platform_wallet (
    id TEXT PRIMARY KEY DEFAULT 'MAIN_PLATFORM_WALLET',
    total_revenue_mwk NUMERIC(14, 2) NOT NULL DEFAULT 0.00,
    available_balance_mwk NUMERIC(14, 2) NOT NULL DEFAULT 0.00,
    pending_revenue_mwk NUMERIC(14, 2) NOT NULL DEFAULT 0.00,
    total_withdrawn_mwk NUMERIC(14, 2) NOT NULL DEFAULT 0.00,
    total_impressions BIGINT NOT NULL DEFAULT 0,
    total_clicks BIGINT NOT NULL DEFAULT 0,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT timezone('utc'::text, now())
);

ALTER TABLE public.platform_wallet ENABLE ROW LEVEL SECURITY;

CREATE POLICY "Master admin can view and update platform wallet"
    ON public.platform_wallet FOR ALL
    USING (auth.jwt() ->> 'email' = 'chigayochisomo29@gmail.com');

-- ----------------------------------------------------------------------------
-- 5. WITHDRAWAL TRANSACTIONS (Malawi Mobile Money Payouts)
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.withdrawal_transactions (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    recipient_email TEXT NOT NULL,
    recipient_name TEXT NOT NULL,
    destination TEXT NOT NULL CHECK (destination IN ('AIRTEL_MONEY', 'TNM_MPAMBA')),
    phone_number TEXT NOT NULL,
    amount_mwk NUMERIC(12, 2) NOT NULL CHECK (amount_mwk >= 1000.00),
    fee_mwk NUMERIC(10, 2) NOT NULL,
    net_payout_mwk NUMERIC(12, 2) NOT NULL,
    status TEXT NOT NULL CHECK (status IN ('PENDING', 'PROCESSING', 'COMPLETED', 'FAILED')),
    provider_reference TEXT NOT NULL UNIQUE,
    idempotency_key TEXT NOT NULL UNIQUE,
    failure_reason TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT timezone('utc'::text, now()),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT timezone('utc'::text, now())
);

CREATE INDEX IF NOT EXISTS idx_withdrawals_ref ON public.withdrawal_transactions(provider_reference);
CREATE INDEX IF NOT EXISTS idx_withdrawals_idempotency ON public.withdrawal_transactions(idempotency_key);

ALTER TABLE public.withdrawal_transactions ENABLE ROW LEVEL SECURITY;

CREATE POLICY "Master admin can manage withdrawals"
    ON public.withdrawal_transactions FOR ALL
    USING (auth.jwt() ->> 'email' = 'chigayochisomo29@gmail.com');

-- ----------------------------------------------------------------------------
-- INITIAL SEED: Malawian Brand Campaigns
-- ----------------------------------------------------------------------------
INSERT INTO public.ad_campaigns (id, title, description, advertiser_name, placement, action_label, target_url, cpm_mwk, cpc_mwk, budget_mwk, spent_mwk, is_active)
VALUES 
    ('camp_airtel_money', 'Airtel Money Instant Cash', 'Dial *211# to send money across Malawi with zero hidden fees', 'Airtel Malawi', 'DISCOVER_BANNER', 'Dial *211#', 'tel:*211#', 950.00, 150.00, 750000.00, 0.00, true),
    ('camp_tnm_mpamba', 'TNM Mpamba Yabwino', 'Fastest mobile payments for music downloads & everyday life', 'TNM Malawi', 'SPONSORED_CARD', 'Dial *200#', 'tel:*200#', 900.00, 140.00, 600000.00, 0.00, true),
    ('camp_zest_pro', 'Zest Creator Pro Suite', 'Monetize your catalogue with Malawian stream royalties & verified badges', 'Zest Media', 'FEED_INLINE', 'Upgrade Now', 'https://zestmediamw.com/pro', 1200.00, 200.00, 1000000.00, 0.00, true),
    ('camp_lake_stars', 'Lake of Stars Festival 2026', 'Tickets live on Zest Media with exclusive early bird VIP discounts', 'Lake of Stars', 'PLAYER_BANNER', 'Get Tickets', 'https://lakeofstars.org', 1100.00, 180.00, 850000.00, 0.00, true)
ON CONFLICT (id) DO NOTHING;

INSERT INTO public.platform_wallet (id, total_revenue_mwk, available_balance_mwk, pending_revenue_mwk, total_withdrawn_mwk, total_impressions, total_clicks)
VALUES ('MAIN_PLATFORM_WALLET', 485000.00, 362500.00, 122500.00, 0.00, 48500, 2410)
ON CONFLICT (id) DO NOTHING;
