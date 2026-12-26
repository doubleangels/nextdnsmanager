# 0011. Share target and profile backup

- Status: Accepted
- Date: 2026-12-15
- Source: D8 and D11

## Context

Users wanted to block a site they're looking at without copying its domain, and to keep a copy of a profile's configuration.

## Decision

Add an `ACTION_SEND` target for text that offers the domains found in it for the denylist or allowlist. Add export and import of a profile as JSON, which restores into a new profile and never overwrites one.

## Consequences

- Shared text is untrusted input and goes through the domain validators.
- Backups contain lists and rewrites but no logs or linked IP token. The app warns that they are still private.
