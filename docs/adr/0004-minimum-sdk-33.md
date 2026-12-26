# 0004. Minimum SDK 33

- Status: Accepted
- Date: 2026-12-15
- Source: D3

## Context

5.x supported Android 12L (API 32). Android 13 adds per-app language, `setRecentsScreenshotEnabled` (which closes S5, the dashboard visible in recent apps) and the newer permission model.

## Decision

Raise `minSdk` to 33. Phones on Android 12L and older stay on the last 5.x release.

## Consequences

- Less version-specific code and no compatibility libraries for these features.
- A small share of users lose updates. The FAQ explains why.
