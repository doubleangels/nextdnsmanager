# 0010. Offline state and stored data

- Status: Accepted
- Date: 2026-12-15
- Source: D10

## Context

Showing stale cached statistics as current is misleading, and every cached byte of logs is browsing history on disk.

## Decision

Show a clear offline state instead of a cache. Store only the encrypted profile index (account, profile ID and name) that the widget and shortcuts need when the app isn't running.

## Consequences

- Nothing sensitive at rest beyond the encrypted keys and the index.
- The app is not useful offline, except for the widget and setup help.
