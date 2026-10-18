package com.example.data.supabase

import com.example.BuildConfig

object SupabaseConfig {
    // Default from BuildConfig / .env, can be adjusted dynamically in Settings or SessionManager
    private var _supabaseUrl: String = sanitizeUrl(BuildConfig.SUPABASE_URL)
    private var _supabaseAnonKey: String = sanitizeKey(BuildConfig.SUPABASE_ANON_KEY)

    var supabaseUrl: String
        get() = _supabaseUrl
        set(value) {
            _supabaseUrl = sanitizeUrl(value)
        }

    var supabaseAnonKey: String
        get() = _supabaseAnonKey
        set(value) {
            _supabaseAnonKey = sanitizeKey(value)
        }

    // Unique Platform Owner Identity
    const val PLATFORM_OWNER_EMAIL = "chigayochisomo29@gmail.com"

    fun isOwnerEmail(email: String?): Boolean {
        if (email.isNullOrBlank()) return false
        return email.trim().equals(PLATFORM_OWNER_EMAIL, ignoreCase = true)
    }

    /**
     * Sanitizes and normalizes Supabase Project URL.
     * Ensures scheme is strictly 'https://' and strips trailing slashes/whitespace.
     */
    fun sanitizeUrl(rawUrl: String?): String {
        if (rawUrl.isNullOrBlank()) return ""
        val trimmed = rawUrl.trim()
            .removeSurrounding("\"")
            .removeSurrounding("'")
            .removePrefix("SUPABASE_URL=")
            .removePrefix("URL=")
            .removePrefix("url=")
            .trim()
            .removeSurrounding("\"")
            .removeSurrounding("'")
        if (trimmed.equals("placeholder_url", ignoreCase = true) ||
            trimmed.contains("placeholder", ignoreCase = true) ||
            trimmed.contains("PASTE", ignoreCase = true) ||
            trimmed.startsWith("[") ||
            trimmed.endsWith("]") ||
            trimmed.all { it.isDigit() } ||
            trimmed.length < 8 ||
            !trimmed.contains(".")
        ) {
            return ""
        }
        return when {
            trimmed.startsWith("https://", ignoreCase = true) -> trimmed.trimEnd('/')
            trimmed.startsWith("http://", ignoreCase = true) -> "https://" + trimmed.removePrefix("http://").removePrefix("HTTP://").trimEnd('/')
            else -> "https://" + trimmed.trimEnd('/')
        }
    }

    /**
     * Sanitizes Supabase Anon / Publishable API Key.
     */
    fun sanitizeKey(rawKey: String?): String {
        if (rawKey.isNullOrBlank()) return ""
        val trimmed = rawKey.trim()
            .removeSurrounding("\"")
            .removeSurrounding("'")
            .removePrefix("SUPABASE_ANON_KEY=")
            .removePrefix("ANON_KEY=")
            .removePrefix("KEY=")
            .removePrefix("key=")
            .trim()
            .removeSurrounding("\"")
            .removeSurrounding("'")
        if (trimmed.equals("placeholder_anon_key", ignoreCase = true) ||
            trimmed.contains("placeholder", ignoreCase = true) ||
            trimmed.contains("PASTE", ignoreCase = true) ||
            trimmed.startsWith("[") ||
            trimmed.endsWith("]") ||
            trimmed.all { it.isDigit() } ||
            trimmed.length < 20
        ) {
            return ""
        }
        return trimmed
    }

    /**
     * Smart setter that prevents field inversion (e.g. key entered in URL field or URL in key field).
     */
    fun setCredentials(inputUrl: String, inputKey: String) {
        val trimmed1 = inputUrl.trim()
        val trimmed2 = inputKey.trim()

        val urlCandidate: String
        val keyCandidate: String

        // Check if user accidentally swapped the fields:
        // A JWT key typically starts with 'eyJ' or contains multiple dots with no 'supabase.co'
        // A URL typically contains 'supabase.co' or 'http'
        if ((trimmed1.startsWith("eyJ", ignoreCase = true) || trimmed1.length > 80) &&
            (trimmed2.contains("supabase.co", ignoreCase = true) || trimmed2.startsWith("http", ignoreCase = true))
        ) {
            urlCandidate = trimmed2
            keyCandidate = trimmed1
        } else {
            urlCandidate = trimmed1
            keyCandidate = trimmed2
        }

        _supabaseUrl = sanitizeUrl(urlCandidate)
        _supabaseAnonKey = sanitizeKey(keyCandidate)
    }

