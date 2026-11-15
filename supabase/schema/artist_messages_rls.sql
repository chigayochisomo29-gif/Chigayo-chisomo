-- ==============================================================================
-- ZEST MEDIA MALAWI - SECURE ARTIST MESSAGING & INSIGHTS (ROW LEVEL SECURITY)
-- ==============================================================================

-- 1. Create artist_messages table
CREATE TABLE IF NOT EXISTS public.artist_messages (
    id TEXT PRIMARY KEY,
    artist_id TEXT NOT NULL REFERENCES public.artists(id) ON DELETE CASCADE,
    artist_name TEXT NOT NULL,
    title TEXT NOT NULL,
    content TEXT NOT NULL,
    category TEXT NOT NULL DEFAULT 'MILESTONE',
    metric_highlight TEXT,
    timestamp BIGINT NOT NULL DEFAULT (EXTRACT(EPOCH FROM NOW()) * 1000)::BIGINT,
    is_read BOOLEAN NOT NULL DEFAULT FALSE,
    sent_by_admin BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT TIMEZONE('utc'::text, NOW()) NOT NULL
);

-- Index for high-performance querying by artist_id and unread status
CREATE INDEX IF NOT EXISTS idx_artist_messages_artist ON public.artist_messages (artist_id, is_read, timestamp DESC);

-- 2. Enable Row Level Security (MANDATORY)
ALTER TABLE public.artist_messages ENABLE ROW LEVEL SECURITY;

-- 3. Policy: Master Administrator has full access to ALL artists' messages
CREATE POLICY "Admin has full access to all artist messages"
ON public.artist_messages
FOR ALL
USING (
    LOWER(auth.jwt() ->> 'email') = 'chigayochisomo29@gmail.com'
    OR EXISTS (SELECT 1 FROM public.profiles p WHERE p.id = auth.uid() AND p.role = 'admin'::public.app_role)
)
WITH CHECK (
    LOWER(auth.jwt() ->> 'email') = 'chigayochisomo29@gmail.com'
    OR EXISTS (SELECT 1 FROM public.profiles p WHERE p.id = auth.uid() AND p.role = 'admin'::public.app_role)
);

-- 4. Policy: Individual Artist can ONLY SELECT their own messages
-- Prevents Artist A from ever reading Artist B's messages or reports
CREATE POLICY "Artists can only view their own private messages"
ON public.artist_messages
FOR SELECT
USING (
    auth.uid()::text = artist_id
    OR (
        EXISTS (
            SELECT 1 FROM public.artists a
            WHERE a.id = artist_messages.artist_id
            AND a.profile_id = auth.uid()
        )
    )
);

-- 5. Policy: Individual Artist can ONLY UPDATE (e.g. mark as read) their own messages
CREATE POLICY "Artists can only update their own messages"
ON public.artist_messages
FOR UPDATE
USING (
    auth.uid()::text = artist_id
    OR (
        EXISTS (
            SELECT 1 FROM public.artists a
            WHERE a.id = artist_messages.artist_id
            AND a.profile_id = auth.uid()
        )
    )
)
WITH CHECK (
    auth.uid()::text = artist_id
    OR (
        EXISTS (
            SELECT 1 FROM public.artists a
            WHERE a.id = artist_messages.artist_id
            AND a.profile_id = auth.uid()
        )
    )
);

-- 6. Artists CANNOT INSERT or DELETE messages (Admin only)
-- Default deny applies for INSERT/DELETE unless matched by Admin policy
