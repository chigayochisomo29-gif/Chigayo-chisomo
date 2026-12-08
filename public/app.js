(function () {
  "use strict";

  const cfg = window.ZEST_CONFIG || {};
  const LS_URL = "zest_supabase_url";
  const LS_ANON = "zest_supabase_anon_key";
  const LS_PAYCHANGU_PUB = "zest_paychangu_public_key";
  const LS_SESSION = "zest_web_session";

  const state = {
    view: "discover",
    genre: "All",
    search: "",
    songs: [],
    artists: [],
    news: [],
    withdrawals: [],
    wallet: null,
    selectedProvider: "AIRTEL_MONEY",
    currentIndex: -1,
    pendingOtpEmail: "",
    pendingOtpRole: "listener",
    pendingOtpName: "",
    session: null
  };

  function getSupabaseUrl() {
    const saved = (localStorage.getItem(LS_URL) || "").trim();
    return (saved || cfg.SUPABASE_URL || "").replace(/\/+$/, "");
  }

  function getAnonKey() {
    const saved = (localStorage.getItem(LS_ANON) || "").trim();
    return saved || (cfg.SUPABASE_ANON_KEY || "").trim();
  }

  function sanitizePayChanguPublicKey(raw) {
    const val = (raw || "").trim();
    const blocked = ["sec-" + "test-", "sec-" + "live-"];
    if (!val) return "";
    if (blocked.some((prefix) => val.toLowerCase().startsWith(prefix))) {
      throw new Error("Never enter a PayChangu secret key in client config. Keep secret keys in Supabase Edge Function Secrets and enter only pub-test-... or pub-live-....");
    }
    if (!val.toLowerCase().startsWith("pub-test-") && !val.toLowerCase().startsWith("pub-live-")) {
      throw new Error("PayChangu Public Key must start with pub-test- or pub-live-.");
    }
    return val;
  }

  function getPayChanguPublicKey() {
    const saved = (localStorage.getItem(LS_PAYCHANGU_PUB) || "").trim();
    return saved || (cfg.PAYCHANGU_PUBLIC_KEY || "").trim();
  }

  function isJwtKey(k) {
    return Boolean(k && k.startsWith("eyJ") && k.split(".").length === 3 && k.length >= 40);
  }

  function isPublishableKey(k) {
    return Boolean(k && k.startsWith("sb_publishable_") && k.length >= 20);
  }

  function isConfigured() {
    const u = getSupabaseUrl();
    const k = getAnonKey();
    return Boolean(u && (isJwtKey(k) || isPublishableKey(k)));
  }

  function sanitizeHttpUrl(raw) {
    if (!raw || typeof raw !== "string") return "";
    const trimmed = raw.trim();
    if (trimmed.startsWith("./") || trimmed.startsWith("/")) return trimmed;
    try {
      const parsed = new URL(trimmed);
      if (parsed.protocol === "https:" || parsed.protocol === "http:") {
        return parsed.toString();
      }
    } catch (_) {
      return "";
    }
    return "";
  }

  function formatMwk(val) {
    const n = Number(val || 0);
    return "MK " + n.toLocaleString("en-US", { minimumFractionDigits: 2, maximumFractionDigits: 2 });
  }

  function formatTime(sec) {
    if (!Number.isFinite(sec) || sec < 0) return "0:00";
    const m = Math.floor(sec / 60);
    const s = Math.floor(sec % 60);
    return m + ":" + String(s).padStart(2, "0");
  }

  function showGlobalBanner(msg, type) {
    const el = document.getElementById("globalBanner");
    if (!el) return;
    if (!msg) {
      el.classList.add("hidden");
      return;
    }
    el.className = "alert alert-" + (type || "info");
    el.textContent = msg;
    el.classList.remove("hidden");
  }

  function showAuthAlert(msg, type) {
    const el = document.getElementById("authAlert");
    if (!el) return;
    if (!msg) {
      el.classList.add("hidden");
      return;
    }
    el.className = "alert alert-" + (type || "error");
    el.textContent = msg;
    el.classList.remove("hidden");
  }

  function showPayoutAlert(msg, type) {
    const el = document.getElementById("payoutAlert");
    if (!el) return;
    if (!msg) {
      el.classList.add("hidden");
      return;
    }
    el.className = "alert alert-" + (type || "info");
    el.textContent = msg;
    el.classList.remove("hidden");
  }

  function loadSession() {
    try {
      const raw = localStorage.getItem(LS_SESSION);
      if (!raw) return null;
      const parsed = JSON.parse(raw);
      if (parsed && parsed.access_token && parsed.user) {
        return parsed;
      }
    } catch (_) {}
    return null;
  }

  function saveSession(sessionObj) {
    state.session = sessionObj;
    if (sessionObj) {
      localStorage.setItem(LS_SESSION, JSON.stringify(sessionObj));
    } else {
      localStorage.removeItem(LS_SESSION);
    }
    renderAuthUi();
  }

  function authHeaders(extra) {
    const k = getAnonKey();
    const headers = {
      apikey: k,
      "Content-Type": "application/json"
    };
    const token = state.session && state.session.access_token
      ? state.session.access_token
      : (isJwtKey(k) ? k : "");
    if (token) headers.Authorization = "Bearer " + token;
    return Object.assign(headers, extra || {});
  }

  async function apiJson(path, options) {
    if (!isConfigured()) {
      throw new Error("Supabase Anon Key is not configured yet. Click 'Backend Config' to connect.");
    }
    const res = await fetch(getSupabaseUrl() + path, options);
    const text = await res.text();
    let data = {};
    try {
      data = text ? JSON.parse(text) : {};
    } catch (_) {
      data = { message: text };
    }
    if (!res.ok) {
      const msg = data.error || data.msg || data.error_description || data.message || ("HTTP " + res.status);
      const err = new Error(msg);
      err.status = res.status;
      err.payload = data;
      throw err;
    }
    return data;
  }

  // Handle Google OAuth redirect hash (#access_token=...) if returned to website
  async function handleOAuthRedirectIfPresent() {
    if (window.location.hash && window.location.hash.includes("access_token=")) {
      const params = new URLSearchParams(window.location.hash.substring(1));
      const accessToken = params.get("access_token");
      const refreshToken = params.get("refresh_token") || "";
      if (accessToken && isConfigured()) {
        try {
          const user = await apiJson("/auth/v1/user", {
            method: "GET",
            headers: {
              apikey: getAnonKey(),
              Authorization: "Bearer " + accessToken
            }
          });
          saveSession({ access_token: accessToken, refresh_token: refreshToken, user: user });
          await hydrateProfileAndAdminWallet();
          history.replaceState(null, "", window.location.pathname + window.location.search);
          showGlobalBanner("Signed in with Google as " + (user.email || "user") + ".", "success");
        } catch (err) {
          showGlobalBanner("Google sign-in completion failed: " + err.message, "error");
        }
      }
    }
  }

  async function hydrateProfileAndAdminWallet() {
    if (!state.session || !state.session.user) return;
    try {
      const uid = encodeURIComponent(state.session.user.id);
      const profiles = await apiJson("/rest/v1/profiles?id=eq." + uid + "&select=*", {
        method: "GET",
        headers: authHeaders()
      });
      if (Array.isArray(profiles) && profiles.length > 0) {
        state.session.profile = profiles[0];
        saveSession(state.session);
      } else {
        // Ensure canonical profile row exists for first-time web users
        const email = state.session.user.email || "";
        const meta = state.session.user.user_metadata || {};
        const role = email.toLowerCase() === (cfg.MASTER_ADMIN_EMAIL || "").toLowerCase()
          ? "admin"
          : (state.pendingOtpRole || meta.role || "listener");
        await apiJson("/rest/v1/profiles", {
          method: "POST",
          headers: authHeaders({ Prefer: "resolution=merge-duplicates,return=representation" }),
          body: JSON.stringify({
            id: state.session.user.id,
            email: email,
            full_name: meta.full_name || state.pendingOtpName || email.split("@")[0] || "Zest User",
            username: (email.split("@")[0] || "zestuser").replace(/[^a-zA-Z0-9._-]/g, ""),
            role: role,
            is_verified: role === "admin"
          })
        });
      }
    } catch (_) {}

    if (isMasterAdminSession()) {
      await loadAdminFinancials();
    }
  }

  function isMasterAdminSession() {
    if (!state.session || !state.session.user) return false;
    const email = (state.session.user.email || "").toLowerCase();
    const role = (state.session.profile && state.session.profile.role || "").toLowerCase();
    return email === (cfg.MASTER_ADMIN_EMAIL || "").toLowerCase() || role === "admin";
  }

  async function loadCatalog() {
    const statusEl = document.getElementById("statBackendStatus");
    if (!isConfigured()) {
      if (statusEl) statusEl.textContent = "Config Needed";
      showGlobalBanner("Enter your Supabase Public Anon Key via 'Backend Config' to stream live tracks and enable accounts.", "info");
      renderSongs();
      renderCharts();
      renderNews();
      return;
    }

    try {
      if (statusEl) statusEl.textContent = "Syncing...";
      const [songs, artists, news] = await Promise.all([
        apiJson("/rest/v1/songs?approval_status=eq.APPROVED&publication_status=eq.PUBLISHED&select=*&order=plays_count.desc", {
          method: "GET",
          headers: authHeaders()
        }),
        apiJson("/rest/v1/artists?select=*&order=followers_count.desc", {
          method: "GET",
          headers: authHeaders()
        }),
        apiJson("/rest/v1/news_articles?select=*&order=created_at.desc", {
          method: "GET",
          headers: authHeaders()
        }).catch(() => [])
      ]);

      state.songs = Array.isArray(songs) ? songs : [];
      state.artists = Array.isArray(artists) ? artists : [];
      state.news = Array.isArray(news) ? news : [];

      document.getElementById("statSongsCount").textContent = String(state.songs.length);
      document.getElementById("statArtistsCount").textContent = String(state.artists.filter((a) => a.verified).length);
      if (statusEl) statusEl.textContent = "Live";
      showGlobalBanner("", "info");
    } catch (err) {
      if (statusEl) statusEl.textContent = "Offline";
      showGlobalBanner("Could not reach Supabase catalog: " + err.message, "error");
    }
    renderGenreChips();
    renderSongs();
    renderCharts();
    renderNews();
  }

  function filteredSongs() {
    const q = state.search.trim().toLowerCase();
    return state.songs.filter((s) => {
      const genreOk = state.genre === "All" || String(s.genre || "").toLowerCase() === state.genre.toLowerCase();
      if (!genreOk) return false;
      if (!q) return true;
      return (
        String(s.title || "").toLowerCase().includes(q) ||
        String(s.artist_name || "").toLowerCase().includes(q) ||
        String(s.genre || "").toLowerCase().includes(q)
      );
    });
  }

  function renderGenreChips() {
    const wrap = document.getElementById("genreChips");
    if (!wrap) return;
    wrap.textContent = "";
    const genres = ["All"];
    state.songs.forEach((s) => {
      if (s.genre && !genres.includes(s.genre)) genres.push(s.genre);
    });
    genres.slice(0, 7).forEach((g) => {
      const btn = document.createElement("button");
      btn.type = "button";
      btn.className = "chip" + (state.genre === g ? " active" : "");
      btn.textContent = g;
      btn.addEventListener("click", () => {
        state.genre = g;
        renderGenreChips();
        renderSongs();
      });
      wrap.appendChild(btn);
    });
  }

  function renderSongs() {
    const grid = document.getElementById("songsGrid");
    if (!grid) return;
    grid.textContent = "";
    const list = filteredSongs();
    if (list.length === 0) {
      const empty = document.createElement("div");
      empty.className = "card";
      empty.style.gridColumn = "1 / -1";
      empty.textContent = isConfigured()
        ? "No published tracks matched your filter."
        : "Connect Supabase Anon Key in Backend Config to view and stream published Malawian tracks.";
      grid.appendChild(empty);
      return;
    }

    list.forEach((song) => {
      const card = document.createElement("article");
      const activeSong = state.currentIndex >= 0 ? state.songs[state.currentIndex] : null;
      const isPlaying = activeSong && activeSong.id === song.id;
      card.className = "card song-card" + (isPlaying ? " playing" : "");
      card.addEventListener("click", () => playSongById(song.id));

      const coverWrap = document.createElement("div");
      coverWrap.className = "cover-wrap";
      const safeCover = sanitizeHttpUrl(song.cover_url);
      if (safeCover) {
        const img = document.createElement("img");
        img.src = safeCover;
        img.alt = (song.title || "Track") + " artwork";
        coverWrap.appendChild(img);
      } else {
        const fallback = document.createElement("div");
        fallback.className = "cover-fallback";
        fallback.textContent = (song.title || "Z").slice(0, 1).toUpperCase();
        coverWrap.appendChild(fallback);
      }

      const meta = document.createElement("div");
      meta.className = "song-meta";
      const title = document.createElement("h3");
      title.textContent = song.title || "Untitled Track";
      const artist = document.createElement("p");
      artist.textContent = song.artist_name || "Malawian Artist";
      meta.appendChild(title);
      meta.appendChild(artist);

      const footer = document.createElement("div");
      footer.className = "song-footer";
      const badge = document.createElement("span");
      badge.className = "badge badge-blue";
      badge.textContent = song.genre || "Afro-Pop";
      const plays = document.createElement("span");
      plays.textContent = Number(song.plays_count || 0).toLocaleString() + " plays";
      footer.appendChild(badge);
      footer.appendChild(plays);

      card.appendChild(coverWrap);
      card.appendChild(meta);
      card.appendChild(footer);
      grid.appendChild(card);
    });
  }

  function renderCharts() {
    const listEl = document.getElementById("chartsList");
    if (!listEl) return;
    listEl.textContent = "";
    const top = state.songs.slice(0, 20);
    if (top.length === 0) {
      const empty = document.createElement("div");
      empty.className = "card";
      empty.textContent = "Top charts will appear once tracks load from Supabase.";
      listEl.appendChild(empty);
      return;
    }

    top.forEach((song, idx) => {
      const row = document.createElement("div");
      row.className = "chart-row";

      const left = document.createElement("div");
      left.className = "chart-left";
      const rank = document.createElement("div");
      rank.className = "chart-rank";
      rank.textContent = "#" + (idx + 1);

      const info = document.createElement("div");
      info.style.minWidth = "0";
      const t = document.createElement("div");
      t.style.fontWeight = "700";
      t.textContent = song.title || "Untitled";
      const a = document.createElement("div");
      a.className = "section-sub";
      a.textContent = (song.artist_name || "Artist") + " - " + Number(song.plays_count || 0).toLocaleString() + " plays";
      info.appendChild(t);
      info.appendChild(a);

      left.appendChild(rank);
      left.appendChild(info);

      const playBtn = document.createElement("button");
      playBtn.type = "button";
      playBtn.className = "btn btn-primary btn-sm";
      playBtn.textContent = "Play";
      playBtn.addEventListener("click", () => playSongById(song.id));

      row.appendChild(left);
      row.appendChild(playBtn);
      listEl.appendChild(row);
    });
  }

  function renderNews() {
    const grid = document.getElementById("newsGrid");
    if (!grid) return;
    grid.textContent = "";
    if (state.news.length === 0) {
      const card = document.createElement("div");
      card.className = "card";
      const h = document.createElement("h3");
      h.textContent = "Zest Media Malawi Web & Android Ecosystem";
      const p = document.createElement("p");
      p.className = "section-sub";
      p.style.marginTop = "6px";
      p.textContent = "Syncs live with your Android app catalog, Supabase Auth, and PayChangu mobile money payouts.";
      card.appendChild(h);
      card.appendChild(p);
      grid.appendChild(card);
      return;
    }

    state.news.forEach((item) => {
      const card = document.createElement("article");
      card.className = "card";
      const badge = document.createElement("span");
      badge.className = "badge badge-blue";
      badge.textContent = item.category || "Malawi Music";
      const title = document.createElement("h3");
      title.style.marginTop = "10px";
      title.textContent = item.title || "News Update";
      const summary = document.createElement("p");
      summary.className = "section-sub";
      summary.style.marginTop = "8px";
      summary.textContent = item.summary || item.content || "";
      card.appendChild(badge);
      card.appendChild(title);
      card.appendChild(summary);
      grid.appendChild(card);
    });
  }

  // Audio Player
  const audioEl = document.getElementById("audioElement");
  const playerBar = document.getElementById("playerBar");
  const playerToggleBtn = document.getElementById("playerToggleBtn");
  const playerSeek = document.getElementById("playerSeek");

  async function playSongById(songId) {
    const idx = state.songs.findIndex((s) => s.id === songId);
    if (idx < 0) return;
    const song = state.songs[idx];
    const safeAudio = sanitizeHttpUrl(song.audio_url);
    if (!safeAudio) {
      showGlobalBanner("This track does not have a valid streaming URL yet.", "error");
      return;
    }

    state.currentIndex = idx;
    playerBar.classList.remove("hidden");
    document.getElementById("playerTitle").textContent = song.title || "Untitled";
    document.getElementById("playerArtist").textContent = song.artist_name || "Malawian Artist";
    const safeCover = sanitizeHttpUrl(song.cover_url);
    document.getElementById("playerThumb").src = safeCover || "./assets/zest-media-logo.png";

    audioEl.src = safeAudio;
    audioEl.play().catch(() => {});
    playerToggleBtn.textContent = "Pause";
    renderSongs();

    if (isConfigured()) {
      apiJson("/rest/v1/rpc/increment_song_play", {
        method: "POST",
        headers: authHeaders(),
        body: JSON.stringify({ p_song_id: song.id })
      }).then((res) => {
        if (res && typeof res.plays_count === "number") {
          song.plays_count = res.plays_count;
          renderSongs();
        }
      }).catch(() => {});
    }
  }

  playerToggleBtn.addEventListener("click", () => {
    if (audioEl.paused) {
      audioEl.play().catch(() => {});
      playerToggleBtn.textContent = "Pause";
    } else {
      audioEl.pause();
      playerToggleBtn.textContent = "Play";
    }
  });

  document.getElementById("playerNextBtn").addEventListener("click", () => {
    if (state.songs.length === 0) return;
    const next = (state.currentIndex + 1) % state.songs.length;
    playSongById(state.songs[next].id);
  });

  document.getElementById("playerPrevBtn").addEventListener("click", () => {
    if (state.songs.length === 0) return;
    const prev = (state.currentIndex - 1 + state.songs.length) % state.songs.length;
    playSongById(state.songs[prev].id);
  });

  audioEl.addEventListener("timeupdate", () => {
    const dur = audioEl.duration || 0;
    const cur = audioEl.currentTime || 0;
    document.getElementById("playerCurrentTime").textContent = formatTime(cur);
    document.getElementById("playerDuration").textContent = formatTime(dur);
    if (dur > 0) {
      playerSeek.value = String(Math.round((cur / dur) * 100));
    }
  });

  playerSeek.addEventListener("input", () => {
    const dur = audioEl.duration || 0;
    if (dur > 0) {
      audioEl.currentTime = (Number(playerSeek.value) / 100) * dur;
    }
  });

  // Navigation
  function switchView(viewName) {
    state.view = viewName;
    ["discover", "charts", "news", "wallet"].forEach((v) => {
      document.getElementById("view-" + v).classList.toggle("hidden", v !== viewName);
    });
    document.querySelectorAll(".nav-btn[data-view]").forEach((btn) => {
      btn.classList.toggle("active", btn.getAttribute("data-view") === viewName);
    });
    if (viewName === "wallet" && isMasterAdminSession()) {
      loadAdminFinancials();
    }
  }

  document.querySelectorAll(".nav-btn[data-view]").forEach((btn) => {
    btn.addEventListener("click", () => switchView(btn.getAttribute("data-view")));
  });

  // Auth UI & Modal
  function openAuthModal(tab) {
    showAuthAlert("", "");
    document.getElementById("authModal").classList.remove("hidden");
    switchAuthTab(tab || "signin");
  }

  function closeAuthModal() {
    document.getElementById("authModal").classList.add("hidden");
  }

  function switchAuthTab(mode) {
    const isSignIn = mode === "signin";
    const isSignUp = mode === "signup";
    const isOtp = mode === "otp";

    document.getElementById("tabSignInBtn").classList.toggle("active", isSignIn);
    document.getElementById("tabSignUpBtn").classList.toggle("active", isSignUp);
    document.getElementById("signInForm").classList.toggle("hidden", !isSignIn);
    document.getElementById("signUpForm").classList.toggle("hidden", !isSignUp);
    document.getElementById("verifyOtpForm").classList.toggle("hidden", !isOtp);
  }

  function renderAuthUi() {
    const openBtn = document.getElementById("openAuthBtn");
    const signedOutCard = document.getElementById("walletSignedOutCard");
    const signedInArea = document.getElementById("walletSignedInArea");
    const adminWalletCard = document.getElementById("adminWalletCard");
    const adminPayoutSection = document.getElementById("adminPayoutSection");

    if (!state.session || !state.session.user) {
      openBtn.textContent = "Sign In / Sign Up";
      signedOutCard.classList.remove("hidden");
      signedInArea.classList.add("hidden");
      return;
    }

    const user = state.session.user;
    const profile = state.session.profile || {};
    const name = profile.full_name || (user.user_metadata && user.user_metadata.full_name) || user.email || "Zest Member";
    const isAdmin = isMasterAdminSession();
    const roleLabel = isAdmin ? "MASTER ADMIN" : String(profile.role || "listener").toUpperCase();

    openBtn.textContent = name.split(" ")[0] + " (" + roleLabel + ")";
    signedOutCard.classList.add("hidden");
    signedInArea.classList.remove("hidden");

    document.getElementById("profileName").textContent = name;
    document.getElementById("profileEmail").textContent = user.email || "";
    document.getElementById("profileRoleBadge").textContent = roleLabel;

    adminWalletCard.classList.toggle("hidden", !isAdmin);
    adminPayoutSection.classList.toggle("hidden", !isAdmin);
  }

  // Sign In
  document.getElementById("signInForm").addEventListener("submit", async (e) => {
    e.preventDefault();
    showAuthAlert("", "");
    const email = document.getElementById("signInEmail").value.trim().toLowerCase();
    const password = document.getElementById("signInPassword").value;
    const btn = document.getElementById("signInSubmitBtn");
    btn.disabled = true;
    try {
      const data = await apiJson("/auth/v1/token?grant_type=password", {
        method: "POST",
        headers: { apikey: getAnonKey(), "Content-Type": "application/json" },
        body: JSON.stringify({ email, password })
      });
      saveSession(data);
      await hydrateProfileAndAdminWallet();
      closeAuthModal();
      showGlobalBanner("Signed in as " + email + ".", "success");
    } catch (err) {
      const msg = String(err.message || "");
      if (msg.toLowerCase().includes("email not confirmed") || (err.payload && err.payload.error_code === "email_not_confirmed")) {
        state.pendingOtpEmail = email;
        document.getElementById("otpTargetEmail").textContent = email;
        switchAuthTab("otp");
        showAuthAlert("Your email is not verified yet. Enter the verification code or click Resend OTP.", "info");
      } else {
        showAuthAlert(msg, "error");
      }
    } finally {
      btn.disabled = false;
    }
  });

  // Sign Up + Email OTP
  document.getElementById("signUpForm").addEventListener("submit", async (e) => {
    e.preventDefault();
    showAuthAlert("", "");
    const fullName = document.getElementById("signUpName").value.trim();
    const email = document.getElementById("signUpEmail").value.trim().toLowerCase();
    const password = document.getElementById("signUpPassword").value;
    const role = document.getElementById("signUpRole").value;
    const btn = document.getElementById("signUpSubmitBtn");

    if (fullName.length < 2) {
      showAuthAlert("Please enter your full name or stage name.", "error");
      return;
    }
    if (password.length < 6) {
      showAuthAlert("Password must be at least 6 characters.", "error");
      return;
    }

    btn.disabled = true;
    try {
      const data = await apiJson("/auth/v1/signup", {
        method: "POST",
        headers: { apikey: getAnonKey(), "Content-Type": "application/json" },
        body: JSON.stringify({
          email,
          password,
          data: {
            full_name: fullName,
            username: email.split("@")[0].replace(/[^a-zA-Z0-9._-]/g, "") || "zestuser",
            role
          }
        })
      });

      if (data.access_token && data.user) {
        saveSession(data);
        await hydrateProfileAndAdminWallet();
        closeAuthModal();
        showGlobalBanner("Account created and signed in!", "success");
        return;
      }

      const identities = Array.isArray(data.identities) ? data.identities : (data.user && Array.isArray(data.user.identities) ? data.user.identities : []);
      if (identities.length === 0) {
        showAuthAlert("An account with this email already exists. Please sign in instead.", "error");
        return;
      }

      state.pendingOtpEmail = email;
      state.pendingOtpRole = role;
      state.pendingOtpName = fullName;
      document.getElementById("otpTargetEmail").textContent = email;
      switchAuthTab("otp");
      showAuthAlert("Verification code sent to " + email + ". Check your inbox.", "success");
    } catch (err) {
      showAuthAlert(err.message || "Could not create account.", "error");
    } finally {
      btn.disabled = false;
    }
  });

  // Verify Email OTP
  document.getElementById("verifyOtpForm").addEventListener("submit", async (e) => {
    e.preventDefault();
    showAuthAlert("", "");
    const token = document.getElementById("otpCodeInput").value.trim();
    const btn = document.getElementById("verifyOtpSubmitBtn");
    btn.disabled = true;
    try {
      const data = await apiJson("/auth/v1/verify", {
        method: "POST",
        headers: { apikey: getAnonKey(), "Content-Type": "application/json" },
        body: JSON.stringify({
          email: state.pendingOtpEmail,
          token,
          type: "signup"
        })
      });
      saveSession(data);
      await hydrateProfileAndAdminWallet();
      closeAuthModal();
      showGlobalBanner("Email verified! Welcome to Zest Media Malawi.", "success");
    } catch (err) {
      showAuthAlert(err.message || "Invalid or expired verification code.", "error");
    } finally {
      btn.disabled = false;
    }
  });

  document.getElementById("resendOtpBtn").addEventListener("click", async () => {
    if (!state.pendingOtpEmail) return;
    try {
      await apiJson("/auth/v1/resend", {
        method: "POST",
        headers: { apikey: getAnonKey(), "Content-Type": "application/json" },
        body: JSON.stringify({ type: "signup", email: state.pendingOtpEmail })
      });
      showAuthAlert("A fresh verification code was sent to " + state.pendingOtpEmail + ".", "success");
    } catch (err) {
      showAuthAlert(err.message || "Could not resend OTP.", "error");
    }
  });

  document.getElementById("backToAuthBtn").addEventListener("click", () => switchAuthTab("signup"));

  function startGoogleOAuth() {
    if (!isConfigured()) {
      showAuthAlert("Configure Supabase URL & Anon Key first.", "error");
      return;
    }
    const redirectTo = encodeURIComponent(window.location.origin + window.location.pathname);
    window.location.href = getSupabaseUrl() + "/auth/v1/authorize?provider=google&redirect_to=" + redirectTo;
  }

  document.getElementById("googleOAuthSignInBtn").addEventListener("click", startGoogleOAuth);
  document.getElementById("googleOAuthSignUpBtn").addEventListener("click", startGoogleOAuth);

  document.getElementById("signOutBtn").addEventListener("click", () => {
    saveSession(null);
    showGlobalBanner("Signed out.", "info");
  });

  // Master Admin PayChangu Wallet & Withdrawals
  async function loadAdminFinancials() {
    if (!isMasterAdminSession() || !isConfigured()) return;
    try {
      const [wallets, txs] = await Promise.all([
        apiJson("/rest/v1/platform_wallet?id=eq.MAIN_PLATFORM_WALLET&select=*", {
          method: "GET",
          headers: authHeaders()
        }),
        apiJson("/rest/v1/withdrawal_transactions?select=*&order=created_at.desc&limit=15", {
          method: "GET",
          headers: authHeaders()
        })
      ]);

      if (Array.isArray(wallets) && wallets.length > 0) {
        state.wallet = wallets[0];
        document.getElementById("adminAvailableBalance").textContent = formatMwk(state.wallet.available_balance_mwk);
        document.getElementById("adminWalletBreakdown").textContent =
          "Pending: " + formatMwk(state.wallet.pending_revenue_mwk) +
          " | Withdrawn: " + formatMwk(state.wallet.total_withdrawn_mwk);
      }

      state.withdrawals = Array.isArray(txs) ? txs : [];
      renderWithdrawals();
    } catch (err) {
      showPayoutAlert("Could not load admin wallet: " + err.message, "error");
    }
  }

  function renderWithdrawals() {
    const list = document.getElementById("withdrawalsList");
    if (!list) return;
    list.textContent = "";
    if (state.withdrawals.length === 0) {
      const p = document.createElement("p");
      p.className = "section-sub";
      p.textContent = "No platform withdrawals recorded yet.";
      list.appendChild(p);
      return;
    }

    state.withdrawals.forEach((tx) => {
      const row = document.createElement("div");
      row.className = "chart-row";

      const left = document.createElement("div");
      left.style.minWidth = "0";
      const title = document.createElement("div");
      title.style.fontWeight = "700";
      title.style.fontSize = "13px";
      title.textContent = (tx.destination === "TNM_MPAMBA" ? "TNM Mpamba" : "Airtel Money") + " - " + formatMwk(tx.amount_mwk);

      const meta = document.createElement("div");
      meta.className = "section-sub";
      meta.textContent = (tx.phone_number || "") + " | Ref: " + (tx.external_reference || tx.provider_reference || "");

      left.appendChild(title);
      left.appendChild(meta);

      const right = document.createElement("div");
      right.style.display = "flex";
      right.style.alignItems = "center";
      right.style.gap = "8px";

      const badge = document.createElement("span");
      const st = String(tx.status || "PROCESSING").toUpperCase();
      badge.className = "badge " + (st === "COMPLETED" ? "badge-green" : st === "FAILED" ? "badge-red" : "badge-amber");
      badge.textContent = st;
      right.appendChild(badge);

      if (st === "PROCESSING" || st === "PENDING") {
        const verifyBtn = document.createElement("button");
        verifyBtn.type = "button";
        verifyBtn.className = "btn btn-outline btn-sm";
        verifyBtn.textContent = "Verify";
        verifyBtn.addEventListener("click", () => verifyPayoutRef(tx.external_reference || tx.provider_reference));
        right.appendChild(verifyBtn);
      }

      row.appendChild(left);
      row.appendChild(right);
      list.appendChild(row);
    });
  }

  async function verifyPayoutRef(referenceId) {
    if (!referenceId) return;
    showPayoutAlert("Checking PayChangu payout status for " + referenceId + "...", "info");
    try {
      const res = await apiJson("/functions/v1/payout-processor", {
        method: "POST",
        headers: authHeaders(),
        body: JSON.stringify({
          admin_action: "VERIFY_PAYOUT",
          wallet_type: "PLATFORM",
          reference_id: referenceId,
          charge_id: referenceId
        })
      });
      showPayoutAlert(res.message || ("Status: " + res.status), res.verified ? "success" : "info");
      await loadAdminFinancials();
    } catch (err) {
      showPayoutAlert("Verification failed: " + err.message, "error");
    }
  }

  document.getElementById("checkGatewayBtn").addEventListener("click", async () => {
    const out = document.getElementById("gatewayStatusText");
    const pubKey = getPayChanguPublicKey();
    const pubLabel = pubKey
      ? (pubKey.toLowerCase().startsWith("pub-live-") ? "Public Key: Live" : "Public Key: Test")
      : "Public Key: Optional/Not set";
    out.textContent = "Checking PayChangu Edge Function (" + pubLabel + ")...";
    try {
      const res = await apiJson("/functions/v1/paychangu-status", {
        method: "POST",
        headers: authHeaders(),
        body: "{}"
      });
      out.textContent = (res.message || ("Connected (" + (res.mode || "live") + ")")) + " • " + pubLabel;
    } catch (err) {
      out.textContent = "Gateway check error: " + err.message + " (" + pubLabel + ")";
    }
  });

  document.getElementById("provAirtelBtn").addEventListener("click", () => {
    state.selectedProvider = "AIRTEL_MONEY";
    document.getElementById("provAirtelBtn").className = "provider-btn active-airtel";
    document.getElementById("provTnmBtn").className = "provider-btn";
  });

  document.getElementById("provTnmBtn").addEventListener("click", () => {
    state.selectedProvider = "TNM_MPAMBA";
    document.getElementById("provTnmBtn").className = "provider-btn active-tnm";
    document.getElementById("provAirtelBtn").className = "provider-btn";
  });

  document.getElementById("platformPayoutForm").addEventListener("submit", async (e) => {
    e.preventDefault();
    showPayoutAlert("", "");
    const phone = document.getElementById("payoutPhoneInput").value.trim().replace(/[\s-]/g, "");
    const recipientName = document.getElementById("payoutNameInput").value.trim();
    const amountMwk = Number(document.getElementById("payoutAmountInput").value);
    const btn = document.getElementById("payoutSubmitBtn");

    const feeMwk = Math.min(1500, Math.max(50, Math.round(amountMwk * 0.015)));
    const netPayoutMwk = Math.max(100, amountMwk - feeMwk);
    const prefix = state.selectedProvider === "TNM_MPAMBA" ? "PC-MP" : "PC-AM";
    const refId = prefix + "-" + Date.now();
    const idemp = "WEB_PLAT_" + Date.now() + "_" + Math.floor(Math.random() * 9000 + 1000);

    btn.disabled = true;
    try {
      const res = await apiJson("/functions/v1/payout-processor", {
        method: "POST",
        headers: authHeaders(),
        body: JSON.stringify({
          admin_action: "INITIATE_PLATFORM_PAYOUT",
          wallet_type: "PLATFORM",
          destination: state.selectedProvider,
          phone_number: phone,
          amount_mwk: amountMwk,
          fee_mwk: feeMwk,
          net_payout_mwk: netPayoutMwk,
          recipient_name: recipientName,
          recipient_email: state.session.user.email,
          reference_id: refId,
          idempotency_key: idemp
        })
      });
      showPayoutAlert(res.message || "Disbursement initiated via PayChangu.", "success");
      await loadAdminFinancials();
    } catch (err) {
      showPayoutAlert(err.message || "PayChangu payout failed.", "error");
    } finally {
      btn.disabled = false;
    }
  });

  async function startPayChanguCheckout(purpose) {
    if (!state.session || !state.session.user) {
      openAuthModal("signin");
      return;
    }
    const profile = state.session.profile || {};
    const fullName = profile.full_name || state.session.user.email || "Zest Member";
    try {
      const res = await apiJson("/functions/v1/paychangu-checkout", {
        method: "POST",
        headers: authHeaders(),
        body: JSON.stringify({
          type: "standard_checkout",
          purpose,
          full_name: fullName,
          tx_ref: "ZEST-WEB-" + Date.now()
        })
      });
      const safeCheckout = sanitizeHttpUrl(res.checkout_url);
      if (safeCheckout) {
        window.open(safeCheckout, "_blank", "noopener,noreferrer");
      } else {
        showGlobalBanner("Checkout created, but URL was invalid.", "error");
      }
    } catch (err) {
      showGlobalBanner("PayChangu checkout failed: " + err.message, "error");
    }
  }

  document.getElementById("buyVipBtn").addEventListener("click", () => startPayChanguCheckout("VIP_PASS"));
  document.getElementById("buyBadgeBtn").addEventListener("click", () => startPayChanguCheckout("VERIFICATION_BADGE"));
  document.getElementById("refreshWithdrawalsBtn").addEventListener("click", loadAdminFinancials);

  // Setup Modal
  document.getElementById("openSetupBtn").addEventListener("click", () => {
    document.getElementById("setupUrlInput").value = getSupabaseUrl();
    document.getElementById("setupAnonKeyInput").value = getAnonKey();
    const pcInput = document.getElementById("setupPayChanguKeyInput");
    if (pcInput) pcInput.value = getPayChanguPublicKey();
    document.getElementById("setupModal").classList.remove("hidden");
  });

  document.getElementById("closeSetupModalBtn").addEventListener("click", () => {
    document.getElementById("setupModal").classList.add("hidden");
  });

  document.getElementById("setupForm").addEventListener("submit", async (e) => {
    e.preventDefault();
    const pcInput = document.getElementById("setupPayChanguKeyInput");
    try {
      const cleanAnon = document.getElementById("setupAnonKeyInput").value.trim();
      if (cleanAnon.toLowerCase().startsWith("sb_secret_")) {
        throw new Error("Never enter a Supabase secret key (sb_secret_...) in the website. Use your public Anon or Publishable key.");
      }
      const cleanPcKey = pcInput ? sanitizePayChanguPublicKey(pcInput.value) : "";
      localStorage.setItem(LS_URL, document.getElementById("setupUrlInput").value.trim().replace(/\/+$/, ""));
      localStorage.setItem(LS_ANON, cleanAnon);
      if (cleanPcKey) {
        localStorage.setItem(LS_PAYCHANGU_PUB, cleanPcKey);
      } else {
        localStorage.removeItem(LS_PAYCHANGU_PUB);
      }
      document.getElementById("setupModal").classList.add("hidden");
      showGlobalBanner("Backend configuration saved.", "success");
      await loadCatalog();
      if (state.session) await hydrateProfileAndAdminWallet();
    } catch (err) {
      showGlobalBanner(err.message, "error");
    }
  });

  // Wiring modal buttons & search
  document.getElementById("openAuthBtn").addEventListener("click", () => {
    if (state.session) {
      switchView("wallet");
    } else {
      openAuthModal("signin");
    }
  });
  document.getElementById("heroCreateAccountBtn").addEventListener("click", () => openAuthModal("signup"));
  document.getElementById("walletOpenAuthBtn").addEventListener("click", () => openAuthModal("signin"));
  document.getElementById("closeAuthModalBtn").addEventListener("click", closeAuthModal);
  document.getElementById("tabSignInBtn").addEventListener("click", () => switchAuthTab("signin"));
  document.getElementById("tabSignUpBtn").addEventListener("click", () => switchAuthTab("signup"));
  document.getElementById("heroPlayAllBtn").addEventListener("click", () => {
    if (state.songs.length > 0) playSongById(state.songs[0].id);
  });
  document.getElementById("searchInput").addEventListener("input", (e) => {
    state.search = e.target.value || "";
    renderSongs();
  });
  document.getElementById("refreshCatalogBtn").addEventListener("click", loadCatalog);
  document.getElementById("refreshChartsBtn").addEventListener("click", loadCatalog);

  // Boot
  state.session = loadSession();
  renderAuthUi();
  handleOAuthRedirectIfPresent().then(async () => {
    await loadCatalog();
    if (state.session) await hydrateProfileAndAdminWallet();
  });
})();
