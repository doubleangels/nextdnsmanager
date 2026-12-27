# Product

<!-- impeccable:product-schema 1 -->

## Platform

android

## Users

Privacy-minded people who own a NextDNS account. They open the app on their phone in short sessions to see what their network is doing, block or allow a domain, and check that protection is working. Some manage more than one account or profile, but the main user is the account owner looking after their own setup.

## Product Purpose

NextDNS Manager is an open-source Android app for managing a NextDNS account through the NextDNS API. It covers statistics, query logs, the denylist and allowlist, blocklists, security, privacy, parental control, setup and profile settings. Success means the user never needs to open the NextDNS website on their phone.

## Positioning

Three things together, which the NextDNS website on a phone cannot offer:

- **Fast and phone-native.** Quick actions from logs and the Overview, home screen widgets, shortcuts, share-to-block and on-device alerts.
- **Private by design.** No server of its own, no analytics or tracking, the API key encrypted with a hardware-backed key, and source code anyone can check.
- **Complete coverage.** Every NextDNS feature in one place.

## Operating Context

Used on Android phones, tablets and foldables, often for a minute at a time: a glance at the Overview, a tap on a log entry, a widget check. Users also arrive from the share sheet (blocking a link's domain), from shortcuts, and from notifications (summaries, watched domains, Private DNS warnings).

## Capabilities and Constraints

- Android 13 (API 33) and newer only. Jetpack Compose with Material 3.
- Talks only to the NextDNS API. Account and billing settings stay on the NextDNS website, which the app opens in the browser.
- The app cannot turn Android's Private DNS on or off. It shows whether Private DNS uses the user's profile.
- Several accounts, each with its own API key. Viewers on shared profiles get read-only screens.
- Background alerts need the API key, so they wait while app lock is on.
- Optional crash reports through Sentry, off by default.

## Brand Commitments

- **Unofficial.** The app is independent and must never look like an official NextDNS product or use NextDNS branding.
- **Material You colours.** Main colours follow the user's wallpaper (dynamic colour). Red always means blocked and errors, in every theme.

## Evidence on Hand

- Feature list, FAQ and install notes: `README.md`.
- Privacy policy text: `docs/PRIVACY_POLICY.md`.
- Play Store listing notes: `docs/PLAY_STORE.md`.
- Screenshot references for every main screen: `app/src/screenshotTestDebug/reference/`.
- No testimonials, ratings, download counts or press are recorded here. Do not invent any.

## Product Principles

1. **Faster than the website.** Every common job (check stats, block, allow, see why something was blocked) takes as few taps as possible.
2. **Private by default.** Nothing leaves the phone except requests to NextDNS. New features keep data on the device.
3. **Nothing missing.** If NextDNS can do it, the app should be able to do it too.
4. **Glanceable first, detail on demand.** Show the key numbers up front and keep long lists behind "See All" or a sheet.

## Accessibility & Inclusion

The app currently supports TalkBack, large font sizes, 48 dp touch targets, right-to-left layouts and 14 languages. No formal standard has been set as a commitment.
