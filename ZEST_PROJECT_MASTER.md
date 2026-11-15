# ZEST MEDIA MALAWI — PROJECT MASTER SPECIFICATION & ARCHITECTURE

## 1. Executive Summary & Brand Identity
**Zest Media Malawi** is a commercial music streaming platform designed and built specifically for the Malawian creative economy. It provides audibly verified music streaming, offline encrypted downloads, dynamic stream-based ranking (Top 10 Malawi), a persistent social graph (Follow/Following), a legitimate non-intrusive advertising network (AdMob / Direct Malawian brand sponsors), an administrator financial dashboard, and automated Mobile Money payouts (Airtel Money & TNM Mpamba).

### Visual Identity & Theme
- **Primary Navy / Dark Background**: `#0A0F1D`, `#0F172A`, `#131B2E`
- **Official Brand Blue**: `#034078`, `#001F54`
- **Accent Cyan**: `#1282A2`, `#38BDF8`
- **Vibrant Orange (Audiomack Inspired)**: `#FF6B00`, `#FE5F55`
- **Milestone Amber**: `#F59E0B`
- **Verified / Payout Green**: `#10B981`

---

## 2. Core Modules Implemented

### Part 1 & 2: Professional Discover Experience (`HomeScreen.kt`)
- **Header**: Audio waveform brand icon, "Get Plus +" pill button, Gift box bonus icon, Upload music icon (artists/admins), Notification bell, and Settings cog.
- **Dismissible Top Promo Banner**: Direct call-to-action for Zest Media Pro with persistent dismissal state.
- **Category Filter Chips**: Horizontal pills for `All`, `Afro-Pop`, `Hip-Hop`, `Amapiano`, `Dancehall`, `Reggae`, `Gospel`, and `Acoustic`.
- **"FIND SOMETHING NEW" Section**: 4 discovery tracks with cover art, titles, artists, and 3-dots popup options menu (`Play`, `Add to Playlist`, `Like`, `Download Offline`, `Share`, `View Artist`).
- **Sponsored Placements**: High-impact brand cards for local partners (Airtel Money, TNM, Google AI Studio, Lake of Stars).
- **Popular Artists**: Horizontal artist cards with circular avatars, verified badges, and direct `Follow`/`Following` toggle pills.
- **Top 10 Malawi**: Official stream volume podium (#1 Gold, #2 Silver, #3 Bronze, #4-#10) with sequential "Play Top 10" playback.
- **New Releases & Live Updates**: Fresh track releases and live broadcast updates.

### Part 3: Artist Profiles (`ArtistProfileScreen.kt`)
- **Hero Banner**: Stylized acoustic sound waveform vector overlay.
- **Circular Avatar**: Overlapping banner with custom gradients and artist initial/photo.
- **Identity & Verification**: Genuine blue tick badge verified against database records.
- **Stream Milestone Card**: Monthly stream counter with lightning bolt badge and "Reach more fans with a boost. Keep it going!" CTA.
- **Persistent Social Graph**: Real Room DB v5 `artist_follows` table ensuring follow state persists across sessions and device restarts.
- **Highlighted Section**: 2-column square cards with 3-dots menus.
- **Discography List**: Complete uploaded song catalogue with one-tap play, like, and download.

### Part 4: Clean Advertising System (`ZestMediaRepository.kt`, `Models.kt`)
- **Supported Placements**:
  1. `DISCOVER_BANNER`: High-visibility placement on discovery feed.
  2. `SPONSORED_CARD`: Native sponsored content card.
  3. `FEED_INLINE`: In-feed promotional card.
  4. `PLAYER_BANNER`: Clean 320x50 AdMob-style banner inside the now-playing screen.
- **Revenue Accounting & AdMob Integration**:
  - **AdMob Production Ad Unit ID**: `ca-app-pub-1000215601760664/6465692106`
  - **AdMob Application ID**: `ca-app-pub-1000215601760664~6465692106`
  - Real CPM (MWK 850 - MWK 1,200 per 1,000 verified impressions).
  - Real CPC (MWK 120 - MWK 200 per verified click).
  - Immutable impression and click logging with deduplication to prevent fake clicks.

### Part 5: Master Admin Platform Revenue Dashboard (`PlatformRevenueScreen.kt`)
- **Master Admin Protection**: Strictly gated to `chigayochisomo29@gmail.com`.
- **Financial Metrics**:
  - Total Platform Ad Revenue (MWK).
  - Available Withdrawable Balance (MWK).
  - Pending Revenue (MWK).
  - Total Paid Out (MWK).
  - Real Impressions & Valid Clicks counts.
- **Active Campaigns**: Live inspection of budget, spend, CPM, and CPC per advertiser.
- **Transaction Ledger**: Complete audit trail with timestamps, provider references, and status badges.

### Part 6: Mobile Money Payout Engine
- **Supported Destinations**:
  - **Airtel Money**: Phone numbers starting with `099` or `098` (9-10 digits).
  - **TNM Mpamba**: Phone numbers starting with `088` or `031` (9-10 digits).
- **Regulatory Rules**:
  - Minimum withdrawal: MWK 1,000.
  - Withdrawal fee: 1.5% (minimum MWK 50, maximum MWK 1,500).
  - Balance validation: Payouts strictly checked against available funds.
  - Idempotency: Unique UUID idempotency keys to prevent duplicate deductions.
  - Automated ledger entry with provider reference (e.g., `AM-1731149200-842` or `MP-1731149200-194`).

### Part 7: Now Playing Experience (`PersistentBottomSheetPlayer.kt`)
- **Audiomack-Style Layout**:
  - Pill action buttons: `Boost`, `+ Playlist`, `Downloaded` (with orange checkmark), `Share`.
  - Acoustic Waveform visualizer scrub bar with vertical frequency bars (elapsed in orange, remaining in dark slate).
  - High-contrast large white circular Play/Pause button.
  - Audiomod / Equalizer switch ("Stay on").
  - Clean bottom banner ad.
  - Mini player right above bottom navigation.

---

## 3. Database Schema (Room v5 & Supabase)
- **Room Database Entities**:
  - `ArtistFollowEntity`: `(userId, artistId)` composite primary key.
  - `AdCampaignEntity`: `id`, `title`, `description`, `placement`, `cpmMwk`, `cpcMwk`, `budgetMwk`, `spentMwk`, `isActive`.
  - `AdEventLogEntity`: `id`, `campaignId`, `eventType`, `placement`, `userId`, `revenueMwk`, `timestamp`.
  - `PlatformWalletEntity`: `id`, `totalRevenueMwk`, `availableBalanceMwk`, `pendingRevenueMwk`, `totalWithdrawnMwk`, `totalImpressions`, `totalClicks`.
  - `WithdrawalTransactionEntity`: `id`, `recipientEmail`, `destination`, `phoneNumber`, `amountMwk`, `feeMwk`, `netPayoutMwk`, `status`, `providerReference`, `idempotencyKey`, `createdAt`.
- **Supabase Production Migration**: `supabase/schema/advertising_and_revenue_system.sql` with Row Level Security (RLS) policies.

---

## 4. Verification & Deployment Checklist
- [x] Room Database v5 compilation and migration.
- [x] Audio streaming engine with audible playback, seek, repeat, shuffle, and offline caching.
- [x] Top 10 Malawi dynamic ranking.
- [x] Clean advertising network and impressions tracking.
- [x] Mobile Money validation (`099/098` Airtel, `088/031` Mpamba).
- [x] Master admin platform revenue dashboard and withdrawal modal.
- [x] Audiomack-inspired dark UI overhaul across Home, Player, and Artist Profile.

---

## 5. Authentication Repair, Official OTP Email Templates & Google Sign-In

### Repaired Architecture (`SupabaseConfig`, `SupabaseClient`, `SessionManager`, `ZestMediaRepository`, `ZestViewModel`, `AuthScreens`)
- **Genuine Supabase Email OTP Registration:**
  - `initiateEmailSignUpWithOtp` posts directly to Supabase Auth (`POST /auth/v1/signup`) with user metadata (`full_name`, `username`, `role`). Never fabricates or displays local OTP codes and never reports confirmation dispatched unless Supabase confirms `confirmation_sent_at` and non-empty `identities`.
  - `verifyEmailSignUpOtp` validates the user's code directly against `POST /auth/v1/verify` (`type = "signup"` or `"recovery"`), establishes a real authenticated Supabase session (`access_token`, `refresh_token`, `expires_at`), and syncs `public.profiles` + `public.account_settings`.
  - `resendEmailSignupOtp` calls `POST /auth/v1/resend` with a 60-second cooldown and a live 10-minute expiration countdown (`MM:SS`).
  - Unconfirmed password logins detect `email_not_confirmed` (`SupabaseEmailNotConfirmedException`) and route directly to `VerifyOtpScreen` instead of bypassing verification.
- **Official Branded OTP HTML Email Templates (`supabase/templates/`):**
  - `supabase/templates/confirm_signup_otp.html` and `supabase/templates/magic_link_otp.html`.
  - Mobile-responsive dark navy/black layout (`#000000` / `#081022`) with Zest Media's original blue (`#1E78FF` / `#38BDF8`) accent, the untouched official Zest Media Malawi logo (`public/assets/zest-media-logo.png`), dynamic Supabase Go template variables (`{{ .Token }}`, `{{ .Email }}`), and zero emojis.
- **Genuine Google Sign-In (`CredentialManager` + OAuth 2.0 PKCE Redirect Fallback):**
  - Primary native Android path uses Jetpack `CredentialManager` (`GetGoogleIdOption`) with cryptographic nonce (`OAuthPkceHelper.generateNoncePair()`) and exchanges the Google `id_token` via Supabase `POST /auth/v1/token?grant_type=id_token`.
  - Automatic Android browser/Custom Tab OAuth 2.0 PKCE fallback (`${SUPABASE_URL}/auth/v1/authorize?provider=google&redirect_to=zestmedia://auth/callback&code_challenge=...&code_challenge_method=s256`) handled via `MainActivity` intent-filter (`zestmedia://auth/callback`) and `POST /auth/v1/token?grant_type=pkce`.
- **Shared User System, Session Persistence & Private Route Protection:**
  - `supabase/schema/auth_and_profiles_sync.sql` links both Email OTP and Google OAuth sign-ups to `public.profiles` (`auth.users(id)` FK) and `public.account_settings`, preserving existing user records and administrator permissions.
  - `SessionManager` & `ZestMediaRepository.restoreAndValidateSession()` persist and refresh `refresh_token` / `expires_at`, validate `/auth/v1/user`, sign out cleanly via `POST /auth/v1/logout`, and redirect expired/unauthenticated sessions away from private screens (`Profile`, `Settings`, `UploadMusic`, `AdminDashboard`, `CreatorEarnings`, `Insights`, `PlatformRevenue`, `Wallet`, `Downloads`).

### Required External Configuration (AI Studio Secrets & Supabase Dashboard)
1. **AI Studio Secrets (`.env.example` keys):**
   - `SUPABASE_URL`: `https://wzqunphckmivzqucgbvh.supabase.co`
   - `SUPABASE_ANON_KEY`: Your Supabase Project `anon` public key (never `service_role`).
   - `GOOGLE_WEB_CLIENT_ID`: Google Cloud OAuth 2.0 **Web** Client ID (never embed the Google Client Secret in the APK).
2. **Supabase Dashboard -> Authentication:**
   - Enable **Confirm email** under **Email** provider settings and configure a live SMTP provider (e.g. Resend / SendGrid / Brevo / Postmark) with sender domain verified.
   - Paste `supabase/templates/confirm_signup_otp.html` into **Email Templates -> Confirm signup** (and `magic_link_otp.html` into **Magic Link**) with Subject `Your Zest Media Malawi Verification Code` so `{{ .Token }}` delivers the numeric OTP.
   - Upload `public/assets/zest-media-logo.png` to your `artwork` Supabase Storage bucket at `brand/zest-media-logo.png`.
   - Under **Providers -> Google**, enable Google, enter your **Google Web Client ID** and **Google Client Secret** (server-side only in Supabase), and add authorized redirect URI `zestmedia://auth/callback` under **URL Configuration -> Redirect URLs**.
   - Run `supabase/schema/auth_and_profiles_sync.sql` in the Supabase SQL Editor.

---

## 6. Complete Backend & Zero-Secret PayChangu Repair (`v2.3` / `versionCode 5`)

### Zero-Secret PayChangu Architecture
- **No Client Secrets:** `PAYCHANGU_SECRET_KEY`, `sec-test-`, and `sec-live-` are never stored in `BuildConfig`, `.env.example`, or Kotlin client code. Only the public `PAYCHANGU_PUBLIC_KEY` (`pub-test-...` / `pub-live-...`) may optionally be placed in AI Studio Secrets for client reference.
- **Supabase Edge Functions (`supabase/functions/`):**
  - `_shared/paychangu.ts`: Shared PayChangu REST & HMAC-SHA256 verification helpers using `Deno.env.get("PAYCHANGU_SECRET_KEY")` and `Deno.env.get("PAYCHANGU_WEBHOOK_SECRET")`.
  - `paychangu-status`: Public configuration readiness check (`{ configured: boolean, mode: "sandbox" | "live", provider: "paychangu" }`) without exposing secrets.
  - `paychangu-checkout`: Authenticated endpoint creating server-side `payment_transactions` records and returning PayChangu checkout URLs / direct Airtel Money & TNM Mpamba charge responses for `VERIFICATION_BADGE` (MK 3,000) and `VIP_PASS` (MK 2,500).
  - `paychangu-verify`: Server-side verification against `api.paychangu.com/verify-payment/:txRef`; idempotently credits `artist_profiles.is_verified` or `profiles.is_vip` + `payment_transactions` + `platform_wallet`.
  - `payment-webhook`: Verifies PayChangu HMAC-SHA256 `Signature` / `x-paychangu-signature` header using `PAYCHANGU_WEBHOOK_SECRET` and idempotently reconciles payments and payouts.
  - `payout-processor`: Master-admin / creator withdrawal processor validating Mobile Money numbers, deducting `platform_wallet` / artist balances atomically on the server, and dispatching B2C payouts via PayChangu.
  - `account-delete`: Authenticated user self-deletion using `SUPABASE_SERVICE_ROLE_KEY`.

### Permanent Database & Per-User Isolation
- **SQL Migration:** `supabase/schema/complete_backend_repair.sql` defines/hardens `payment_transactions`, `artist_privacy_settings`, `verification_requests`, `user_reports`, `news_articles`, `notifications`, `user_accounts`, and strict RLS + RPC helpers.
- **Client Persistence (`ZestMediaRepository` + `ZestViewModel`):**
  - `syncAllDataFromSupabase()` refreshes catalog, playlists, settings, privacy/notification toggles, artist wallets, verification requests, reports, news, and admin metrics from Supabase on session restore/login.
  - Zero fake fallback wallet balances or cross-artist fallback leaks (`UserProfileScreen`, `CreatorEarningsScreen`, `InsightsScreen`, `SettingsScreen`).
  - Listener VIP Pass upgrades (`SettingsScreen`, `UserProfileScreen`) are gated behind verified PayChangu `VIP_PASS` transactions.

### Deployment & Secret Hygiene Steps
1. Run `supabase/schema/complete_backend_repair.sql` in the Supabase SQL Editor.
2. **Rotate any previously pasted PayChangu secret key** in the PayChangu Dashboard immediately, then set server-side secrets in Supabase:
   - `supabase secrets set PAYCHANGU_SECRET_KEY=<rotated_secret_key> PAYCHANGU_WEBHOOK_SECRET=<webhook_secret> PAYCHANGU_PUBLIC_KEY=<public_key>`
3. Deploy the Edge Functions:
   - `supabase functions deploy paychangu-status paychangu-checkout paychangu-verify payment-webhook payout-processor account-delete`
4. In AI Studio Secrets, configure `SUPABASE_ANON_KEY`, `GOOGLE_WEB_CLIENT_ID`, and optionally `PAYCHANGU_PUBLIC_KEY`.


