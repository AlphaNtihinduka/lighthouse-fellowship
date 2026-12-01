// Adds what app.json can't express: settings that depend on the EAS build profile.
//
// Store builds ("store-test", "production") call https://lighthousenapolifellowship.com.
// Only the test APK ("preview") still calls the API over plain HTTP on the VPS IP
// (http://<VPS_IP>:8099), and Android blocks that in release builds unless cleartext
// traffic is allowed, so it is allowed for that profile alone (and for local
// development, where no profile is set). A store build never allows it
// (secrets-and-config-management, AGENTS.md).
const HTTP_PROFILES = [undefined, 'preview', 'development']

module.exports = ({ config }) => {
  const allowHttp = HTTP_PROFILES.includes(process.env.EAS_BUILD_PROFILE)
  return {
    ...config,
    plugins: [...(config.plugins ?? []), ['expo-build-properties', { android: { usesCleartextTraffic: allowHttp } }]],
  }
}
