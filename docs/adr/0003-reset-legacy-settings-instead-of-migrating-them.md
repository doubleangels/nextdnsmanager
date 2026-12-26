# 0003. Reset legacy settings instead of migrating them

- Status: Accepted
- Date: 2026-12-15
- Source: D2

## Context

5.x kept its settings in `security-crypto` encrypted preferences, a deprecated library. Upgrading users have to enter an API key anyway, because the old app had none.

## Decision

Don't migrate. On first start, delete the old preferences, their Keystore key and the Sentry and Firebase caches, and show a one-time upgrade screen that says theme, app lock and error reporting were reset.

## Consequences

- No dependency on `security-crypto` and no migration code to test.
- Users who had app lock on must turn it on again. The upgrade screen tells them.
