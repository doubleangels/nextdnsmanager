# 0008. Service favicons from NextDNS

- Status: Accepted, implemented
- Date: 2026-12-15
- Source: D7

## Context

Lists of services, blocklists and log entries are easier to scan with icons. Loading favicons from the sites themselves or a third-party service would tell those parties which services a user looks at.

## Decision

Load favicons from NextDNS's own favicon service, the one the dashboard uses (`favicons.nextdns.io`, format in [API_VERIFICATION.md](../API_VERIFICATION.md)), with a monogram while loading and on failure.

## Consequences

- No new party learns what the user views.
- Icons show in log rows (with the status as a badge), denylist and allowlist entries and the top domain lists of the Overview.
- The service accepts only the sizes 16, 32 and 48 px and answers `404` when it has no icon. `FaviconUrl` in `:core` builds the URL, and the app keeps the monogram on any failure.
- The loader uses its own HTTP client without the API key interceptor, so the key can't reach the icon host even by mistake. Icons are cached in memory and on disk (8 MB, a week per the service's `Cache-Control`).
- The privacy policy lists `favicons.nextdns.io`.
- Previews and screenshot tests provide no loader and show monograms, so they stay deterministic and need no network.
