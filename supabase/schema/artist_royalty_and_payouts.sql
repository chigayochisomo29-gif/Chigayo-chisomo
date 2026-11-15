-- ====================================================================
-- ZEST MEDIA MALAWI: ARTIST ROYALTY & MOBILE MONEY PAYOUT ENGINE
-- AIRTEL MONEY & TNM MPAMBA AUTOMATED SETTLEMENT ARCHITECTURE
-- ====================================================================

-- 1. ARTIST WALLETS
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

-- 2. VERIFIED PAYMENT METHODS (AIRTEL MONEY & TNM MPAMBA)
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

-- 3. ROYALTY CALCULATION TRANSACTIONS (STREAM-TO-EARNING RECORD)
CREATE TABLE IF NOT EXISTS public.royalty_transactions (
    id TEXT PRIMARY KEY,
    artist_id TEXT NOT NULL REFERENCES public.artist_wallets(artist_id) ON DELETE CASCADE,
    song_id TEXT NOT NULL,
    song_title TEXT NOT NULL,
    stream_count BIGINT NOT NULL CHECK (stream_count > 0),
    rate_per_stream NUMERIC(8, 4) NOT NULL DEFAULT 3.5000, -- Default MWK 3.50 / valid stream
    gross_amount NUMERIC(12, 2) NOT NULL,
    platform_fee NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    net_royalty NUMERIC(12, 2) NOT NULL,
    period_label VARCHAR(60) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'CREDITED' CHECK (status IN ('PENDING_AUDIT', 'CREDITED', 'HELD')),
    created_at TIMESTAMPTZ DEFAULT NOW()
);

-- 4. WITHDRAWAL REQUESTS
CREATE TABLE IF NOT EXISTS public.withdrawal_requests (
    id TEXT PRIMARY KEY,
    artist_id TEXT NOT NULL REFERENCES public.artist_wallets(artist_id) ON DELETE RESTRICT,
    amount NUMERIC(12, 2) NOT NULL CHECK (amount >= 2000.00), -- Minimum withdrawal MK 2,000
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

-- 5. AUTOMATED PAYOUT TRANSACTIONS (EXTERNAL GATEWAY CALLS)
CREATE TABLE IF NOT EXISTS public.payout_transactions (
    id TEXT PRIMARY KEY,
    withdrawal_id TEXT NOT NULL REFERENCES public.withdrawal_requests(id) ON DELETE RESTRICT,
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

-- 6. PAYMENT WEBHOOKS (IDEMPOTENT EVENT INGESTION)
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

-- ====================================================================
-- ROW LEVEL SECURITY (RLS) POLICIES
-- ====================================================================

ALTER TABLE public.artist_wallets ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.payment_methods ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.royalty_transactions ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.withdrawal_requests ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.payout_transactions ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.payment_webhooks ENABLE ROW LEVEL SECURITY;

-- Helper to check if caller is the master admin (chigayochisomo29@gmail.com)
CREATE OR REPLACE FUNCTION public.is_master_admin()
RETURNS BOOLEAN AS $$
BEGIN
    RETURN (
        LOWER(COALESCE(auth.jwt() ->> 'email', '')) = 'chigayochisomo29@gmail.com'
        OR auth.role() = 'service_role'
        OR EXISTS (
            SELECT 1 FROM public.profiles p
            WHERE p.id = auth.uid() AND p.role = 'admin'::public.app_role
        )
    );
END;
$$ LANGUAGE plpgsql SECURITY DEFINER SET search_path = public;

-- ARTIST WALLETS POLICIES:
-- Artists can only read their own wallet.
-- Artists CANNOT update balances directly (only system Edge Functions / admin can).
CREATE POLICY "Artists can view own wallet"
ON public.artist_wallets FOR SELECT
USING (auth.uid()::text = artist_id OR public.is_master_admin());

CREATE POLICY "Admin can update wallets"
ON public.artist_wallets FOR ALL
USING (public.is_master_admin());

-- PAYMENT METHODS POLICIES:
CREATE POLICY "Artists manage own payment methods"
ON public.payment_methods FOR ALL
USING (auth.uid()::text = artist_id OR public.is_master_admin());

-- ROYALTY TRANSACTIONS:
CREATE POLICY "Artists view own royalty transactions"
ON public.royalty_transactions FOR SELECT
USING (auth.uid()::text = artist_id OR public.is_master_admin());

-- WITHDRAWAL REQUESTS:
CREATE POLICY "Artists view and create own withdrawal requests"
ON public.withdrawal_requests FOR SELECT
USING (auth.uid()::text = artist_id OR public.is_master_admin());

CREATE POLICY "Artists can insert withdrawal request"
ON public.withdrawal_requests FOR INSERT
WITH CHECK (auth.uid()::text = artist_id);

CREATE POLICY "Admin can manage all withdrawal requests"
ON public.withdrawal_requests FOR UPDATE
USING (public.is_master_admin());

-- PAYOUT TRANSACTIONS:
CREATE POLICY "Admin only payout transactions"
ON public.payout_transactions FOR ALL
USING (public.is_master_admin());

-- WEBHOOKS:
CREATE POLICY "Admin and service role webhooks"
ON public.payment_webhooks FOR ALL
USING (public.is_master_admin());

-- ====================================================================
-- STORED PROCEDURES / SECURE WALLET TRANSACTIONS
-- ====================================================================

-- Atomic withdrawal submission: holds amount in pending_balance
CREATE OR REPLACE FUNCTION public.request_artist_withdrawal(
    p_artist_id TEXT,
    p_amount NUMERIC,
    p_payment_method VARCHAR,
    p_phone_number VARCHAR,
    p_account_name VARCHAR,
    p_idempotency_key VARCHAR
)
RETURNS JSONB AS $$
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
    -- 1. Check idempotency
    IF EXISTS (SELECT 1 FROM public.withdrawal_requests WHERE idempotency_key = p_idempotency_key) THEN
        RETURN jsonb_build_object('success', false, 'error', 'Duplicate withdrawal request detected');
    END IF;

    -- 2. Validate wallet and lock row for update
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

    -- 3. Deduct from available and move to pending
    UPDATE public.artist_wallets
    SET available_balance = available_balance - p_amount,
        pending_balance = pending_balance + p_amount,
        updated_at = NOW()
    WHERE artist_id = p_artist_id;

    -- 4. Create withdrawal request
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
$$ LANGUAGE plpgsql SECURITY DEFINER;
