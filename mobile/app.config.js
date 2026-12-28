// Adds what app.json can't express: settings that depend on the build.
//
// Store builds ("store-test", "production") call https://lighthousenapolifellowship.com.
// Only the test APK ("preview") still calls the API over plain HTTP on the VPS IP
// (http://<VPS_IP>:8099), and Android blocks that in release builds unless cleartext
// traffic is allowed, so it is allowed for that profile alone (and for local
// development, where no profile is set). A store build never allows it
// (secrets-and-config-management, AGENTS.md).
//
// The web version (PWA) is served at https://lighthousenapolifellowship.com/app/:
// `npm run build:pwa` sets WEB_BASE_URL=/app so every asset path starts with /app.
// Phone builds never set it.
const HTTP_PROFILES = [undefined, 'preview', 'development']

module.exports = ({ config }) => {
  const allowHttp = HTTP_PROFILES.includes(process.env.EAS_BUILD_PROFILE)
  const webBaseUrl = process.env.WEB_BASE_URL
  return {
    ...config,
    web: { ...config.web, output: 'single', name: 'Lighthouse Fellowship', shortName: 'Lighthouse' },
    experiments: { ...config.experiments, ...(webBaseUrl ? { baseUrl: webBaseUrl } : {}) },
    plugins: [...(config.plugins ?? []), ['expo-build-properties', { android: { usesCleartextTraffic: allowHttp } }]],
  }
}
