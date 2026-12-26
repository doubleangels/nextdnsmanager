# Google Play listing

What to enter in Play Console for the rewrite release, and what to check before the beta opens. Keep this file, [PRIVACY_POLICY.md](PRIVACY_POLICY.md) and the Console in step. When one changes, change the other two.

## Store listing

The text and images live in `fastlane/metadata/android/<locale>/` and the release notes in `whatsnew/`. The deploy workflow uploads both.

| Item | Source | Limit |
| --- | --- | --- |
| Title | `title.txt` | 30 characters |
| Short description | `short_description.txt` | 80 characters |
| Full description | `full_description.txt` | 4000 characters |
| Release notes | `whatsnew/whatsnew-<locale>` | 500 characters |
| Phone screenshots | `en-US/images/phoneScreenshots/1.png` to `8.png`, 1079x2158 | 2 to 8 |
| Tablet screenshots | `en-US/images/tenInchScreenshots/1.png` to `3.png`, 1920x1200 | up to 8 |
| Feature graphic | `en-US/images/featureGraphic.png`, 1024x500 (`promoGraphic.png` is the same at 512x250) | required |
| Icon | `en-US/images/icon.png`, 512x512, built from the launcher icon layers | required |

All 17 listing locales have their own text. Screenshots exist only for `en-US`, and Play shows them for every locale without its own.

The screenshots come from the `Store*` previews in `ShellScreenshots.kt`: the real screens with sample data in the app's own frame. After a UI change, run `scripts/store-screenshots.sh`. It renders the previews and replaces the images in fastlane. The sample data is made up and uses `example.com` names and the documentation profile ID `abc123`, so no real account appears in the listing.

The 7-inch screenshots and the TV banner were deleted. The app has no TV build, and Play uses the 10-inch set on 7-inch tablets too.

## Data safety form

Answers for **App content > Data safety**. They follow the privacy policy, and both describe the code as of the rewrite.

**Does your app collect or share any of the required user data types?** Yes.

**Is all of the user data collected by your app encrypted in transit?** Yes. Every connection uses HTTPS. The network security config refuses cleartext.

**Do you provide a way for users to request that their data is deleted?** Yes. Removing an account or using Sign out and wipe deletes everything the app stores. Data in the NextDNS account is deleted through NextDNS or with the app's own delete actions. The app creates no accounts, so Play's account deletion URL rule doesn't apply. Give the GitHub issues page as the contact for crash report questions.

### Data types

| Category, type | Collected | Shared | Optional | Purpose | Why |
| --- | --- | --- | --- | --- | --- |
| App info and performance, Crash logs | Yes | No | Yes | Analytics | Sent to Sentry only if the user turns on crash reports. |
| App info and performance, Diagnostics | Yes | No | Yes | Analytics | The app version and stack trace inside the same crash report. |
| App activity, Other user-generated content | Yes | No | No | App functionality | Domains, list entries and settings the user sends to their own NextDNS account. |

Everything else is **not collected**. That includes location, contacts, device or other IDs, personal info, financial info, health, messages, photos, audio, files, calendar, web browsing and app interactions.

Notes on the calls behind these answers.

- **The NextDNS API key** is a credential the user brings, stored only on the phone and sent only to NextDNS as the `X-Api-Key` header. It isn't one of Play's data types. If a reviewer asks, describe it as authentication for the user's own NextDNS account.
- **User-generated content.** Play counts anything the app sends off the phone as collected, even when it goes to a service the user signed up for and never to the developer. The domains and settings the user edits go to NextDNS, so the strict answer is Yes. Answering No would understate what leaves the phone, and a mismatch with the app's behavior is a common rejection reason.
- **Site icons** are fetched from `favicons.nextdns.io` by domain name. That host belongs to NextDNS, which already has those domains in the user's logs, and the request carries nothing else. It falls under the user-generated content row above.
- **Query logs and analytics** are downloaded from NextDNS and shown. Nothing about them is sent anywhere, so they aren't collected. The CSV log download saves a file the user picks, on the phone.
- **Share diagnostics** opens Android's share sheet with a text summary. The user chooses whether and where to send it. Play treats user-initiated sharing to an app of the user's choice as neither collection nor sharing by the developer.
- **Sentry** is a service provider processing crash reports on the developer's behalf, which Play doesn't count as sharing.
- **Ephemeral processing** doesn't apply to crash reports, because Sentry keeps them for its retention period.

## Permissions

The merged release manifest asks for these, and the app requests no runtime permissions.

| Permission | Used for | Play declaration |
| --- | --- | --- |
| `INTERNET` | NextDNS API, site icons, link-IP URLs, Sentry | None |
| `ACCESS_NETWORK_STATE` | Offline banner, Private DNS status on Setup and in the widget | None |
| `USE_BIOMETRIC` | Optional app lock | None |
| `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` | Added by AndroidX for its own receivers, signature level | None |

No sensitive or restricted permission is used, so the Console's permission declarations stay empty. Check the merged manifest again before each release with `grep uses-permission app/build/intermediates/merged_manifests/release/*/AndroidManifest.xml`.

## Content rating

IARC questionnaire, category **Utility, Productivity, Communication or Other**.

- No violence, sexual content, profanity, drugs, gambling or user-to-user communication.
- The app doesn't share the user's location.
- Users can't buy digital goods. The donation link opens the browser.
- The app shows domain names from the user's own DNS logs, which can include any site. That is the user's own traffic, not content the app provides, and the expected rating stays Everyone.

## Target audience and other declarations

- **Target age group** 18 and over. The app manages a paid network service with an API key, and the parental control screens are for adults setting rules.
- **Ads** No.
- **Government app** No.
- **Financial features** None.
- **Health** None.
- **News app** No.
- **Account deletion** Not applicable, the app creates no accounts.

## Before the beta opens

1. Publish the text of [PRIVACY_POLICY.md](PRIVACY_POLICY.md) at the privacy policy URL and set its date.
2. In the Sentry project settings, turn on **Prevent storing of IP addresses** and keep the server-side data scrubber on. The app already sends no user or device data, and this closes the one gap the policy mentions.
3. Fill in the Data safety form with the table above and submit it with the release.
4. Check the version. The rewrite starts at 6.0.0 (version code 300). Codes 275 to 299 are left for the legacy branch's final releases (M25), which must ship first and stay below the rewrite.
5. Run `scripts/store-screenshots.sh` if any screen changed since the last run, and commit the result.
6. Check the listing preview in the Console for each locale with a long title or description, such as German and Finnish.
7. Read the release notes against [REWRITE_PLAN.md](REWRITE_PLAN.md) section 10.1, so users moving from the old app learn that they need an API key and that app lock and crash reports were reset.

## Legal

The app is independent and says so in the listing, the About screen and the README. The launcher icon and store graphics are an original shield and don't use the NextDNS logo. "NextDNS" appears only to name the service the app works with. The app bundles no NextDNS artwork.
