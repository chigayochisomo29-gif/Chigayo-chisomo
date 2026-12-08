-- ==============================================================================
-- ZEST MEDIA MALAWI — SUPABASE AUTH, SHARED PROFILES & OTP PROFILE SYNC
-- Preserves existing records and links Email OTP + Google OAuth users cleanly.
-- ==============================================================================

-- 1. Add username column to existing public.profiles without losing existing rows
ALTER TABLE public.profiles
    ADD COLUMN IF NOT EXISTS username TEXT;

-- 2. Allow authenticated users to insert their own canonical profile row once verified
DROP POLICY IF EXISTS "Users can insert their own profile" ON public.profiles;
CREATE POLICY "Users can insert their own profile"
ON public.profiles FOR INSERT
WITH CHECK (
    auth.uid() = id
    AND (
        role <> 'admin'::public.app_role
        OR auth.jwt() ->> 'email' = 'chigayochisomo29@gmail.com'
    )
);

-- 3. Automatic trigger linking Email OTP and Google OAuth sign-ups to public.profiles & account_settings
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

        IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema = 'public' AND table_name = 'artist_wallets') THEN
            INSERT INTO public.artist_wallets (artist_id)
            VALUES (NEW.id::text)
            ON CONFLICT (artist_id) DO NOTHING;
        END IF;
    END IF;

    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS on_auth_user_created_zest ON auth.users;
CREATE TRIGGER on_auth_user_created_zest
AFTER INSERT OR UPDATE OF email_confirmed_at, raw_user_meta_data ON auth.users
FOR EACH ROW
EXECUTE FUNCTION public.handle_zest_auth_user();

-- 4. Ensure shared listener library & social graph tables enforce authenticated ownership cleanly
CREATE TABLE IF NOT EXISTS public.liked_songs (
    song_id TEXT NOT NULL,
    user_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT TIMEZONE('utc'::text, NOW()) NOT NULL,
    PRIMARY KEY (song_id, user_id)
);

ALTER TABLE public.liked_songs ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "Users manage their own liked songs" ON public.liked_songs;
CREATE POLICY "Users manage their own liked songs"
ON public.liked_songs FOR ALL
USING (auth.uid() = user_id)
WITH CHECK (auth.uid() = user_id);

CREATE TABLE IF NOT EXISTS public.artist_follows (
    id TEXT PRIMARY KEY,
    artist_id TEXT NOT NULL,
    user_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT TIMEZONE('utc'::text, NOW()) NOT NULL,
    UNIQUE (artist_id, user_id)
);

ALTER TABLE public.artist_follows ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "Users manage their own follows" ON public.artist_follows;
CREATE POLICY "Users manage their own follows"
ON public.artist_follows FOR ALL
USING (auth.uid() = user_id)
WITH CHECK (auth.uid() = user_id);

CREATE TABLE IF NOT EXISTS public.user_playlists (
    id TEXT PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    title TEXT NOT NULL,
    description TEXT DEFAULT '',
    created_at TIMESTAMP WITH TIME ZONE DEFAULT TIMEZONE('utc'::text, NOW()) NOT NULL
);

ALTER TABLE public.user_playlists ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "Users manage their own playlists" ON public.user_playlists;
CREATE POLICY "Users manage their own playlists"
ON public.user_playlists FOR ALL
USING (auth.uid() = user_id)
WITH CHECK (auth.uid() = user_id);
