-- ==============================================================================
-- ZEST MEDIA MALAWI - COMPLETE ROLE-BASED AUTHORIZATION & ANALYTICS RLS
-- ==============================================================================

-- 1. User Roles Enum and Users Table
DO $$ BEGIN
    CREATE TYPE public.app_role AS ENUM ('admin', 'artist', 'listener');
EXCEPTION
    WHEN duplicate_object THEN null;
END $$;

CREATE TABLE IF NOT EXISTS public.profiles (
    id UUID PRIMARY KEY REFERENCES auth.users(id) ON DELETE CASCADE,
    email TEXT UNIQUE NOT NULL,
    full_name TEXT NOT NULL,
    role public.app_role NOT NULL DEFAULT 'listener',
    avatar_url TEXT,
    cover_url TEXT,
    bio TEXT,
    is_verified BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT TIMEZONE('utc'::text, NOW()) NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT TIMEZONE('utc'::text, NOW()) NOT NULL
);

-- Enable RLS on profiles
ALTER TABLE public.profiles ENABLE ROW LEVEL SECURITY;

-- Profiles Policies
CREATE POLICY "Admins have full access to all profiles"
ON public.profiles FOR ALL
USING (
    LOWER(auth.jwt() ->> 'email') = 'chigayochisomo29@gmail.com'
    OR auth.role() = 'service_role'
)
WITH CHECK (
    LOWER(auth.jwt() ->> 'email') = 'chigayochisomo29@gmail.com'
    OR auth.role() = 'service_role'
);

CREATE POLICY "Users can view their own profile"
ON public.profiles FOR SELECT
USING (auth.uid() = id);

CREATE POLICY "Users can update their own profile details"
ON public.profiles FOR UPDATE
USING (auth.uid() = id)
WITH CHECK (
    auth.uid() = id
    -- Regular users cannot escalate their own role to admin
    AND (role = (SELECT p.role FROM public.profiles p WHERE p.id = auth.uid())
         OR auth.jwt() ->> 'email' = 'chigayochisomo29@gmail.com')
);

-- 2. Artists Table with Financial Wallet & Payment info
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
    -- Financials & Mobile Money Wallets
    airtel_money_phone TEXT,
    airtel_money_name TEXT,
    tnm_mpamba_phone TEXT,
    tnm_mpamba_name TEXT,
    primary_payment_method TEXT DEFAULT 'TNM_MPAMBA',
    available_balance_mwk BIGINT NOT NULL DEFAULT 0,
    pending_withdrawals_mwk BIGINT NOT NULL DEFAULT 0,
    total_royalties_earned_mwk BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT TIMEZONE('utc'::text, NOW()) NOT NULL
);

ALTER TABLE public.artists ENABLE ROW LEVEL SECURITY;

CREATE POLICY "Admin has full access to artists"
ON public.artists FOR ALL
USING (
    LOWER(auth.jwt() ->> 'email') = 'chigayochisomo29@gmail.com'
    OR EXISTS (SELECT 1 FROM public.profiles p WHERE p.id = auth.uid() AND p.role = 'admin'::public.app_role)
);

CREATE POLICY "Public can view basic artist profiles for streaming"
ON public.artists FOR SELECT
USING (true);

CREATE POLICY "Artists can only update their own artist details & wallets"
ON public.artists FOR UPDATE
USING (profile_id = auth.uid() OR id = auth.uid()::text)
WITH CHECK (profile_id = auth.uid() OR id = auth.uid()::text);

-- 3. Artist Private Analytics Table
CREATE TABLE IF NOT EXISTS public.artist_analytics (
    id TEXT PRIMARY KEY,
    artist_id TEXT NOT NULL REFERENCES public.artists(id) ON DELETE CASCADE,
    total_plays BIGINT NOT NULL DEFAULT 0,
    unique_listeners INT NOT NULL DEFAULT 0,
    weekly_plays INT NOT NULL DEFAULT 0,
    monthly_plays INT NOT NULL DEFAULT 0,
    most_popular_song_id TEXT,
    royalties_accrued_mwk BIGINT NOT NULL DEFAULT 0,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT TIMEZONE('utc'::text, NOW()) NOT NULL
);

