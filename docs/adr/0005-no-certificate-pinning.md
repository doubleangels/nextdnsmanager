# 0005. No certificate pinning

- Status: Accepted
- Date: 2026-12-15
- Source: D4

## Context

Pinning NextDNS's certificates would stop an attacker with a trusted but rogue certificate authority. It would also break the app for everyone the day NextDNS rotates a certificate or changes provider, and the app has no channel to ship new pins faster than an update.

## Decision

Use the system certificate authorities only.

## Consequences

- No outage risk from certificate rotation.
- A rogue CA trusted by the phone could intercept traffic. That needs a compromised device or CA, which is out of scope ([SECURITY.md](../../SECURITY.md)).