    /**
     * Returns true ONLY if Supabase URL is a valid, well-formed https:// URL and the anon key is non-blank.
     */
    val isConfigured: Boolean
        get() {
            val url = _supabaseUrl
            val key = _supabaseAnonKey
            return url.isNotBlank() &&
                    url.startsWith("https://", ignoreCase = true) &&
                    url.contains(".") &&
                    url.length > 12 &&
                    !url.contains("placeholder", ignoreCase = true) &&
                    !url.contains("PASTE", ignoreCase = true) &&
                    !url.contains("[") &&
                    key.isNotBlank() &&
                    key.length >= 20 &&
                    !key.contains("placeholder", ignoreCase = true) &&
                    !key.contains("PASTE", ignoreCase = true) &&
                    !key.contains("[")
        }

    /**
     * Complete Supabase SQL migration script matching the exact schema requirements:
     * users, profiles, artists, songs, albums, playlists, playlist_songs, likes,
     * follows, downloads, listening_history, genres, notifications with Row Level Security,
     * single-owner admin security functions, plus Storage buckets (music, covers, avatars).
     */
    const val SUPABASE_SCHEMA_SQL: String = """
-- ========================================================
-- ZEST MEDIA SUPABASE POSTGRESQL PRODUCTION SCHEMA
-- ========================================================

-- Enable UUID extension
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";

-- Single Platform Owner check function (Server-side RLS enforcement)
CREATE OR REPLACE FUNCTION public.is_platform_owner()
RETURNS BOOLEAN LANGUAGE sql STABLE SECURITY DEFINER AS ${"$$"}
  SELECT COALESCE((auth.jwt() ->> 'email') = 'chigayochisomo29@gmail.com', false);
${"$$"};

-- 1. Profiles Table (extends Supabase auth.users)
CREATE TABLE IF NOT EXISTS public.profiles (
    id UUID PRIMARY KEY REFERENCES auth.users(id) ON DELETE CASCADE,
    email TEXT NOT NULL,
    full_name TEXT NOT NULL,
    username TEXT UNIQUE,
    avatar_url TEXT,
    role TEXT NOT NULL DEFAULT 'listener' CHECK (role IN ('listener', 'artist', 'admin')),
    bio TEXT DEFAULT '',
    created_at TIMESTAMPTZ DEFAULT NOW()
);

-- 2. Genres Table
CREATE TABLE IF NOT EXISTS public.genres (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name TEXT UNIQUE NOT NULL,
    accent_hex TEXT,
    description TEXT
);

-- 3. Artists Table
CREATE TABLE IF NOT EXISTS public.artists (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    profile_id UUID REFERENCES public.profiles(id) ON DELETE SET NULL,
    artist_name TEXT NOT NULL,
    bio TEXT,
    avatar_url TEXT,
    banner_url TEXT,
    verified BOOLEAN DEFAULT FALSE,
    followers_count INT DEFAULT 0,
    monthly_listeners INT DEFAULT 0,
    primary_genre TEXT DEFAULT 'Afro-Pop',
    top_city TEXT DEFAULT 'Blantyre',
    created_at TIMESTAMPTZ DEFAULT NOW()
);

-- 4. Albums Table
CREATE TABLE IF NOT EXISTS public.albums (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    artist_id UUID REFERENCES public.artists(id) ON DELETE CASCADE,
    title TEXT NOT NULL,
    cover_url TEXT,
    release_year TEXT,
    genre TEXT,
    created_at TIMESTAMPTZ DEFAULT NOW()
);

-- 5. Songs Table
CREATE TABLE IF NOT EXISTS public.songs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    artist_id UUID REFERENCES public.artists(id) ON DELETE CASCADE,
    artist_name TEXT NOT NULL,
    album_id UUID REFERENCES public.albums(id) ON DELETE SET NULL,
    title TEXT NOT NULL,
    cover_url TEXT,
    audio_url TEXT NOT NULL,
    duration_sec INT NOT NULL DEFAULT 180,
    genre TEXT NOT NULL,
    release_date TEXT DEFAULT '2026',
    play_count BIGINT DEFAULT 0,
    likes_count INT DEFAULT 0,
    approved BOOLEAN DEFAULT FALSE,
    is_featured BOOLEAN DEFAULT FALSE,
    lyrics TEXT,
    created_at TIMESTAMPTZ DEFAULT NOW()
);

-- 6. Playlists Table
CREATE TABLE IF NOT EXISTS public.playlists (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID REFERENCES public.profiles(id) ON DELETE CASCADE,
    title TEXT NOT NULL,
    description TEXT,
    cover_url TEXT,
    is_public BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMPTZ DEFAULT NOW()
);

-- 7. Playlist Songs (Many-to-Many)
CREATE TABLE IF NOT EXISTS public.playlist_songs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    playlist_id UUID REFERENCES public.playlists(id) ON DELETE CASCADE,
    song_id UUID REFERENCES public.songs(id) ON DELETE CASCADE,
    added_at TIMESTAMPTZ DEFAULT NOW(),
    UNIQUE(playlist_id, song_id)
);

-- 8. Likes Table
CREATE TABLE IF NOT EXISTS public.likes (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID REFERENCES public.profiles(id) ON DELETE CASCADE,
    song_id UUID REFERENCES public.songs(id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ DEFAULT NOW(),
    UNIQUE(user_id, song_id)
);

-- 9. Follows Table
CREATE TABLE IF NOT EXISTS public.follows (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID REFERENCES public.profiles(id) ON DELETE CASCADE,
    artist_id UUID REFERENCES public.artists(id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ DEFAULT NOW(),
    UNIQUE(user_id, artist_id)
);

-- 10. Downloads Table (Metadata sync)
CREATE TABLE IF NOT EXISTS public.downloads (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID REFERENCES public.profiles(id) ON DELETE CASCADE,
    song_id UUID REFERENCES public.songs(id) ON DELETE CASCADE,
    file_size_mb REAL DEFAULT 0,
    downloaded_at TIMESTAMPTZ DEFAULT NOW(),
    UNIQUE(user_id, song_id)
);

-- 11. Listening History Table
CREATE TABLE IF NOT EXISTS public.listening_history (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID REFERENCES public.profiles(id) ON DELETE CASCADE,
    song_id UUID REFERENCES public.songs(id) ON DELETE CASCADE,
    listened_at TIMESTAMPTZ DEFAULT NOW()
);

-- 12. Notifications Table
CREATE TABLE IF NOT EXISTS public.notifications (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID REFERENCES public.profiles(id) ON DELETE CASCADE,
    title TEXT NOT NULL,
    message TEXT NOT NULL,
    type TEXT DEFAULT 'release',
    is_read BOOLEAN DEFAULT FALSE,
    created_at TIMESTAMPTZ DEFAULT NOW()
);

-- ========================================================
-- AUTOMATIC PROFILE TRIGGER ON SIGNUP
-- ========================================================
CREATE OR REPLACE FUNCTION public.handle_new_user()
RETURNS trigger AS ${"$$"}
DECLARE
  assigned_role TEXT;
BEGIN
  -- Strict single-owner role enforcement
  IF new.email = 'chigayochisomo29@gmail.com' THEN
    assigned_role := 'admin';
  ELSIF (new.raw_user_meta_data->>'role') = 'artist' THEN
    assigned_role := 'artist';
  ELSE
    assigned_role := 'listener';
  END IF;

  INSERT INTO public.profiles (id, email, full_name, username, role)
  VALUES (
    new.id,
    new.email,
    COALESCE(new.raw_user_meta_data->>'full_name', split_part(new.email, '@', 1)),
    COALESCE(new.raw_user_meta_data->>'username', split_part(new.email, '@', 1)),
    assigned_role
  )
  ON CONFLICT (id) DO UPDATE SET
    role = assigned_role,
    email = EXCLUDED.email;
  RETURN new;
END;
${"$$"} LANGUAGE plpgsql SECURITY DEFINER;

DROP TRIGGER IF EXISTS on_auth_user_created ON auth.users;
CREATE TRIGGER on_auth_user_created
  AFTER INSERT ON auth.users
  FOR EACH ROW EXECUTE PROCEDURE public.handle_new_user();

-- ========================================================
-- ROW LEVEL SECURITY (RLS) POLICIES
-- ========================================================
ALTER TABLE public.profiles ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.songs ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.artists ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.playlists ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.playlist_songs ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.likes ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.follows ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.downloads ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.listening_history ENABLE ROW LEVEL SECURITY;

-- Profiles: Anyone can read profiles; users can update own profile, but CANNOT elevate to admin
CREATE POLICY "Public profiles are viewable by everyone" ON public.profiles
    FOR SELECT USING (true);
CREATE POLICY "Users can update own profile except role" ON public.profiles
    FOR UPDATE USING (auth.uid() = id)
    WITH CHECK (
        auth.uid() = id AND (
            (role = 'admin' AND public.is_platform_owner()) OR
            (role IN ('listener', 'artist'))
        )
    );

-- Platform Owner Master Policies
CREATE POLICY "Platform owner full profiles access" ON public.profiles
    FOR ALL USING (public.is_platform_owner());
CREATE POLICY "Platform owner full songs access" ON public.songs
    FOR ALL USING (public.is_platform_owner());
CREATE POLICY "Platform owner full artists access" ON public.artists
    FOR ALL USING (public.is_platform_owner());

-- Songs: Anyone can view approved songs; artists can view own unapproved
CREATE POLICY "Anyone can view approved songs" ON public.songs
    FOR SELECT USING (approved = true OR auth.uid() = artist_id);
CREATE POLICY "Authenticated users can insert songs" ON public.songs
    FOR INSERT WITH CHECK (auth.uid() IS NOT NULL);
CREATE POLICY "Artists can update own songs" ON public.songs
    FOR UPDATE USING (auth.uid() = artist_id);
CREATE POLICY "Artists can delete own songs" ON public.songs
    FOR DELETE USING (auth.uid() = artist_id);

-- Artists: Anyone can view artists
CREATE POLICY "Anyone can view artists" ON public.artists
    FOR SELECT USING (true);
CREATE POLICY "Artists can update own artist profile" ON public.artists
    FOR UPDATE USING (auth.uid() = profile_id);

-- Playlists: Public playlists visible to all, private only to owner
CREATE POLICY "Playlists are viewable by owner or if public" ON public.playlists
    FOR SELECT USING (is_public = true OR auth.uid() = user_id);
CREATE POLICY "Users can manage own playlists" ON public.playlists
    FOR ALL USING (auth.uid() = user_id);

-- Playlist Songs: Follows playlist permissions
CREATE POLICY "Playlist songs viewable" ON public.playlist_songs
    FOR SELECT USING (true);
CREATE POLICY "Users can add to own playlists" ON public.playlist_songs
    FOR ALL USING (
        EXISTS (
            SELECT 1 FROM public.playlists p 
            WHERE p.id = playlist_id AND p.user_id = auth.uid()
        )
    );

-- Likes: Users manage own likes
CREATE POLICY "Users view own likes" ON public.likes
    FOR SELECT USING (auth.uid() = user_id);
CREATE POLICY "Users manage own likes" ON public.likes
    FOR ALL USING (auth.uid() = user_id);

-- Follows: Users manage own follows
CREATE POLICY "Users view own follows" ON public.follows
    FOR SELECT USING (auth.uid() = user_id);
CREATE POLICY "Users manage own follows" ON public.follows
    FOR ALL USING (auth.uid() = user_id);

-- ========================================================
-- STORAGE BUCKETS (music, covers, avatars)
-- ========================================================
INSERT INTO storage.buckets (id, name, public) 
VALUES ('music', 'music', true)
ON CONFLICT (id) DO NOTHING;

INSERT INTO storage.buckets (id, name, public) 
VALUES ('covers', 'covers', true)
ON CONFLICT (id) DO NOTHING;

INSERT INTO storage.buckets (id, name, public) 
VALUES ('avatars', 'avatars', true)
ON CONFLICT (id) DO NOTHING;

-- Public can view files in storage
CREATE POLICY "Public Access music" ON storage.objects FOR SELECT USING (bucket_id = 'music');
CREATE POLICY "Public Access covers" ON storage.objects FOR SELECT USING (bucket_id = 'covers');
CREATE POLICY "Public Access avatars" ON storage.objects FOR SELECT USING (bucket_id = 'avatars');

-- Authenticated users can upload to buckets
CREATE POLICY "Authenticated users can upload music" ON storage.objects FOR INSERT WITH CHECK (bucket_id = 'music' AND auth.uid() IS NOT NULL);
CREATE POLICY "Authenticated users can upload covers" ON storage.objects FOR INSERT WITH CHECK (bucket_id = 'covers' AND auth.uid() IS NOT NULL);
CREATE POLICY "Authenticated users can upload avatars" ON storage.objects FOR INSERT WITH CHECK (bucket_id = 'avatars' AND auth.uid() IS NOT NULL);
"""
}
