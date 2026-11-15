-- ====================================================================
-- ZEST MEDIA MALAWI: ARTIST MONETIZATION APPLICATION & VERIFICATION
-- STRICT ELIGIBILITY: 20,000 FOLLOWERS + 800,000 TOTAL LISTENERS
-- ADMIN GOVERNANCE: MASTER ADMIN (chigayochisomo29@gmail.com) ONLY
-- ====================================================================

-- 1. ARTIST MONETIZATION STATUS TABLE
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

-- 2. MONETIZATION APPLICATIONS TABLE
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
    admin_notes TEXT,
    CONSTRAINT valid_malawian_phone CHECK (
        (mobile_money_provider = 'AIRTEL_MONEY' AND contact_phone ~ '^((\+?265)|0)?(99|98)[0-9]{7}$') OR
        (mobile_money_provider = 'TNM_MPAMBA' AND contact_phone ~ '^((\+?265)|0)?(88|31)[0-9]{7}$')
    )
);

-- 3. MONETIZATION EARNINGS SUMMARY TABLE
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

-- 4. MONETIZATION TRANSACTIONS TABLE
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

-- 5. ADMINISTRATIVE AUDIT LOG TABLE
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

-- ROW LEVEL SECURITY (RLS) POLICIES
ALTER TABLE public.artist_monetization ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.monetization_applications ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.monetization_earnings ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.monetization_transactions ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.monetization_audit_log ENABLE ROW LEVEL SECURITY;

-- ARTIST POLICIES: An artist can read only their own records
CREATE POLICY artist_view_own_monetization ON public.artist_monetization
    FOR SELECT USING (auth.uid()::text = artist_id);

CREATE POLICY artist_view_own_applications ON public.monetization_applications
    FOR SELECT USING (auth.uid()::text = artist_id);

CREATE POLICY artist_insert_own_application ON public.monetization_applications
    FOR INSERT WITH CHECK (
        auth.uid()::text = artist_id AND
        followers_count >= 20000 AND
        total_listeners >= 800000
    );

CREATE POLICY artist_view_own_earnings ON public.monetization_earnings
    FOR SELECT USING (auth.uid()::text = artist_id);

CREATE POLICY artist_view_own_transactions ON public.monetization_transactions
    FOR SELECT USING (auth.uid()::text = artist_id);

-- MASTER ADMIN POLICIES: Full access to manage, approve, reject, and audit
CREATE POLICY admin_manage_all_monetization ON public.artist_monetization
    FOR ALL USING (
        auth.jwt() ->> 'email' = 'chigayochisomo29@gmail.com' OR
        EXISTS (SELECT 1 FROM public.profiles WHERE id = auth.uid() AND role = 'admin'::public.app_role)
    );

CREATE POLICY admin_manage_all_applications ON public.monetization_applications
    FOR ALL USING (
        auth.jwt() ->> 'email' = 'chigayochisomo29@gmail.com' OR
        EXISTS (SELECT 1 FROM public.profiles WHERE id = auth.uid() AND role = 'admin'::public.app_role)
    );

CREATE POLICY admin_manage_all_earnings ON public.monetization_earnings
    FOR ALL USING (
        auth.jwt() ->> 'email' = 'chigayochisomo29@gmail.com' OR
        EXISTS (SELECT 1 FROM public.profiles WHERE id = auth.uid() AND role = 'admin'::public.app_role)
    );

CREATE POLICY admin_manage_all_transactions ON public.monetization_transactions
    FOR ALL USING (
        auth.jwt() ->> 'email' = 'chigayochisomo29@gmail.com' OR
        EXISTS (SELECT 1 FROM public.profiles WHERE id = auth.uid() AND role = 'admin'::public.app_role)
    );

CREATE POLICY admin_manage_all_audit_logs ON public.monetization_audit_log
    FOR ALL USING (
        auth.jwt() ->> 'email' = 'chigayochisomo29@gmail.com' OR
        EXISTS (SELECT 1 FROM public.profiles WHERE id = auth.uid() AND role = 'admin'::public.app_role)
    );

-- STORED PROCEDURE: Submit Application with Strict Verification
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
AS $$
DECLARE
    v_followers INT;
    v_listeners BIGINT;
    v_existing_pending INT;
    v_app_id TEXT;
BEGIN
    -- Verify genuine followers & listeners from artists table
    SELECT followers_count, monthly_listeners INTO v_followers, v_listeners
    FROM public.artists
    WHERE id = p_artist_id;

    IF v_followers IS NULL THEN
        RAISE EXCEPTION 'Artist record not found.';
    END IF;

    -- Strict verification check: 20,000 followers and 800,000 listeners
    IF v_followers < 20000 OR v_listeners < 800000 THEN
        RAISE EXCEPTION 'Ineligible: Minimum 20,000 followers and 800,000 listeners required. (Current: % followers, % listeners)', v_followers, v_listeners;
    END IF;

    -- Prevent duplicate pending applications
    SELECT COUNT(*) INTO v_existing_pending
    FROM public.monetization_applications
    WHERE artist_id = p_artist_id AND status = 'PENDING_REVIEW';

    IF v_existing_pending > 0 THEN
        RAISE EXCEPTION 'A monetization application for this artist is already pending administrative review.';
    END IF;

    v_app_id := 'mon_app_' || substr(md5(random()::text || clock_timestamp()::text), 1, 16);

    -- Insert application
    INSERT INTO public.monetization_applications (
        id, artist_id, artist_name, artist_email, followers_count, total_listeners,
        contact_phone, mobile_money_provider, national_id_or_passport, statement_note, status
    ) VALUES (
        v_app_id, p_artist_id, p_artist_name, p_artist_email, v_followers, v_listeners,
        p_phone, p_provider, p_national_id, p_notes, 'PENDING_REVIEW'
    );

    -- Update or insert artist_monetization state
    INSERT INTO public.artist_monetization (
        artist_id, status, is_monetized, followers_at_evaluation, listeners_at_evaluation, updated_at
    ) VALUES (
        p_artist_id, 'PENDING_REVIEW', FALSE, v_followers, v_listeners, NOW()
    ) ON CONFLICT (artist_id) DO UPDATE SET
        status = 'PENDING_REVIEW',
        followers_at_evaluation = v_followers,
        listeners_at_evaluation = v_listeners,
        updated_at = NOW();

    -- Log audit action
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
