# Security policy

## Reporting a vulnerability

Please report vulnerabilities privately through [GitHub private vulnerability reporting](https://github.com/doubleangels/nextdnsmanager/security/advisories/new). Don't open a public issue.

Include what you can of the following.

- The app version (App settings, About) and where you installed it from.
- The device and Android version.
- What an attacker can do, and the steps or code to reproduce it.

You'll get a reply within a week. Please allow 90 days, or until a fix ships if that's sooner, before you disclose publicly. You'll be credited in the advisory unless you prefer not to be.

Vulnerabilities in NextDNS itself, its API or its website belong with NextDNS, not here.

## Supported versions

Only the latest release on Google Play and GitHub gets security fixes. The last release of the old app, for Android 12L and older and for F-Droid, gets none.

## Security model

NextDNS Manager has no server of its own. It talks to NextDNS over HTTPS with an API key that you paste in. What it protects, in order, is the API key (full control of your NextDNS account), your query logs (your browsing history), your profile settings and the linked IP update token.

| Threat | What the app does |
| --- | --- |
| Other apps on the phone | Only the launcher activity, the share target and the two widget receivers are exported. Links from shortcuts, widgets and shared text are treated as untrusted and validated against your own accounts and profiles. A widget update only touches the app's own widgets. Backups are off, nothing is logged in release builds, and copied hostnames are marked sensitive. |
| Someone holding your phone | Optional app lock with your fingerprint, face or screen lock, which also covers shortcuts and widget links. The app asks again before deleting a profile, clearing logs, changing the log location or signing out. While app lock is on, screenshots and the recent apps preview are blocked. The widget hides profile names while app lock is on, unless you allow them. |
| Your network | HTTPS with the system's certificate authorities and no redirects. The API key is attached only to requests to `api.nextdns.io` and `ipv4.api.nextdns.io`. |
| Malicious or broken server data | Typed decoding with fallbacks for unknown values, a 4 MiB limit on responses, a 64 KiB limit on live log lines, control and bidirectional characters stripped from text, and international domains shown in punycode. |
| Third-party code | No Firebase and no analytics. Sentry is off unless you turn on crash reports. Reports keep only the error type, the scrubbed message, the stack trace and the app version, and the scrubber has unit tests. |
| Supply chain | Exact dependency versions, Gradle dependency verification with checksums, Gradle wrapper validation, OSV-Scanner and secret scanning in CI. |

**Storage.** API keys are encrypted with AES-256-GCM under a key in the Android Keystore, held in StrongBox where the phone has it. The key can only be used while the phone is unlocked. Logs, statistics and catalogs stay in memory and are cleared when you switch profile or account. The only other things on disk are app preferences and a small encrypted list of profile names and IDs that the widget and shortcuts need. If a phone has no working secure storage, keys stay in memory for the session and are never written in plain text.

**Out of scope.** A rooted or otherwise compromised phone, and a compromise of NextDNS's servers beyond what data validation catches.

The full mapping to the [OWASP MASVS](https://mas.owasp.org/MASVS/), with the test or reasoning for each control and the MobSF results, is in [docs/SECURITY_VERIFICATION.md](docs/SECURITY_VERIFICATION.md).
