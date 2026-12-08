// Zest Media Malawi — Public Web App Configuration
// Contains ONLY public non-secret configuration. Never place PayChangu secret keys
// or Supabase service_role keys in client-side web files.
window.ZEST_CONFIG = Object.freeze({
  APP_NAME: "Zest Media Malawi",
  APP_VERSION: "2.6 (Build 8)",
  MASTER_ADMIN_EMAIL: "chigayochisomo29@gmail.com",
  SUPABASE_URL: "https://wzqunphckmivzqucgbvh.supabase.co",
  // Paste your public Supabase Anon Key from Project Settings -> API,
  // or configure it via the Website Connection Modal (stored in browser localStorage).
  SUPABASE_ANON_KEY: "",
  PAYCHANGU_PUBLIC_KEY: "",
  APK_DOWNLOAD_PATH: "./ZestMedia-Malawi.apk"
});
