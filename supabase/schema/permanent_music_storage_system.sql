-- ============================================================================
-- ZEST MEDIA MALAWI — PERMANENT MUSIC FILE STORAGE & DELIVERY SYSTEM
-- Master Administrator: chigayochisomo29@gmail.com
-- ============================================================================

CREATE EXTENSION IF NOT EXISTS "uuid-ossp";

-- ----------------------------------------------------------------------------
-- 1. SUPABASE STORAGE BUCKETS (Audit / Idempotent Creation)
-- ----------------------------------------------------------------------------
INSERT INTO storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
VALUES
    ('music', 'music', true, 104857600, ARRAY['audio/mpeg', 'audio/mp3', 'audio/wav', 'audio/x-wav', 'audio/aac', 'audio/mp4', 'audio/m4a', 'audio/ogg', 'audio/flac']),
    ('artwork', 'artwork', true, 10485760, ARRAY['image/jpeg', 'image/png', 'image/webp']),
    ('artist-profiles', 'artist-profiles', true, 10485760, ARRAY['image/jpeg', 'image/png', 'image/webp']),
    ('private-uploads', 'private-uploads', false, 104857600, ARRAY['audio/mpeg', 'audio/mp3', 'audio/wav', 'audio/x-wav', 'audio/aac', 'audio/mp4', 'audio/m4a', 'audio/ogg', 'audio/flac'])
ON CONFLICT (id) DO UPDATE SET
    file_size_limit = EXCLUDED.file_size_limit,
    allowed_mime_types = EXCLUDED.allowed_mime_types;

-- ----------------------------------------------------------------------------
-- 2. STORAGE OBJECT ROW LEVEL SECURITY POLICIES
--    Prevents cross-artist file overwrites, secures private-uploads,
--    and grants Master Admin full moderation and cleanup authority.
-- ----------------------------------------------------------------------------

-- Public read access for published music, artwork, and artist profiles
CREATE POLICY "Public read music bucket"
    ON storage.objects FOR SELECT
    USING (bucket_id = 'music');

CREATE POLICY "Public read artwork bucket"
    ON storage.objects FOR SELECT
    USING (bucket_id = 'artwork');

CREATE POLICY "Public read artist-profiles bucket"
    ON storage.objects FOR SELECT
    USING (bucket_id = 'artist-profiles');

-- Artists can read their own unpublished files in private-uploads; Admin can read all
CREATE POLICY "Artists read own private uploads or admin reads all"
    ON storage.objects FOR SELECT
    USING (
        bucket_id = 'private-uploads' AND (
            (storage.foldername(name))[1] = auth.uid()::text
            OR auth.jwt() ->> 'email' = 'chigayochisomo29@gmail.com'
        )
    );

-- Authenticated artists can upload ONLY into their own folder prefix (<artist_uid>/...)
CREATE POLICY "Artists upload to own folder in private-uploads, artwork, artist-profiles"
    ON storage.objects FOR INSERT
    WITH CHECK (
        auth.role() = 'authenticated' AND (
            (
                bucket_id IN ('private-uploads', 'artwork', 'artist-profiles')
                AND (storage.foldername(name))[1] = auth.uid()::text
            )
            OR auth.jwt() ->> 'email' = 'chigayochisomo29@gmail.com'
        )
    );

-- Prevent one artist from modifying or deleting another artist's files
CREATE POLICY "Artists manage own files or admin manages all"
    ON storage.objects FOR UPDATE
    USING (
        (storage.foldername(name))[1] = auth.uid()::text
        OR auth.jwt() ->> 'email' = 'chigayochisomo29@gmail.com'
    );

CREATE POLICY "Artists delete own unpublished or admin deletes all"
    ON storage.objects FOR DELETE
    USING (
        (
            bucket_id IN ('private-uploads', 'artwork', 'artist-profiles')
            AND (storage.foldername(name))[1] = auth.uid()::text
        )
        OR auth.jwt() ->> 'email' = 'chigayochisomo29@gmail.com'
    );

-- ----------------------------------------------------------------------------
-- 3. SONGS METADATA TABLE (Path References Only — No Binary/Base64 Audio)
-- ----------------------------------------------------------------------------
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
    upload_date TIMESTAMPTZ NOT NULL DEFAULT timezone('utc'::text, now()),
    approval_status TEXT NOT NULL DEFAULT 'PENDING' CHECK (approval_status IN ('PENDING', 'APPROVED', 'REJECTED')),
    publication_status TEXT NOT NULL DEFAULT 'UNPUBLISHED' CHECK (publication_status IN ('UNPUBLISHED', 'PUBLISHED', 'ARCHIVED')),
    approved BOOLEAN NOT NULL DEFAULT false,
    plays_count BIGINT NOT NULL DEFAULT 0,
    likes_count INTEGER NOT NULL DEFAULT 0,
    lyrics TEXT,
    CONSTRAINT unique_storage_object UNIQUE (audio_bucket, audio_object_path),
    CONSTRAINT unique_artist_content_hash UNIQUE (artist_id, content_hash)
);

CREATE INDEX IF NOT EXISTS idx_songs_artist ON public.songs(artist_id);
CREATE INDEX IF NOT EXISTS idx_songs_status ON public.songs(approval_status, publication_status);
CREATE INDEX IF NOT EXISTS idx_songs_plays ON public.songs(plays_count DESC);

ALTER TABLE public.songs ENABLE ROW LEVEL SECURITY;

-- Listeners can access published & approved songs
CREATE POLICY "Public can view published approved songs"
    ON public.songs FOR SELECT
    USING (approval_status = 'APPROVED' AND publication_status = 'PUBLISHED');

-- Artists can view and manage their own unpublished songs
CREATE POLICY "Artists can manage own songs"
    ON public.songs FOR ALL
    USING (auth.uid()::text = artist_id)
    WITH CHECK (auth.uid()::text = artist_id);

-- Master Admin has full moderation authority
CREATE POLICY "Master admin can manage all songs"
    ON public.songs FOR ALL
    USING (auth.jwt() ->> 'email' = 'chigayochisomo29@gmail.com');

-- ----------------------------------------------------------------------------
-- 4. UPLOAD JOBS & STORAGE AUDIT LOGS
-- ----------------------------------------------------------------------------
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
    created_at TIMESTAMPTZ NOT NULL DEFAULT timezone('utc'::text, now()),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT timezone('utc'::text, now())
);

ALTER TABLE public.upload_jobs ENABLE ROW LEVEL SECURITY;

CREATE POLICY "Artists manage own upload jobs"
    ON public.upload_jobs FOR ALL
    USING (auth.uid()::text = artist_id OR auth.jwt() ->> 'email' = 'chigayochisomo29@gmail.com');