ALTER TABLE public.artist_analytics ENABLE ROW LEVEL SECURITY;

CREATE POLICY "Admin full access to all artist analytics"
ON public.artist_analytics FOR ALL
USING (
    LOWER(auth.jwt() ->> 'email') = 'chigayochisomo29@gmail.com'
    OR EXISTS (SELECT 1 FROM public.profiles p WHERE p.id = auth.uid() AND p.role = 'admin'::public.app_role)
);

-- Crucial Privacy: Artist A cannot see Artist B's analytics!
CREATE POLICY "Artist can ONLY select their own analytics"
ON public.artist_analytics FOR SELECT
USING (
    EXISTS (
        SELECT 1 FROM public.artists a
        WHERE a.id = artist_analytics.artist_id
        AND (a.profile_id = auth.uid() OR a.id = auth.uid()::text)
    )
);

-- 4. Master Admin Platform Analytics Table
CREATE TABLE IF NOT EXISTS public.admin_platform_analytics (
    id TEXT PRIMARY KEY,
    total_platform_streams BIGINT NOT NULL DEFAULT 1489200,
    total_registered_users INT NOT NULL DEFAULT 14890,
    total_active_listeners INT NOT NULL DEFAULT 9420,
    advertising_revenue_mwk BIGINT NOT NULL DEFAULT 485000,
    subscription_revenue_mwk BIGINT NOT NULL DEFAULT 285000,
    artist_royalties_owed_mwk BIGINT NOT NULL DEFAULT 345000,
    platform_profit_mwk BIGINT NOT NULL DEFAULT 425000,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT TIMEZONE('utc'::text, NOW()) NOT NULL
);

ALTER TABLE public.admin_platform_analytics ENABLE ROW LEVEL SECURITY;

-- Strictly ADMIN ONLY. Regular artists and listeners cannot read or write platform analytics!
CREATE POLICY "Admin only access to platform analytics"
ON public.admin_platform_analytics FOR ALL
USING (
    LOWER(auth.jwt() ->> 'email') = 'chigayochisomo29@gmail.com'
    OR EXISTS (SELECT 1 FROM public.profiles p WHERE p.id = auth.uid() AND p.role = 'admin'::public.app_role)
);

-- 5. User & Artist Settings Table
CREATE TABLE IF NOT EXISTS public.account_settings (
    user_id UUID PRIMARY KEY REFERENCES auth.users(id) ON DELETE CASCADE,
    -- Listener Preferences
    audio_quality TEXT DEFAULT 'High (320 kbps)',
    download_wifi_only BOOLEAN DEFAULT TRUE,
    crossfade_seconds INT DEFAULT 3,
    autoplay_similar BOOLEAN DEFAULT TRUE,
    new_release_notifications BOOLEAN DEFAULT TRUE,
    live_news_notifications BOOLEAN DEFAULT TRUE,
    private_listening BOOLEAN DEFAULT FALSE,
    ad_free_subscription BOOLEAN DEFAULT FALSE,
    -- Artist Preferences
    notify_milestones BOOLEAN DEFAULT TRUE,
    allow_listener_notes BOOLEAN DEFAULT TRUE,
    public_discoverable BOOLEAN DEFAULT TRUE,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT TIMEZONE('utc'::text, NOW()) NOT NULL
);

ALTER TABLE public.account_settings ENABLE ROW LEVEL SECURITY;

CREATE POLICY "Admin has full access to settings"
ON public.account_settings FOR ALL
USING (
    LOWER(auth.jwt() ->> 'email') = 'chigayochisomo29@gmail.com'
    OR EXISTS (SELECT 1 FROM public.profiles p WHERE p.id = auth.uid() AND p.role = 'admin'::public.app_role)
);

CREATE POLICY "Users can view and update their own settings only"
ON public.account_settings FOR ALL
USING (user_id = auth.uid())
WITH CHECK (user_id = auth.uid());
