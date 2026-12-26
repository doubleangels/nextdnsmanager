# 0001. Native app on the NextDNS API

- Status: Accepted
- Date: 2026-12-15
- Source: Plan A1 to A3

## Context

The 5.x app showed my.nextdns.io in a WebView. It inherited every change to the website, could not work offline or show useful errors, and gave the app the user's password and session cookie. Widgets, shortcuts and a share target were impossible because the app had no data of its own.

## Decision

Rebuild the app natively in Kotlin and Compose on the public NextDNS API, which the dashboard itself uses. Users paste an API key once per account.

## Consequences

- Every screen is ours to design, test and make accessible.
- The app never sees the account password.
- Upgrading users must find and paste an API key, so the upgrade screen explains where it is.
- Account, billing and API key settings are not in the API and stay on the website ([0007](0007-account-settings-on-the-website.md)).
- API changes can break screens, so responses are decoded defensively with fallbacks for unknown values.
