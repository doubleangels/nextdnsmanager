# 0007. Account settings on the website

- Status: Accepted
- Date: 2026-12-15
- Source: D6

## Context

The NextDNS API has no endpoints for email, password, two-factor authentication, billing or API keys.

## Decision

Open `my.nextdns.io/account` in the browser for those.

## Consequences

- No fragile scraping of the website.
- Users leave the app for account tasks, which are rare.
