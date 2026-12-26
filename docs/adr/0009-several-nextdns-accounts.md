# 0009. Several NextDNS accounts

- Status: Accepted
- Date: 2026-12-15
- Source: D9, issue #539

## Context

Some users manage family or client accounts. The old app could hold one website session.

## Decision

Support any number of accounts, each with its own key in the vault and its own profiles, switched from the top bar. Switching cancels the old account's work and clears its data before the new one loads. App lock covers the whole app.

## Consequences

- Data never crosses accounts.
- NextDNS can still link accounts managed from the same phone and IP. The FAQ says so rather than promising otherwise.
