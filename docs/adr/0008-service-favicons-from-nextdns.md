# 0008. Service favicons from NextDNS

- Status: Accepted, not implemented yet
- Date: 2026-12-15
- Source: D7

## Context

Lists of services, blocklists and log entries are easier to scan with icons. Loading favicons from the sites themselves or a third-party service would tell those parties which services a user looks at.

## Decision

Load favicons from NextDNS's own favicon service, the one the dashboard uses (`favicons.nextdns.io`, format in [API_VERIFICATION.md](../API_VERIFICATION.md)), with a monogram while loading and on failure.

## Consequences

- No new party learns what the user views.
- **Not implemented yet.** The app shows no service icons today. When it does, the privacy policy must list `favicons.nextdns.io`.
