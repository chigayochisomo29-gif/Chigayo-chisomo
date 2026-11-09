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
