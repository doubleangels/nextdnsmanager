# NextDNS Manager Rewrite Roadmap

Status: **M0.1, M0.2, M1 to M16 and M18 to M24 done** (M21 without measured cold start and jank numbers, which need a physical device). Decisions D1 to D15 resolved and the API verified on 2026-12-15 ([API_VERIFICATION.md](API_VERIFICATION.md)). M24 waits for review and merge. M25 happens on the legacy branch, so M26 is next here (M17 was removed).
Last updated: 2026-12-15. Branch: `native-api-app`.

This is the single source of truth for the rewrite. It covers the audit of the current code, feature parity with the NextDNS dashboard, modern Android standards, the Material 3 design system, security, distribution changes, release operations, community communication and an ordered roadmap. The app keeps its name and stays NextDNS only.

## Contents

1. [Decisions](#1-decisions)
2. [Audit of the current app](#2-audit-of-the-current-app)
3. [Parity with my.nextdns.io](#3-parity-with-mynextdnsio)
4. [Open GitHub issues](#4-open-github-issues)
5. [Distribution changes: F-Droid exit and single build](#5-distribution-changes-f-droid-exit-and-single-build)
6. [Architecture](#6-architecture)
7. [Security and privacy model](#7-security-and-privacy-model)
8. [Modern Android standards](#8-modern-android-standards)
9. [Material 3 design system](#9-material-3-design-system)
10. [Release, compliance and operations](#10-release-compliance-and-operations)
11. [Community communication plan](#11-community-communication-plan)
12. [Roadmap](#12-roadmap)
13. [Risks](#13-risks)

---

## 1. Decisions

### 1.1 Decided

| # | Decision |
|---|---|
| A1 | Ground-up native rewrite with the security, reliability and UX goals in this document |
| A2 | Parity with my.nextdns.io for everything profile-level. Account, password, 2FA and billing hand off to the web |
| A3 | Stop supporting F-Droid |
| A4 | Keep the name NextDNS Manager and the current branding. No rebrand |
| A5 | NextDNS only. No other DNS providers |
| A6 | Notify the current community before, during and after the transition |
| A7 | Every open feature request is in v1 scope, except alternate store distribution ([#449](https://github.com/doubleangels/nextdnsmanager/issues/449)) and Private DNS switching ([#646](https://github.com/doubleangels/nextdnsmanager/issues/646), D13). See section 4 |
| A8 | Multiple NextDNS accounts ship in v1 ([#539](https://github.com/doubleangels/nextdnsmanager/issues/539)) |
| A9 | A home screen widget and app shortcuts ship in v1 ([#626](https://github.com/doubleangels/nextdnsmanager/issues/626), [#604](https://github.com/doubleangels/nextdnsmanager/issues/604)). Private DNS switching does not ship ([#646](https://github.com/doubleangels/nextdnsmanager/issues/646) is won't fix, D13) |

### 1.2 Resolved on 2026-12-15

| # | Question | Decision |
|---|---|---|
| D1 | Networking stack | **Keep OkHttp.** Less owned client code and HTTP/2. Redirects are turned off and an interceptor attaches `X-Api-Key` only to the NextDNS API hosts, which closes S1. Sentry's OkHttp instrumentation stays off |
| D2 | Legacy settings migration | **Reset.** Drop `security-crypto` entirely. Upgrading users enter an API key anyway, so a one-time reset of theme, app lock and error reporting is acceptable |
| D3 | minSdk | **Raise to 33.** Gives per-app language, `setRecentsScreenshotEnabled` (closes S5) and the notification permission model everywhere. Android 12L users stay on the final legacy release (M25) |
| D4 | Certificate pinning | **None.** System CAs only. A NextDNS certificate rotation would otherwise break the app |
| D5 | Build flavors and FCM | **One build, Firebase removed.** Announcements move to an in-app "What's new" screen (section 5.2) |
| D6 | Account features | **Web hand-off** to `my.nextdns.io/account` |
| D7 | Service favicons | **Favicons always**, as on the web dashboard. They load from NextDNS's own favicon service, which the dashboard uses, so no third party learns which services the user views. Monograms only as the loading and failure fallback. Confirm the favicon URL format in M0.2 |
| D8 | Share target (add a shared link's domain to the denylist or allowlist) | **Yes, v1** |
| D9 | Multiple NextDNS accounts | Decided, v1 (A8) |
| D10 | Offline behavior | Clear offline state. Only the minimal profile list the widget and shortcuts need is stored, encrypted (section 7.4) |
| D11 | Profile backup | **Yes, v1.** Export and import of a profile's configuration as JSON |
| D12 | Home screen widget | Decided, v1 (A9). No Quick Settings tile |
| D13 | Private DNS switching | **Dropped.** No `WRITE_SECURE_SETTINGS`, no ADB grant flow, no Shizuku. The app only reads Private DNS status and guides the user to Android's settings |
| D14 | Private DNS toggle surface ([#646](https://github.com/doubleangels/nextdnsmanager/issues/646)) | **None.** No Quick Settings tile and no persistent notification. [#646](https://github.com/doubleangels/nextdnsmanager/issues/646) is closed as won't fix with an explanation |
| D15 | Widget implementation | **Platform `AppWidgetProvider` with `RemoteViews`** and system dynamic colour resources |

---

## 2. Audit of the current app

The branch replaced the WebView wrapper with Kotlin and Jetpack Compose on `api.nextdns.io` (commit `54d7065`). Findings below refer to that code. There are no automated tests.

### 2.1 Critical

| # | Problem | Location | Consequence |
|---|---|---|---|
| C1 | The filtered uncaught exception handler returns without delegating for "ignored" exceptions, matched by loose substrings like `cancel` and `timeout` | `sentry/SentryManager.java` | A matching exception on the main thread kills it while the process lives on. The app freezes instead of crashing |
| C2 | Keystore or Tink failure falls back to plaintext and writes the API key in clear text. The plaintext copy survives later successful launches | `sharedpreferences/SharedPreferencesManager.java` | A full-account credential on disk in plaintext, while onboarding claims encryption |
| C3 | With app lock on and the device screen lock removed, `unlock()` returns silently | `MainActivity.kt` | Permanent lockout. Clearing data is the only way out |

### 2.2 High, correctness and races

| # | Problem | Location |
|---|---|---|
| H1 | All methods retried on 429 and 5xx, including POST. `Retry-After` ignored. Duplicate rewrites and entries are possible | `api/NextDnsApi.kt` |
| H2 | Paging race. The cancelled job's `finally` resets `loading` after the new job set it, so `loadMore` fires a duplicate first page | `ui/logs/LogsViewModel.kt` |
| H3 | Live stream ignores lifecycle, runs in the background, never reconnects and never de-duplicates | `ui/logs/LogsViewModel.kt` |
| H4 | Snapshot rollback erases concurrent successful edits. Concurrent PATCH calls on one setting can land out of order | `data/EntryListController.kt`, `ui/profile/ProfileViewModel.kt` |
| H5 | Sign-in stores the key before validation. Rotation cancels the scope, the cancellation is treated as an error and reported | `ui/SessionViewModel.kt` |
| H6 | App lock shows one frame of the dashboard on cold start. Timeout counts from last unlock on the wall clock, not from backgrounding | `MainActivity.kt`, `ui/NextDnsApp.kt` |
| H7 | A revoked key yields a separate error on every screen with no route back to sign-in | all ViewModels |

### 2.3 High, security and privacy

| # | Problem |
|---|---|
| S1 | OkHttp follows redirects and strips only `Authorization` on cross-host redirects, never `X-Api-Key` |
| S2 | `addPathSegments` resolves `..` and splits on `/`, so an entry ID like `../../x` retargets requests |
| S3 | Sentry Gradle plugin defaults instrument OkHttp, file I/O and Compose. Breadcrumbs carry URLs with `search=<domain>`. View hierarchy, root check and auto breadcrumbs are on |
| S4 | Firebase initialises and subscribes on every sign-in without consent. Notification permission requested without rationale |
| S5 | `setRecentsScreenshotEnabled` is API 33+, so API 32 shows the dashboard in Recents. Closed by D3 |

### 2.4 Medium

- No input validation for pasted URLs, IDN, trailing dots, rewrite answers or name lengths. Server domains rendered raw, allowing homoglyphs and bidi control characters.
- Untyped errors, including the magic string `"invalid_key"`, hardcoded English messages and raw exception text in the UI.
- Unbounded response bodies and SSE lines.
- Overview fires 13 parallel requests per refresh with retries on top.
- Key decrypted on the main thread for every request.
- Unneeded permissions `WAKE_LOCK`, `ACCESS_WIFI_STATE`, `ACCESS_NOTIFICATION_POLICY` and the `http` `<queries>` entry.
- Copied domains not marked sensitive.
- `test.nextdns.io` status code ignored, so HTML responses become Sentry reports.
- Accessibility gaps: status by colour only, charts without semantics, no stable list keys.
- Hardcoded blocklist, native tracker, service and category catalogs. TLDs as free text.

### 2.5 Process

- Zero tests. CI runs `./gradlew test` on nothing, and `test-dev.yml` only triggers on pushes to `dev`.
- `MissingTranslation` downgraded to a warning.
- `gradle.properties` opts out of AGP 9 defaults (built-in Kotlin, new DSL, R8 strict full mode).

### 2.6 Dependency plan

| Current | Replacement | Reason |
|---|---|---|
| `security-crypto` (EncryptedSharedPreferences, Tink) | Android Keystore AES-256-GCM plus `AtomicFile` in `noBackupFilesDir` | Deprecated, heavy, and the source of the plaintext fallback |
| `androidx.biometric`, `appcompat` | Platform `BiometricPrompt` with API 30+ authenticators | Native on minSdk 33 |
| `core-splashscreen` | Platform `SplashScreen` | Native on minSdk 33 |
| AppCompat locale service | `LocaleManager` | Native on 33+ |
| `material-icons-extended` | About 30 Material Symbols vector drawables | Huge and unmaintained |
| OkHttp, Okio | Kept (D1), with redirects off, a host-bound key interceptor and no cache | Mature HTTP/2 client, less owned code |
| `kotlinx-serialization` tree walking | Typed `@Serializable` DTOs | Compile-time, no reflection |
| `firebase-messaging`, `google-services` plugin | Removed (D5) | Privacy, single build |
| Sentry defaults | Sentry with instrumentation and auto-installation off | Opt-in, scrubbed |

### 2.7 Unhandled edge cases

Screen lock removed under app lock. Keystore key invalidated. Process death or rotation during sign-in. Key revoked mid-session. 429 with `Retry-After`. Offline start. Stream drop, network change, Doze. Live sessions exceeding the entry cap. Timezone or DST change. Pasted URLs, IDN, trailing dots, wildcards. Selected profile deleted on the server. Control characters in server strings. List limits (`listLimitExceeded` at 5,000 list entries, 500 rewrites, 50 shared users). Edits made on the web while the app is open.

---

## 3. Parity with my.nextdns.io

### 3.1 Method

- Extracted routes, menus, API calls and translation keys from the dashboard bundle `https://my.nextdns.io/static/js/main.a1e3cbc7.js` on 2026-11-20.
- Read `https://nextdns.github.io/api/`.
- Probed catalog endpoints without authentication.

Public catalogs confirmed: `/privacy/blocklists?locale=`, `/privacy/natives`, `/parentalControl/services`, `/parentalControl/categories`, `/security/tlds` (with Spamhaus score), `/trackers/:id`.

Undocumented endpoints used by the dashboard, verified in M0.2 ([API_VERIFICATION.md](API_VERIFICATION.md)): `/profiles/:id/setup`, `/profiles/:id/setup/linkedIp` on `ipv4.api.nextdns.io`, `/profiles/:id/access`, the `parentalControl.recreation` object, `privacy.rotatingAdDomains`, `settings.ageVerification`, `/accounts/@me`, `/accounts/@me/usage`, `/account/apiKeys`. Unauthenticated `/accounts/@me` returns a bare `403`, unlike `/profiles`, which suggests account endpoints are session-only.

### 3.2 Matrix

Legend: ✅ present, 🟡 partial, ❌ missing, 🌐 deliberate web hand-off.

| Area | Site feature | Today | Plan |
|---|---|---|---|
| Setup | Status check with all states and remediation hints | 🟡 | Full status card |
| Setup | Endpoints: ID, DoH, DoT, IPv6, DNS stamp | ❌ | Copyable endpoint list |
| Setup | Android Private DNS guide | 🟡 | Copy hostname then open Settings, with a clear note that apps cannot set Private DNS |
| Setup | Platform guides | ❌ | Short cards linking to official guides |
| Setup | Linked IP, link current IP, DNS servers, update URL | ❌ | Section with the update token treated as a secret |
| Setup | DDNS hostname | ❌ | Validated set and unset |
| Setup | IPv6 test, device identification help | ❌ | Included |
| Security | Nine protection toggles | 🟡 generic | Typed toggles with labels and descriptions. Deprecated fields hidden |
| Security | Blocked TLDs with Spamhaus section | 🟡 free text | Searchable catalog picker |
| Privacy | Blocklists with description, entries, update date | 🟡 hardcoded | Live catalog |
| Privacy | Native tracking | 🟡 hardcoded | Live catalog |
| Privacy | Disguised trackers, affiliate links, rotating ad domains | 🟡 generic | Typed toggles |
| Parental | Services and categories with active switch | 🟡 hardcoded | Live catalog |
| Parental | Per-item recreation flag and weekly recreation schedule | ❌ | Schedule editor with time pickers |
| Parental | SafeSearch, YouTube restricted, block bypass | 🟡 generic | Typed toggles |
| Lists | Add, toggle, remove | ✅ | Keep with validation |
| Lists | Limit errors, search | ❌ | Typed error, local filter |
| Analytics | Counters, chart, domains, reasons, devices, protocols, query types, DNSSEC, encryption, IP versions, destinations | ✅ | Keep |
| Analytics | Device filter, root domains, reason drill-down, client IPs, custom range | ❌ | Add |
| Logs | Search, status, paging, allow or block, clear | ✅ | Keep, fix H2 |
| Logs | Error filter, device filter, raw mode, time format, tracker insights | ❌ | Add |
| Logs | Download | ❌ (broken in the legacy app, [#712](https://github.com/doubleangels/nextdnsmanager/issues/712)) | CSV saved through the system "Save as" dialog |
| Logs | Streaming | 🟡 | Rebuild with lifecycle, resume, backoff |
| Settings | Rename, logs toggles, block page, performance, web3, rewrites | ✅ | Keep |
| Settings | Site's nine retention options, location change, block page CA status, age verification (stored as `bav`) | 🟡 or ❌ | Add |
| Settings | Sharing with roles, duplicate, delete, leave, create profile | ❌ | Add. API key accepted (M0.2). Duplicate follows the recipe in API_VERIFICATION.md finding 4. Leave stays 🌐 until it can be verified |
| Profiles | Role awareness (viewer read-only) | ❌ | Enforced in UI |
| Account | Usage | ❌ | 🌐 (`/accounts/@me/usage` rejects API keys, M0.2) |
| Account | API keys, email, password, 2FA, subscription, invoices, business, affiliate, delete account, invites | ❌ | 🌐 |

### 3.3 Verdict

Every profile-level feature is in scope. Account features need a password session or involve billing. Building them would mean collecting the user's password or conflicting with Google Play billing rules, so they hand off to `my.nextdns.io/account`. The app goes beyond the site with app lock, encrypted on-device key storage, a share target, profile backup and an Android-native Private DNS flow.

---

## 4. Open GitHub issues

Reviewed on 2026-11-20. Ten issues are open. Alternate store distribution ([#449](https://github.com/doubleangels/nextdnsmanager/issues/449)) is out of scope by decision. The rest are covered below. Once this plan is approved, each issue should get a comment linking to its milestone (section 11).

### 4.1 Feature requests

| Issue | Request | Plan | Milestone |
|---|---|---|---|
| [#539](https://github.com/doubleangels/nextdnsmanager/issues/539) | Several NextDNS accounts, managed independently in one app | Multiple accounts, each with its own API key in the vault and its own profiles. An account switcher sits in the top bar and onboarding offers "Add another account". The request also asks for separate cookies and fingerprints so NextDNS cannot link the accounts. That doesn't apply to an API client, and the app won't try to hide that one device and IP manage several accounts. The FAQ will say so plainly | M4, M5, M10 |
| [#646](https://github.com/doubleangels/nextdnsmanager/issues/646) | One-tap switching of Android Private DNS between Off, Automatic and NextDNS | **Won't fix (D13, D14).** Switching needs `WRITE_SECURE_SETTINGS` granted over ADB, which most users cannot do. The Setup screen shows Private DNS status and copies the hostname | Closed in M0.3 |
| [#626](https://github.com/doubleangels/nextdnsmanager/issues/626) | A home screen widget to switch the Private DNS profile quickly | **Profile widget** listing the account's profiles with the active one highlighted. Tapping a profile copies its DoT hostname (marked sensitive) and opens network settings, since the app cannot change Private DNS itself (D13). A second, smaller "Open Private DNS settings" widget is included | M18 |
| [#604](https://github.com/doubleangels/nextdnsmanager/issues/604) | Bookmarks to specific pages of specific profiles, including on the launcher | **App shortcuts.** Any screen of any profile can be pinned to the launcher with `ShortcutManager.requestPinShortcut`, from a "Add to home screen" action in each screen's overflow menu. Recently used profile pages appear as dynamic launcher shortcuts. Shortcuts open through validated deep links and still respect app lock | M19 |

### 4.2 Bug reports and questions resolved by the rewrite

These are reported against the legacy WebView app. The rewrite replaces the code involved, and each gets a regression test.

| Issue | Problem | How the rewrite resolves it | Milestone |
|---|---|---|---|
| [#712](https://github.com/doubleangels/nextdnsmanager/issues/712) | Log download saves an unreadable file in app storage with no "Save as" prompt | Logs download through the API as CSV and are saved with the system "Save as" dialog (`ACTION_CREATE_DOCUMENT`). The user chooses the location and the file is readable by other apps | M12 |
| [#682](https://github.com/doubleangels/nextdnsmanager/issues/682) | Blank screen after folding or unfolding | Native adaptive layouts with state that survives configuration changes. Tested on a foldable Gradle Managed Device with posture and size changes | M9, M21 |
| [#666](https://github.com/doubleangels/nextdnsmanager/issues/666) | A black square covers selected text | Native text with `SelectionContainer` where selection makes sense (domains, IDs, endpoints) and the standard text toolbar | M8 |
| [#541](https://github.com/doubleangels/nextdnsmanager/issues/541) | The horizontal tab bar stutters and sticks | The WebView tab bar is replaced by adaptive native navigation. Covered by the scrolling jank budget | M9, M21 |
| [#698](https://github.com/doubleangels/nextdnsmanager/issues/698) | Wi-Fi won't connect while Private DNS is set | Usually a network that blocks DNS-over-TLS on port 853 or has a captive portal. The Setup screen detects when Private DNS is configured but not working (`LinkProperties.isPrivateDnsActive()` and `getPrivateDnsServerName()`) and explains what to try. Private DNS control (#646) also makes switching to Automatic one tap | M14, M17 |

## 5. Distribution changes: F-Droid exit and single build

### 5.1 F-Droid exit

1. Ship one final F-Droid release of the legacy app with an in-app notice. It says that F-Droid support ends and links to Play and GitHub Releases. This change happens on the legacy release branch, not on `native-api-app`.
2. After the notice has been live for at least four weeks, open a merge request in `fdroiddata` that disables the app with a short reason. Otherwise F-Droid keeps building tags automatically, and the builds start failing once the foss flavor is removed.
3. Explain in the README and FAQ that F-Droid installs are signed with F-Droid's key, so moving to the Play or GitHub build means uninstalling first. The user enters their API key once, which the rewrite requires anyway.
4. Remove F-Droid badges, the installation section, the update-time table, the signing table and the FCM FAQ from the README.

### 5.2 Single build, Firebase removed (D5)

- Remove the `gms` and `foss` flavors, `google-services.json`, the Google Services plugin, `CustomFirebaseMessagingService`, `MessagingInitializer`, `FlavorHooks` and the `processFoss…GoogleServices` workaround.
- Remove the foss jobs from `deploy.yml` and `test-dev.yml`. GitHub Releases ships one signed `app-release.apk`. Play gets the bundle.
- Replace push announcements with a "What's new" screen shown once per version, from bundled release notes.
- The single build works on de-Googled devices, so the GitHub APK covers former F-Droid users. Document Obtainium as an update option for GitHub installs.
- Use the existing FCM topic **once more** from the legacy app to announce the transition (section 11) before Firebase is removed.

---

## 6. Architecture

### 6.1 Modules

```
:core              Pure Kotlin/JVM. Models, validators, AppError, HTTP client,
                   SSE parser, NextDNS DTOs and repositories, Session and
                   AppLock state machines (injected clock and lifecycle).
:platform          Android, no UI. Keystore vault, BiometricPrompt wrapper,
                   connectivity, preferences, clipboard, Storage Access
                   Framework, Private DNS status, shortcuts, widget data.
:app               Compose UI, ViewModels, design system, AppGraph.
:baselineprofile   Baseline profile generator and Macrobenchmark.
```

Feature packages in `:app`: `overview`, `logs`, `lists`, `setup`, `security`, `privacy`, `parental`, `settings`, `sharing`, `accounts`, `widget`, `shortcuts`, `appsettings`, `onboarding`, `lock`.

### 6.2 Accounts and session

- `Account(id, label, keySuffix)`, with the API key in the vault under the account ID. Any number of accounts ([#539](https://github.com/doubleangels/nextdnsmanager/issues/539)). Labels default to the account's first profile name and can be renamed.
- `SessionState` for the active account: `Initializing`, `StorageUnavailable`, `NoAccounts`, `Locked`, `Active(account, profiles, selected, role)`, `KeyRejected(account)`.
- Switching accounts cancels the previous account's jobs and clears its in-memory data before the new account loads, so data never crosses accounts.
- Any 401 or 403 moves that account to `KeyRejected` with one re-authentication screen. Other accounts are unaffected.
- Replacing an API key in place is supported, so rotating a key does not require removing the account.
- App lock covers the whole app, not individual accounts.

### 6.3 Data flow and state

- Unidirectional flow. One immutable `UiState` per screen as `StateFlow`, collected with `collectAsStateWithLifecycle`. Streams use `WhileSubscribed(5_000)`.
- Typed results with a sealed `AppError`. API error codes map into it in the repositories.
- Mutations go through one serial queue per resource. Optimistic changes are an overlay of pending operations. A failure removes only its own operation and refetches.
- Retries only for idempotent calls, honouring `Retry-After` with jitter and at most two retries. POST is never retried.
- `Semaphore(4)` limits concurrent analytics requests.
- Catalogs are cached in memory for the session.
- Data refreshes when the app returns to the foreground, so edits made on the web are picked up.
- Manual dependency injection through `AppGraph`. Type-safe Navigation 3 with saved back stack.
- Every screen has a typed route `(accountId, profileId, destination)`. The same routes power deep links from shortcuts and the widget.

### 6.4 Native API mapping

| Need | API |
|---|---|
| Secret storage | Keystore AES-256-GCM, StrongBox when available, `setUnlockedDeviceRequired(true)`, `AtomicFile`. Account ID and app lock flag bound as associated data |
| App lock | Platform `BiometricPrompt`, `ActivityLifecycleCallbacks` with an `elapsedRealtime()` background timer, `FLAG_SECURE` |
| Networking | OkHttp with no cache, `followRedirects(false)`, a host-bound key interceptor, bounded reads and coroutine cancellation through `Call.cancel()` |
| Validation | `java.net.IDN`, `android.net.InetAddresses` |
| Connectivity | `ConnectivityManager.registerDefaultNetworkCallback` |
| Log download and backups | Storage Access Framework `ACTION_CREATE_DOCUMENT` and `ACTION_OPEN_DOCUMENT` |
| Sharing in | `ACTION_SEND` intent filter for `text/plain` |
| Language, splash | `LocaleManager`, platform `SplashScreen` |
| Private DNS status | `ConnectivityManager` `LinkProperties.isPrivateDnsActive()` and `getPrivateDnsServerName()` |
| Widget | `AppWidgetProvider` with `RemoteViews` and system dynamic colour resources |
| Launcher shortcuts | `ShortcutManager` dynamic shortcuts and `requestPinShortcut` |

### 6.5 Private DNS status

Used by the Setup screen and the widget ([#626](https://github.com/doubleangels/nextdnsmanager/issues/626)). The app never changes Private DNS (D13).

- **Reading state** uses public `LinkProperties` APIs and needs no permission. It reports Off, Automatic or Hostname, and whether Private DNS is actually working on the current network ([#698](https://github.com/doubleangels/nextdnsmanager/issues/698)).
- **Hostnames** are generated by the app from a validated profile ID and optional device name (`<device>-<profileId>.dns.nextdns.io`), never typed free-form.
- **Applying a profile** means copying its hostname (marked sensitive) and opening network settings, with a short note on where Private DNS lives on the device.

---

## 7. Security and privacy model

### 7.1 Assets

The API key (full account control), query logs (browsing history), profile configuration, the linked IP update token.

### 7.2 Threats and controls

| Adversary | Controls |
|---|---|
| Other apps | Only the launcher activity, the share target and the two widget receivers are exported. Shortcut and widget intents are treated as untrusted input. Their routes are parsed and validated against known accounts and profiles, and unknown values fall back to Overview. No backups. Sensitive clipboard flag. No logging in release |
| Physical access | App lock with no first-frame flash. Opening a shortcut or a widget link still requires unlocking. While app lock is on, the widget shows profile names only if the user allows it in settings, and otherwise shows "Profile 1", "Profile 2". `FLAG_SECURE`. Biometric re-auth for destructive actions (delete profile, clear logs, change log location, sign out). Recovery means "sign out and wipe", never a bypass |
| Network attacker | TLS with system CAs. `X-Api-Key` attached only to `api.nextdns.io` and `ipv4.api.nextdns.io`. No redirects |
| Malicious server data | Typed decoding, `Unknown(raw)` for unknown enums, 4 MiB body cap, 64 KiB SSE line cap, control and bidi characters stripped, punycode in details |
| Third-party SDKs | Firebase removed. Sentry opt-in with a unit-tested scrubber and instrumentation off |
| Supply chain | Exact pins, Gradle dependency verification, wrapper validation, OSV-Scanner, secret scanning |

Out of scope: rooted or compromised OS, NextDNS server compromise beyond data validation.

### 7.3 Validation boundary

Validators in `:core` return typed results for the API key, profile IDs, domains (URL stripping, IDN to ASCII, label and total length, trailing dot), TLDs against the catalog, rewrite answers (IP literal or hostname), DDNS hostnames, profile names, invite emails and roles, recreation times and shared text from the share target. URL path segments are encoded one at a time, and `.` and `..` are rejected.

### 7.4 Data lifecycle

- **Memory.** The key is decrypted once per session. Logs, analytics and catalogs held in memory only, cleared on profile switch or sign-out.
- **Disk.** Vault file, non-sensitive preferences, and a small encrypted profile index (account ID, profile ID, profile name) that the widget and shortcuts need when the app is not running. No HTTP cache. Log downloads and backups are written only to a location the user picks in the "Save as" dialog.
- **Removing an account.** Deletes its vault entry and profile index entries, removes its pinned and dynamic shortcuts (`ShortcutManager.disableShortcuts` with an explanation), refreshes widgets and cancels its jobs. Removing the last account also deletes the Keystore key.
- **No encryption available.** Session-only mode. The key is never written in plaintext.

### 7.5 Verification

- Map every control to OWASP MASVS and record a test or a written justification for each.
- MobSF static scan of each release candidate.
- A local diagnostics export (scrubbed of the key, domains and IPs) for bug reports, since error reporting stays off by default.

---

## 8. Modern Android standards

### 8.1 Build and tooling

- Kotlin DSL build scripts, `plugins {}` blocks, `gradle/libs.versions.toml` with exact versions, Compose BOM.
- Remove AGP 9 opt-outs. Adopt built-in Kotlin, the new DSL, R8 strict full mode, stable configuration cache.
- Gradle dependency verification and wrapper checksum validation.
- Lint `warningsAsErrors`, `MissingTranslation` back to error at release.
- `explicitApi()` and `allWarningsAsErrors` in `:core`.
- 16 KB page size compliance. Drop `useLegacyPackaging`.
- Baseline profile through the `androidx.baselineprofile` plugin.
- Gradle Managed Devices for instrumented tests.

### 8.2 Testing pyramid

| Layer | Tooling | Scope |
|---|---|---|
| Unit | JUnit, `kotlinx-coroutines-test`, MockWebServer (test only) | Validators, client, SSE, repositories, state machines, ViewModels |
| Instrumented | AndroidX Test on managed devices, including a foldable profile | Vault, biometric wrapper, share intent, shortcut and widget deep links, Private DNS status reading, fold and unfold ([#682](https://github.com/doubleangels/nextdnsmanager/issues/682)) |
| UI | Compose UI test | Onboarding, adding and switching accounts, lock, add domain, toggle setting, viewer read-only, log download "Save as" ([#712](https://github.com/doubleangels/nextdnsmanager/issues/712)), text selection ([#666](https://github.com/doubleangels/nextdnsmanager/issues/666)) |
| Screenshot | Compose Preview Screenshot Testing | Light, dark, dynamic, high contrast, 200% font, RTL |
| Performance | Macrobenchmark | Cold start, log scrolling |

### 8.3 Acceptance budgets

| Metric | Target |
|---|---|
| Cold start to first frame on a mid-range device | Under 500 ms |
| Release APK size | Under 8 MB |
| `:core` line coverage | At least 85% |
| Lint warnings | Zero |
| Crash-free sessions in beta | At least 99.5% before each rollout step |
| Jank in log scrolling | Under 1% slow frames |

Each milestone has a definition of done: builds, tests green, budgets not regressed, documentation updated, committed.

---

## 9. Material 3 design system

### 9.1 Foundations

- Stable Compose Material 3. Expressive components only once stable.
- Dynamic colour by default. Fallback light and dark schemes generated in Material Theme Builder from the existing brand colour (`@color/main`), plus medium and high contrast schemes chosen through `UiModeManager.getContrast()` on Android 14+.
- Custom status colour roles (`blocked`, `allowed`, `neutral` with on and container variants) for every scheme, harmonised to the primary. No hardcoded colours in screens.
- Spec type scale in Google Sans Flex, with JetBrains Mono for domains, IDs and endpoints. Both are bundled as static TTFs under the OFL, listed on the in-app Licenses screen. Widgets use the same faces through direct TTF references: RemoteViews resolve them from the app package, and layoutlib renders them, where a font-family XML failed. Widgets stay on RemoteViews rather than Glance, since Glance text accepts only system font families.
- Six query status families, each with a colour role and icon: Blocked (red, Block), Allowed (green, CheckCircle), Default (neutral, Circle), Rewritten (the scheme's tertiary hue, AltRoute), Relayed (teal, SwapCalls) and Error (amber, ErrorOutline). Logs filter by every status the API accepts: blocked, allowed, relayed and error. The API has no `rewritten` status filter, so Rewritten shows only as a row look, from the rewrite reason.
- Screens that show or take an API key keep the window secure while open (`FLAG_SECURE`, no Recents thumbnail) and drop touches that pass through another app's overlay. The key field is marked as sensitive data. App lock still secures the whole app. Credentials stay in the Keystore-backed AES-GCM vault, which gives the same guarantees as Tink with DataStore without a migration.
- The statistics widget also shows the selected profile's name (when the widget may show names), whether this device's Private DNS uses it, and an Open Logs button.
- M3 shape scale, tonal elevation through surface container roles, M3 motion tokens, reduced motion respected.
- Material Symbols Outlined, filled for the selected navigation item.
- Launcher icon gains a monochrome layer for Android 13+ themed icons.

### 9.2 Layout and navigation

- `NavigationSuiteScaffold` switches bar, rail and drawer by window size class.
- Destinations: Overview, Logs, Lists, Profile (Setup, Security, Privacy, Parental control, Settings) and App settings. Since 6.0 Lists and Profile are one destination, Filtering, with two tabs: Lists (secondary tabs for the NextDNS blocklists, moved there from Privacy, the denylist and the allowlist) and Profile (Protection: security, privacy, parental control. General: setup, settings).
- `ListDetailPaneScaffold` for logs and lists on tablets and foldables.
- Top bar holds the account and profile switcher and the device filter. With one account, only the profile switcher shows.
- Edge-to-edge and predictive back everywhere.

### 9.3 Components by pattern

| Pattern | Component |
|---|---|
| Range | Segmented buttons plus `DateRangePicker` |
| Log search | `SearchBar` |
| Filters | `FilterChip` rows |
| Refresh | `PullToRefreshBox` |
| Removing list items | Swipe with an undo `Snackbar` |
| Irreversible actions | `AlertDialog` with an explicit verb, biometric re-auth when app lock is on. Delete profile requires typing the name |
| Catalog pickers | Full-screen dialog with search |
| Settings rows | `ListItem` with trailing `Switch`, whole row toggles |
| Recreation schedule | `TimePicker` dialogs |
| Loading, empty, error | Skeletons, shared empty and error composables with one action |
| Web hand-off | Informational card with a link to the dashboard |
| Account switcher | Top bar menu with avatars (monogram), the active account checked, "Add account" and "Manage accounts" at the bottom |
| Pin to home screen | "Add to home screen" in each screen's overflow menu, using the system pin dialog |
| Widget | Rounded `RemoteViews` layout using system dynamic colours (`@android:color/system_accent1_*` and neutral roles), resizable, with a compact single-profile layout and a list layout |

### 9.4 Accessibility

48 dp targets. Status never by colour alone. Charts with semantic summaries and a table view. Usable at 200% font. RTL verified. WCAG AA contrast for custom roles. Headings and focus order for TalkBack. Bidi isolation for domains.

---

## 10. Release, compliance and operations

### 10.1 Upgrading users

The production app is the WebView version. Its users have never entered an API key. On first launch after the upgrade they see a one-screen explainer. It says what changed, why an API key is needed, where to find it on `my.nextdns.io/account`, and how the key is stored. Settings that cannot migrate are listed plainly.

### 10.2 Store compliance

- Play Data safety form rewritten. API key stored on device, query logs displayed but not collected, crash reports optional, no data shared, Firebase removed.
- Content rating questionnaire re-checked.
- Target API level kept current.

### 10.3 Translations

- 14 locales and hundreds of new strings. The existing Tally "incorrect translation" form stays. Weblate (free hosting for libre projects) is recommended for the new string volume.
- String freeze at the start of beta. Translators get four weeks before release.
- Lint fails every build on a missing translation (`MissingTranslation`), extra keys, mismatched placeholders and missing plurals. Strings added after the freeze need a translation round before release.

### 10.4 CI and automation

- `test-dev.yml` runs on every push and pull request, including `native-api-app`.
- Jobs: unit tests, lint, managed-device instrumented tests, screenshot tests, dependency verification, OSV-Scanner, secret scanning, release build.
- `deploy.yml`: one APK and one bundle, signing for the new module layout, Play upload through fastlane `supply`.
- Dependabot configured for the version catalog and GitHub Actions.

### 10.5 Release process

1. Play internal testing for maintainers.
2. Closed testing for community volunteers, plus GitHub pre-releases.
3. Open testing for at least two weeks.
4. Production staged rollout at 5%, 20%, 50% and 100%, gated on the crash-free budget and no open critical issues.
5. Rollback plan. Halt the rollout in Play Console and ship a fix forward. Keep the last legacy build signed and archived.
6. Parity sign-off checklist generated from section 3.2 before production.

### 10.6 Documentation

- README updated for the native app, the single build and the F-Droid exit.
- FAQ: why an API key is needed, why F-Droid ended, how to move from F-Droid, why account settings open the website.
- CONTRIBUTING, an architecture overview and short decision records in `docs/adr/`.
- SECURITY.md updated with the threat model summary and reporting process.
- Privacy policy updated for the removal of Firebase and the API key model before the beta opens.

### 10.7 Legal

- Keep the existing non-affiliation disclaimer.
- Confirm that the bundled `nextdns_logo` drawable and the store graphics are acceptable use for an unofficial app, or replace them with an original icon.

---

## 11. Community communication plan

### 11.1 Channels

| Channel | Audience | Use |
|---|---|---|
| Pinned GitHub Discussion (or pinned issue) | Contributors, power users | Canonical announcement and Q&A thread, linked from everything else |
| README banner | Visitors | Short notice linking to the announcement |
| Legacy app FCM topic `general` (one final use) | Play and GitHub gms users | Transition notice and beta invitation |
| Legacy app in-app notice | All legacy users including F-Droid | Shown once per launch until dismissed |
| Play listing "What's new" | Play users | Release notes |
| r/nextdns and the NextDNS help forum | NextDNS community | Beta call and launch post, following each community's self-promotion rules |
| GitHub Releases | Sideload users | Changelog and migration notes |

### 11.2 Timeline

T is the production launch date. Dates are relative so the plan survives schedule changes.

| When | Action | Message |
|---|---|---|
| T-12 weeks | Announcement 1: pinned Discussion and README banner | The app is being rebuilt natively on the NextDNS API, F-Droid support ends, Firebase is removed. Why, what stays the same, a rough timeline and how to join the beta |
| T-11 weeks | Comment on each open issue in section 4 with its milestone, and add a GitHub milestone label. Close each issue when its milestone ships in a beta | The request is planned for the native app, with a link to this plan |
| T-10 weeks | Courtesy message to NextDNS (section 3.1 questions) | Unofficial app, API usage, which undocumented endpoints are supported for API keys |
| T-8 weeks | Final legacy release with in-app notice, also on F-Droid. One FCM push to `general` | F-Droid ends, beta sign-up link |
| T-6 weeks | Closed beta opens. Announcement 2 | How to join, what to test, how to report issues |
| T-4 weeks | String freeze. Call for translators | Weblate link |
| T-3 weeks | Open beta. Migration guide and FAQ published | Step-by-step upgrade, including from F-Droid |
| T-1 week | Release candidate. Store listing assets ready | Launch date confirmed |
| T | Staged rollout begins. Announcement 3 in all channels | What's new, links |
| T+2 weeks | Rollout reaches 100%. `fdroiddata` merge request to disable the app (at least four weeks after the T-8 notice) | F-Droid listing retired |
| T+4 weeks | Retrospective post | What landed, known issues, what's next |

### 11.3 Message guidelines

- Lead with what users must do, if anything, and when.
- Explain the API key requirement honestly. It replaces signing in through a web page, and it is stored encrypted on the device.
- Keep the non-affiliation statement.
- Give F-Droid users a concrete path (GitHub APK, optionally with Obtainium) and acknowledge the inconvenience.
- One canonical thread for questions, so answers do not fragment across channels.
- Credit the people who opened the feature requests when announcing the features they asked for.

---

## 12. Roadmap

Stages are ordered so that each depends only on earlier ones. Every milestone ends with a commit, green CI and a short summary of what was built, how it was tested and the trade-offs.

### Stage 0. Decisions and preparation (no app code)

| ID | Milestone | Exit criteria |
|---|---|---|
| M0.1 | Resolve D1 to D15 | Done 2026-12-15. Recorded in section 1 |
| M0.2 | API verification with a real NextDNS key for every endpoint in section 3.1 | Done 2026-12-15. Results in [API_VERIFICATION.md](API_VERIFICATION.md) |
| M0.3 | Community announcement 1, issue comments and NextDNS outreach | Section 11 timeline started |

### Stage 1. Foundation

Progress: Stage 1 (M1 to M5) done on 2026-12-15.

Notes from M5:

- `Session` in `:core` holds accounts, the active account and app lock as one state machine. Its state is recomputed synchronously on every input, so `onForeground()` called from `onStart` has already produced `Locked` before the first frame. A test records every emitted state on a cold start with app lock and checks that only `Initializing` and `Locked` appear.
- The lock timer reads a monotonic clock (`elapsedRealtime` on Android). Wall clock and time zone changes cannot shorten it, and a clock that runs backwards locks.
- Nothing goes to the network while locked. Profiles load after unlocking.
- Each active account gets an `AccountContext` with its own coroutine scope. Switching, removing or rejecting the account cancels that scope before the next account's data appears, and a late response for the old account is dropped.
- A 401 or 403 marks only that account as rejected. Its work stops and no more requests are made with that key until it is replaced. `replaceKey` keeps the account ID, label and shortcuts, and asks for confirmation if the new key sees none of the account's known profiles.
- Sign-in stores nothing if it is cancelled before the key is saved. Once a vault write starts it runs to the end, so the vault and the state always agree.
- `Locked(canUnlock = false)` covers a removed screen lock (C3). The UI then offers "sign out and wipe", never a bypass. An unreadable vault, or one with only damaged entries left, is `StorageUnavailable` with the same way out.
- Session-only mode for a device whose Keystore never works is left to M10, where onboarding can explain it.

Notes from M4:

- The vault logic is in `:core` (`Vault`, `AesGcmVaultCipher`) so it is unit-tested on the JVM. `:platform` adds the Keystore key and `AtomicFile` storage in `noBackupFilesDir`.
- Labels are encrypted along with keys. Each entry binds its account ID and the app lock flag as associated data, so swapping entries or flipping the flag in the file fails authentication.
- One damaged entry does not lock out the other accounts. It is reported in `damaged` and can be removed.
- `setUnlockedDeviceRequired` is only set when the device has a secure lock screen, because without one the key could not be used at all.
- A real `KeyPermanentlyInvalidatedException` cannot be triggered in a test. The instrumented test deletes the Keystore key instead, and the unit tests cover the mapping.
- Instrumented tests run in CI on a Gradle Managed Device (API 34, ATD image). This container has no KVM, so they were compiled here but only run in CI.

Notes from M3:

- `ApiClient` in `:core` wraps OkHttp. Redirects, the HTTP cache and OkHttp's own connection retries are off. The key travels as a request tag and only `ApiKeyInterceptor` turns it into a header, for `api.nextdns.io` and `ipv4.api.nextdns.io` over HTTPS. This closes S1, S2 and H1.
- Only GET, PUT and DELETE are retried, on 429, 502, 503, 504, timeouts and dropped connections. PATCH is not retried, because a late retry could overwrite a newer change from the mutation queue. A `Retry-After` over 30 seconds is reported to the UI instead of waited out.
- The log download redirect (M0.2 finding 8) is not followed by this client. M12 adds a dedicated call that reads the `Location` and fetches it without the key.

Notes from M2:

- `:core` has validators for every input in section 7.3, `AppError` with the API error codes from M0.2, and typed routes. Line coverage is 95%, and CI fails below 85%.
- `SafeText.strip` turns line breaks into spaces instead of deleting them. Deleting them made `a.com\nb.com` pass as the single domain `a.comb.com`.
- Domains follow `java.net.IDN` with STD3 rules, so underscores are rejected. Revisit if users report real hostnames with underscores.
- Recreation times follow the dashboard: 30-minute steps, and the end is after the start or is midnight.

Notes from M1:

- Lint runs with warnings as errors in every module. Legacy findings in `:app` were in `app/lint-baseline.xml` until M9 removed the legacy code and the baseline with it. `MissingTranslation` was informational until M23 and is an error again since. Version-check lint rules are off because Dependabot handles updates.
- Dependabot cannot update `gradle/verification-metadata.xml`, so its Gradle pull requests fail verification until someone runs `./gradlew --write-verification-metadata sha256 assemble lint test` on the branch.
- OSV-Scanner reads `gradle/verification-metadata.xml`, which includes build tooling. Eleven findings in tooling-only versions are ignored with reasons and an expiry in `osv-scanner.toml`. None ships in the APK.
- The release APK was 9.4 MB against the 8 MB budget, mostly `resources.arsc`. After M9 it is 2.8 MB. M21 checks the budget again.

| ID | Milestone | Exit criteria |
|---|---|---|
| M1 | Build modernisation: Kotlin DSL, version catalog, module split, AGP opt-outs removed, dependency verification, strict lint, CI on every push | Empty modules build. CI runs unit tests, lint and scans |
| M2 | `:core` validators, models, `AppError`, typed routes | Table-driven tests including path traversal, IDN, pasted URLs, bidi, malformed deep link routes |
| M3 | HTTP client with host-bound key injection | Tests: errors in a 200 body, 400, 401 and 403, 429 with `Retry-After`, no POST retry, no redirects, oversize body, malformed JSON, cancellation |
| M4 | `:platform` Keystore vault with multiple accounts and the encrypted profile index | Instrumented tests: invalidated key, corrupt file, no plaintext fallback, per-account isolation |
| M5 | Accounts, Session and AppLock state machines | Tests: no first-frame flash, background timeout, clock change, credential removal recovery, sign-in cancellation, `KeyRejected` per account, key replacement, account switch clears data |

### Stage 2. Data layer

| ID | Milestone | Exit criteria |
|---|---|---|
| M6 | NextDNS DTOs and repositories for every endpoint in section 3, catalogs included | Repository tests against recorded fixtures |
| M7 | SSE log stream with resume by `id`, reconnect with backoff, dedup and lifecycle awareness | Parser tests for partial lines, comments, oversize lines, reconnects |

Progress: Stage 2 (M6 and M7) done on 2026-12-15.

Notes from M7:

- `SseParser` follows the WHATWG event stream rules at the byte level. Chunks can split anywhere, including inside a UTF-8 character or a `\r\n`. A line over 64 KiB is never buffered, and the event it belongs to is dropped whole rather than delivered cut.
- `LogStream` emits `Connected`, `Entry`, `Reconnecting` and `Stopped` as a cold flow. It resumes with `?id=` after every reconnect and drops IDs it has already delivered.
- Backoff starts at 1 second (or the server's `retry`), doubles with up to 50% jitter and caps at 60 seconds. `Retry-After` on a 429 wins. Only a delivered event resets the count, so a server that accepts and closes at once still backs off. 401, 403 and 404 stop the stream, and 401 and 403 also report the key as rejected.
- There is no call timeout, because the server sends nothing until the first query (M0.2 finding 7). A connection silent for 5 minutes is replaced without reporting a failure, which also catches connections that died without closing.
- Collecting the flow is the lifecycle. The UI collects it with `WhileSubscribed`, and cancelling the collector cancels the HTTP call at once, which a test checks.
- A live check against the real API received a test query through `LogStream` with its event ID. That check was not committed.

Notes from M6:

- `NextDnsApi` in `:core` covers every profile-level endpoint of section 3 with typed results. `CatalogApi` covers the public catalogs and sends no key. `Catalogs` caches them for the session and does not cache failures. `ApiProfileDirectory` serves the session.
- Responses are parsed by hand from `JsonElement` instead of with the serialization compiler plugin. Readers are tolerant: missing optional fields read as null, unknown fields are ignored, and every boolean in the security, privacy, parental and settings sections is kept, so new toggles appear without an app update (M0.2 finding 5). Display strings go through `SafeText`. IDs and domains are kept exactly, so entries the app cannot parse can still be edited or removed.
- Recreation times the app cannot represent are reported per day in `unreadable`, not dropped, so saving the schedule never silently erases a day.
- A 401 or 403 from any call goes to one callback, which `Session.reportKeyRejected` will receive.
- The 35 fixtures in `core/src/test/resources/fixtures` were recorded from a temporary profile and scrubbed (their README says how). 30 tests check parsing and the method, path and body of every write.
- The serial mutation queue with optimistic overlay (section 6.3) belongs with the first editing screens in M13, where its behaviour can be tested against the UI state it feeds.
- New API facts, also in [API_VERIFICATION.md](API_VERIFICATION.md): `;series` must be sent unencoded, a Unicode domain is refused with code `format`, and new profiles start with logging off.

### Stage 3. App shell and design system

| ID | Milestone | Exit criteria |
|---|---|---|
| M8 | Design system: dynamic, fallback and contrast schemes, status roles, typography, shapes, icons with monochrome launcher layer, shared components, text selection behaviour ([#666](https://github.com/doubleangels/nextdnsmanager/issues/666)) | Screenshot tests for all schemes |
| M9 | Native shell: platform splash, BiometricPrompt, `FLAG_SECURE`, LocaleManager, connectivity, adaptive navigation ([#541](https://github.com/doubleangels/nextdnsmanager/issues/541)), state that survives fold and unfold ([#682](https://github.com/doubleangels/nextdnsmanager/issues/682)), Firebase and flavors removed, old dependencies removed | App starts, locks and navigates on phone, tablet and foldable |
| M10 | Onboarding and accounts: API key entry with validation, upgrade explainer, add, rename, switch and remove accounts ([#539](https://github.com/doubleangels/nextdnsmanager/issues/539)), key replacement, read-only role handling | UI tests |

Progress: M8, M9 and M10 done on 2026-12-16.

Notes from M10:

- Upgrading users are detected by the legacy preferences file that M9 deletes on first start. They see a one-time explainer (section 10.1): what changed, why a key is needed and where to find it, how it is stored, and that theme, app lock and error reporting reset. New installs go straight to sign-in.
- One `KeyForm` serves sign-in, "Add account", key replacement and the rejected-key screen. Keys are validated locally, then checked against `GET /profiles` before anything is stored. Errors are typed: bad format, refused key, network, storage, already added, and "this key sees none of this account's profiles", which asks before using it anyway. The key is never in saved instance state.
- Accounts: "Manage accounts" in App settings lists every account with its key suffix, and switches, renames (64 characters at most), replaces the key or removes it. Damaged vault entries are listed and can be removed. With two or more accounts the top bar shows the account switcher (monograms, the active one checked, "Add account" and "Manage accounts"). With one account only the profile switcher shows. Removing an account asks for authentication when app lock is on.
- A rejected key shows one screen for that account: replace the key in place, switch to another account, or remove it. Other accounts are unaffected.
- Read-only: viewers and unknown roles see a "View only" banner and an eye next to the profile name. `LocalCanEdit` carries the flag to the editing screens of M11 to M15.
- Session-only mode (section 7.4): when the Keystore is unavailable and nothing is stored yet, `Session` switches to `MemoryVault`, which seals entries with an in-memory key and never writes to disk. Sign-in explains it and the shell shows a notice. Sign out and wipe returns to secure storage for the next attempt. Four unit tests cover it.
- Compose UI tests run on the API 34 managed device in CI with a `TestApplication` that replaces only the profile directory, so the real activity, Keystore vault, session and navigation are exercised. They cover the upgrade explainer, key validation, navigation and back, state across recreation, adding, switching, renaming and removing accounts, view-only, replacing a rejected key, sign out and wipe, and the lock screen with and without a device screen lock.

Notes from M9:

- One build. The gms and foss flavors, Firebase, `google-services.json`, the Google Services and Sentry Gradle plugins, Sentry itself (back in M20, opt-in), `security-crypto`, AppCompat, AndroidX Biometric, `core-splashscreen` and Navigation 2 are gone. minSdk is 33 (D3). The release APK went from 9.4 MB to 2.8 MB. CI and the deploy workflow build `assembleRelease` and `bundleRelease`, and the release now has one APK.
- The legacy UI and data code is deleted, and with it `app/lint-baseline.xml`, so every module is lint clean with no baseline. Legacy strings and their translations stay, marked `tools:ignore="UnusedResources"`, for the screens that reuse them. Strings added in M9 are English only until M23. The PNG launcher fallbacks are gone (the adaptive icon always applies on 33+), and the monochrome layer reuses the foreground, which was byte-identical.
- Decision D2: on first start `LegacyData` deletes the old encrypted preferences, their Keystore master key and the Firebase and Sentry leftovers. Non-secret choices live in a plain `app` preferences file (active account, selected profile, lock timeout).
- `AppGraph` is the manual dependency graph. `NextDnsApplication` drives `Session.onForeground` and `onBackground` from `ActivityLifecycleCallbacks`, so the timer uses `elapsedRealtime` and the lock screen is the first frame after a timeout (H6). The platform splash stays up until the vault has been read.
- `DeviceAuth` wraps the platform `BiometricPrompt` with strong biometrics or the device credential. While the app's own prompt is up, the PIN screen stopping the activity does not count as leaving the app, otherwise turning app lock off would lock the app halfway through. If the user really leaves during the prompt, that still counts as leaving.
- The lock screen prompts once by itself and offers an Unlock button after that. With no screen lock left it offers only "sign out and wipe" (C3). `FLAG_SECURE` and a blank Recents thumbnail are on from the first frame until the vault says app lock is off.
- `NavigationSuiteScaffold` switches between bottom bar and rail by window size. Navigation 3 `NavDisplay` holds a back stack of Overview plus at most one destination, saved in the instance state. The activity handles size, density and orientation changes itself, so folding and unfolding never recreates it (#682). Language changes through `LocaleManager` do recreate it, and the back stack survives that.
- App settings has app lock, the lock timeout, lock now, language, sign out and wipe, and the version. Overview, Logs, Lists and Profile show a placeholder until M11 to M15. A minimal API key screen stands in for onboarding until M10. It keeps the key in `remember`, not `rememberSaveable`, so the key never reaches the saved instance state on disk.
- Nine screenshot references cover the phone bar, the tablet rail, an unfolded foldable, offline, app settings, both lock screens, the key screen and invalidated storage. They prove the layouts at each size. M10 added Compose UI tests that start and navigate the app on the managed device.
- `gradle/verification-metadata.xml` still lists the removed artifacts. They are harmless and go when the file is regenerated from scratch.

Notes from M8:

- The design system lives in `app/.../design`, next to the legacy UI, which M9 replaces. `AppTheme` provides the Material 3 scheme, the status roles, monospace text styles, reduced motion and explicit text selection colours.
- The fallback schemes (light and dark at standard, medium and high contrast) were generated with `@material/material-color-utilities` 0.4.0, the engine behind Material Theme Builder, using its Content scheme. The redesign spec added three palettes, each from one seed: Network Blue `#0061A4` (the default), Terminal Slate `#3A5A78` and Shield Emerald `#146C43`, so 18 schemes in all. App Settings offers them while dynamic colour is off. On Android 14+ the contrast level follows `UiModeManager.getContrast()` and updates live.
- Status roles (`blocked`, `allowed`, `neutral`) are computed at runtime from whichever scheme is in use, dynamic included. Red and green turn at most 15° toward the primary hue, then lightness is pushed until text pairs reach 4.5:1 (standard), 6:1 (medium) or 7:1 (high) and strong colours reach 3:1 or 4.5:1 against the surface. A unit test sweeps 72 wallpaper hues at three chroma levels, every contrast level, light and dark, and checks every pair.
- Shared components: `StatusLabel` (icon, word and colour), `MonoText` (monospace, bidi isolated, selectable, for #666), `SwitchRow` (the whole row toggles), `MessageState` (empty and error with one action), `Skeleton`, `ConfirmDialog` (explicit verb), `WebHandoffCard` and `AccountAvatar`.
- Icons stay on `material-icons-extended` (outlined, filled when selected). It matches Material Symbols Outlined for every icon the app uses and avoids a font download. The launcher icon already has a monochrome layer.
- Screenshot tests use Compose Preview Screenshot Testing (`com.android.compose.screenshot` 0.0.1-alpha16), which works with AGP 9.4. Ten references cover the six fallback schemes, dynamic light and dark from sample wallpapers, 200% font and right-to-left. CI runs `validateDebugScreenshotTest` (the `Gms` prefix went with the flavors in M9) and uploads the diffs when it fails. Update the references with `./gradlew :app:updateDebugScreenshotTest` after an intended change.
- Test sources held raw bidi control characters as inputs. They are now `\u` escapes, so no source file contains a hidden bidi character (lint `BidiSpoofing` and GitHub's warning).

### Stage 4. Parity features

| ID | Milestone | Exit criteria |
|---|---|---|
| M11 | Overview and analytics parity | Device filter, root toggle, reason drill-down, client IPs, custom range |
| M12 | Logs parity | Filters, raw mode, streaming, insights, time toggle, CSV download through "Save as" ([#712](https://github.com/doubleangels/nextdnsmanager/issues/712)), list-detail layout |
| M13 | Lists, security, privacy and parental parity | Live catalogs, TLD picker, recreation schedule, typed toggles, list limits |
| M14 | Setup parity | Private DNS status reading (section 6.5), endpoints, Private DNS guidance including the "configured but not working" state ([#698](https://github.com/doubleangels/nextdnsmanager/issues/698)), linked IP, DDNS, guides |
| M15 | Settings and profile parity | Retention, location, CA status, age verification (stored as `bav`), rewrites, sharing, create, duplicate, delete, leave, role awareness |

Progress: M11 done on 2026-12-16.

Notes from M11:

- `OverviewLoader` in `:core` loads 13 breakdowns and the status series with at most four requests at a time (section 6.3) and emits after each one, so every card fills in as it arrives and fails on its own with its own retry. A refresh keeps the old values on screen until the new ones land. GET retries stay in the client.
- Filters: 24h, 7d, 30d and 90d as segmented buttons, plus a date range picker for a custom range of up to two years back. A custom range runs from local midnight of the first day to the end of the last day, or now, with a bucket size that keeps the chart at 60 points or fewer. The device filter narrows every card except the device list that feeds it. "Group by root domain" sends `root=true` to the two domain lists only, because the API answers 400 to parameters it does not know.
- Reason drill-down: tapping a block reason opens a sheet with the domains it blocked. It uses `GET /analytics/domains?status=blocked&reason=<id>`, which is undocumented. It was checked against the test account on 2026-12-16: `reason=denylist` returned no rows and the recommended blocklist returned its one blocked domain ([API_VERIFICATION.md](API_VERIFICATION.md)).
- Client IPs show the ISP, city and country, with VPN and cellular tags. Devices without an ID read "Unidentified devices".
- The device filter sits in the Overview's filter row, not the top bar (section 9.2). The top bar already holds the account and profile switchers, and a filter that only applies to analytics belongs next to the range. Logs (M12) gets its own.
- `OverviewViewModel` lives as long as the activity, so moving between destinations does not reload. It reloads when the Overview comes back after a minute or more, starts from nothing on another profile or account, and drops everything when the session leaves `Active` (lock, sign-out, rejected key). Requests run in the account's scope, so a switch cancels them.
- The chart is drawn on a `Canvas`. TalkBack reads a summary instead (total, blocked, busiest interval). "Show as table" lists every interval with its values (M21). Bars always carry the count as text.
- Errors on screen come from `errorMessage(AppError)`, which maps every error to a short translated message. Raw exception text never reaches the UI.
- The first device test run found a real bug from M9: Navigation 3 keeps each entry's content lambda, so screens kept the session state from when they were opened, and an account switch left the old account on screen. Entries now read the shell's inputs through `rememberUpdatedState`. Device tests dump every window's semantics tree on a timeout, since CI keeps no screenshots.
- The shell takes a `ProfileDestination` slot, so the activity supplies real screens and previews keep the placeholder. Device tests now pass an `ApiClient` pointed at a closed local port, so fake keys never reach NextDNS and every analytics call fails as offline. A new UI test checks that sections fail on their own and that filters stay usable. Three screenshot references cover the phone, a filtered dark tablet with three columns, and loading, empty and failed cards.

Progress: M12 done on 2026-12-16.

Notes from M12:

- `LogFeed` in `:core` owns the list: the first page, paging by cursor, refresh, filters and live mode. A generation counter drops any page that comes back after the filter changed (H2). The list keeps at most 2,000 entries and stops paging once it is full.
- Filters: search (after a 400 ms pause), status (all, blocked, allowed, default, error), device and raw queries. `status=error` was checked against the test account on 2026-12-16. Filters go to the API. Live entries are matched against the same filter on the device, because the stream takes none.
- Live mode starts from the first page's `meta.stream.id`, so no entry is lost or shown twice between the page and the stream. It runs only while Logs is on screen (H3), reconnects with backoff and says so in a banner, and stops with the error when it gives up.
- Download: `ApiClient.download` sends the key once, expects a redirect, checks that the target is an allowed API host, then fetches it without the key and streams it to the file the user picked in "Save as" ([#712](https://github.com/doubleangels/nextdnsmanager/issues/712)). The file is CSV with a header row. A failed download deletes the half-written file. Other requests still never follow redirects.
- Insights: the detail pane shows the tracker (name, category, company, privacy policy) from the public trackers catalog, cached per session like the other catalogs. Adding a domain to the allowlist or denylist from a log entry says so when it is already listed.
- Clearing logs needs confirmation, and authentication when app lock is on. Viewers do not see it or the list buttons.
- Time shows as relative ("Just now", "5 min. ago") or as time of day, a stored preference.
- Layout: `NavigableListDetailPaneScaffold` from adaptive 1.2.0, so phones show the list and then the entry, and wide windows show both. Search is an `OutlinedTextField`, not the `SearchBar` named in section 9.3, because the M3 search bar expands into its own results view while Logs filters the list in place.
- Five screenshot references cover the phone list, live with filters in dark, a tablet with the detail and tracker, the empty search and the failed first page. A device test checks the offline error, retry, the status filter and the overflow menu.

Progress: M13 done on 2026-12-17.

Notes from M13:

- `EditableResource` in `:core` is the serial mutation queue of section 6.3. An edit shows at once as an overlay, moves into the base value when the server accepts it, and on a refusal only that edit is dropped, the error is shown and the value is fetched again. Fetches run in the same queue, so a refresh can never land between an accepted edit and its removal from the overlay and undo it on screen. Every editing screen uses it.
- Lists: one field both filters the list and adds to it, so a domain already listed shows before it is sent. Removal is a swipe with an undo snackbar, and also an accessibility action. Undo sends the entry back exactly as the API listed it, so entries the app's parser rejects can still be restored. Each list holds at most 5,000 entries (API_VERIFICATION.md, finding 15) and going over says so. Wide windows show both lists side by side instead of a list-detail pane, since a list entry has no detail to show.
- Security shows the 20 switches that work, in four groups. Four switches the API accepts but ignores are hidden (finding 14). Blocked TLDs use a full-screen picker with search and the ten Spamhaus-ranked extensions first.
- Privacy and parental control use the live catalogs. Brand names for natives and services live in `CatalogNames` in `:core` and are not translated. Category names are translated.
- Recreation times are picked from menus of the 48 half-hour steps the API keeps, not `TimePicker` as section 9.3 says, because `TimePicker` cannot be limited to 30-minute steps. Every save sends the whole schedule with a timezone, the device's when the profile has none (finding 16). Removing the last day asks first, because NextDNS then turns off every recreation flag (finding 17). Days set elsewhere with times the app cannot show are marked, and a notice says saving replaces them.
- Profile is now a hub of typed `Screen.Section` routes (Setup, Security, Privacy, Parental control, Settings), saved with the back stack, so later deep links can open them. Setup and Settings stay placeholders until M14 and M15.
- Viewers see "On" or "Off" as text instead of disabled switches, which were unreadable in dark mode.
- Four screenshot references cover Lists and five cover the hub and the three sections. A device test checks the offline Lists state and that a section survives recreation and returns to the hub on back.

Progress: M14 done on 2026-12-17.

Notes from M14:

- Private DNS status comes from `LinkProperties` and `NET_CAPABILITY_VALIDATED` on the default network, read by `PrivateDns` in `:platform` and classified by `PrivateDnsStatus` in `:core`. States: no network, not in use, automatic, and a hostname that is this profile, another profile or another provider. A hostname on a network that fails validation shows "set but not working" ([#698](https://github.com/doubleangels/nextdnsmanager/issues/698)). Android reports Off and Automatic without encryption the same way, and the card says so rather than guess.
- Endpoints (ID, DNS-over-TLS hostname, DNS-over-HTTPS URL, IPv6, DNSCrypt stamp) are built from the validated profile ID and an optional device name, never typed. Copies are marked sensitive. The device name uses `--` for spaces in both the hostname and the URL.
- Linking the current IP calls the update URL on `link-ip.nextdns.io` without the key (API_VERIFICATION.md, finding 19), through `ApiClient.fetchText`: HTTPS only, no retries, 1 KiB cap, and a refusal there never counts as a rejected key. The update URL is hidden until shown. DDNS is validated before sending, and `different` has its own message (finding 20).
- The status check is local. `test.nextdns.io` opens in the browser instead of being fetched, so the app talks only to the API hosts plus the update URL.
- Platform guides are short cards plus one link to the profile's setup page on my.nextdns.io, which keeps the official instructions current.
- Three screenshot references cover the phone, the failing state for a viewer in dark, and a tablet. The device test now opens Setup from the hub offline.

Progress: M15 done on 2026-12-17.

Notes from M15:

- Settings fetches settings, rewrites and, for owners only, members as one resource, so every edit goes through the mutation queue. Others never ask for members, so a refusal there can never look like a rejected key.
- Logs: the nine retention values and the three storage locations the API accepts (API_VERIFICATION.md, finding 21), shown only while logging is on.
- Block page CA status reads the user certificates in `AndroidCAStore` for a NextDNS subject, again on every start, and links to the certificate when it is missing.
- Rewrites accept an IP (A or AAAA) or a hostname (CNAME). A new rewrite cannot be removed until a refetch brings its server ID.
- Sharing: invite with Viewer or Editor, change roles and remove members or invites. Invites were tested only against `example.com`, which has no mail server.
- Profiles: rename, duplicate (the finding 4 recipe, in `ProfileCopy` in `:core`, reporting rewrites the rate limit refused), create and delete. Delete asks first and needs authentication when app lock is on. The session then reloads the profile list and selects the new profile. Leaving a shared profile opens the website, because it needs a second account to verify.
- "New profile" lives in Settings rather than the profile switcher, which shows nothing to switch to when there is one profile.
- Three screenshot references cover an owner, a viewer in dark and a tablet with logging off. The device test opens Settings from the hub offline.

Progress: M16 done on 2026-12-17.

Notes from M16:

- Share target (D8): `MainActivity` takes `ACTION_SEND` with `text/plain`, so no new exported component. `SharedText` in `:core` reads at most 4 KiB, takes the first link (or else the first word that is a domain) and offers its host and parent domains, at most four. The dialog waits until the session is unlocked and a profile is selected, then adds to the denylist or allowlist of that profile. Viewers are told they cannot add.
- Backup and restore (D11) live in the Settings profile group. A backup is the finding 4 reduction in a small envelope (`format`, `version`, `profile`, `rewrites`), written and read through the system document picker. Import refuses files over 1 MiB, other JSON and newer versions, runs the content through the same reduction again, and always creates a new profile. Rewrites refused by the rate limit are counted and reported, as for duplicate.
- Offline (D10): the shell banner already existed. Now the profile list and the profile sections retry by themselves when the network returns. Overview, Logs and Lists keep their retry buttons.
- "What's new" (D5) shows bundled notes once after an update, never on a fresh install or the first run after the legacy app, which has its own explainer. App settings can show them again.
- Screenshot references cover the share dialog, its result in dark and the release notes. A device test shares a link before sign-in and checks the dialog, the domain choice and the offline failure.

Progress: M18 done on 2026-12-25.

Notes from M18:

- Profile widget: a list layout and a compact single-profile layout, picked by size with `RemoteViews` size mapping. Colours come from the system dynamic palette (D15). It shows the active account's profiles and marks the one Private DNS uses, read from `LinkProperties` at each update. A tap copies the DNS-over-TLS hostname with the sensitive flag and opens Network and internet settings, since Android has no public intent for the Private DNS screen. The title opens the app on the profile in use.
- Data: the widget reads only the encrypted profile index and the app lock flag through `Vault.readIndex`, never an API key. With `setUnlockedDeviceRequired`, the index cannot be read while the device is locked, so the widget then says to unlock. `WidgetRows` in `:core` builds the rows and checks taps.
- App lock privacy (section 7.2): while app lock is on, rows show "Profile 1", "Profile 2" unless "Show profile names on the widget" is on in App settings. A tap still copies the hostname under app lock, since the hostname is what Private DNS settings shows anyway and opens nothing in the app.
- Untrusted input: taps go to `WidgetActionActivity`, which is not exported and checks the account and profile against the index. The "open" link goes to `MainActivity`, which waits until the session is Active (so app lock comes first), switches only to a stored account and selects only a listed profile. Anything else is dropped.
- Refresh: the session calls back when the index, the active account, app lock or the account list changes, including removal and sign-out, and the graph conflates the redraws. While the app runs, a change of Private DNS redraws too. Otherwise the widget updates every 30 minutes.
- The widget follows the active account. A per-widget account choice would need a configuration screen and was left out.
- The second widget is a 1x1 "Private DNS" button that opens network settings.
- Device tests cover sign-in, switching, removal and sign-out as the widget reads them, inflation of every layout, a link that selects a profile in another account, and forged links. Placing a widget on a launcher is not automated.

Progress: M19 done on 2026-12-25.

Notes from M19:

- Pinning: every profile screen (Overview, Logs, Lists, the Profile hub and its five sections) has "Add to home screen" in a new overflow menu in the top bar, shown when the launcher supports pinned shortcuts. The label is the screen and the profile, for example "Logs (Kids)".
- Recent screens: each profile screen shown is reported to the launcher and pushed as a dynamic shortcut, which the launcher ranks and trims. Under app lock they follow the widget rule: they are removed unless "Show profile names on the widget" is on. Pinned shortcuts keep the label the user chose to pin.
- Routes: a shortcut's ID and intent carry account ID, profile ID and screen name. `ShortcutRoutes` in `:core` validates each part. `MainActivity` waits until the session is Active, so app lock comes first, then switches account, selects the profile and opens the screen with Overview below it. A malformed route, an unknown account or profile, or a screen that is not a profile screen opens Overview instead.
- Cleanup (section 7.4): on every change of the profile index, shortcuts of removed accounts or profiles are disabled with "This profile is no longer in the app", and renamed profiles get new labels. Removing an account and signing out are covered, since both change the index. Nothing is cleaned up in session-only mode, where the index on disk says nothing.
- The session's index callback is now `onIndexChanged`, shared by the widget and the shortcuts.
- Device tests launch the exact intent a pinned shortcut sends, six tampered intents, and a shortcut while locked, which waits for unlock. Device tests can now fake a screen lock (`TestAuth`), since managed devices have none. Pinning itself needs launcher confirmation and is not automated.

Progress: M20 done on 2026-12-26.

Notes from M20:

- Sentry is back as `sentry-android-core` alone: no Gradle plugin, NDK, replay or OkHttp instrumentation (S3). Its two auto-start content providers are removed from the merged manifest and `io.sentry.auto-init` is false, so Sentry does not start, and sends nothing, until "Send crash reports" is turned on in App settings. A device test checks the provider list, `Sentry.isEnabled()` and that wiping turns reporting off.
- Options: no default PII, session tracking, breadcrumbs, screenshots, view hierarchy, threads, root check, tracing or frame tracking. `beforeSend` scrubs the message and exception values and drops breadcrumbs, request, user, server name, tags, extras and the device context. What reaches Sentry is the exception type, the scrubbed message, the stack trace and the release.
- `Scrubber` in `:core` removes URLs, email addresses, IPv4 and IPv6 addresses, domains, long tokens with letters and digits (API keys), and the session's profile IDs and names and account IDs and labels. Stack frames keep their class and file names through an allowlist of code package prefixes.
- C1: `CrashRecorder` in `:core` is the uncaught handler. It writes a scrubbed, capped trace to `no_backup` and always delegates, even when recording fails. When Sentry is on it sits in front and hands on to the recorder.
- "Share diagnostics" builds a text report (app and Android versions, device model, locale, counts of accounts and profiles, session state, app lock, connection, the kind of Private DNS setting and the last crash, scrubbed again) and opens the share sheet. Nothing is written to a file or sent by the app.
- The DSN is the legacy app's Sentry project, set as a build config field. `-PsentryDsn=` or `SENTRY_DSN` overrides it, and an empty value hides the setting. The Play Data safety form must list crash reports as optional (section 10).
- The release APK is 4.6 MB, under the 8 MB budget.

Progress: M21 done on 2026-12-26, except the measured budgets below.

Notes from M21:

- Chart table: "Show as table" under the queries chart lists one row per interval with its time, total and blocked counts. TalkBack reads each row as one item, and the header row is a heading.
- Screenshots at 200% font for Overview, Logs, Lists and the profile hub, and right to left (Arabic) for Overview, Logs and Lists, on top of the design system ones from M8. The Overview filter chips now wrap instead of scrolling sideways, so none is hidden off screen at large sizes. Rows that are meant to scroll (Logs filters) still do.
- `AccessibilityTest` runs the Accessibility Test Framework (`enableAccessibilityChecks`) on onboarding, Overview, Logs, Lists, the profile hub, all five profile sections, App settings and Manage accounts. It fails on missing labels, small touch targets, low contrast and duplicate descriptions.
- `FoldTest` (#682) resizes the window from a phone to an unfolded inner screen and back, three times, with a profile section open, and checks that the same screen stays open. It uses `DeviceConfigurationOverride.ForcedSize` instead of a foldable managed device, because the emulator images for foldables do not run headless in CI. A real fold also recreates the activity. That path relies on `rememberSaveable`, as the rotation tests already cover.
- Errors were already translated through `errorMessage` and `validationMessage`, and a search found no hardcoded UI text.
- Budgets: lint has 0 warnings, and the app compiles with 0 Kotlin warnings after moving the 30 deprecated `ListItem` calls to the trailing content form (rows are about 4 dp shorter, still well above 48 dp). The release APK is 4.6 MB against 8 MB.
- Not measured: cold start (under 500 ms) and jank (under 1%). `StartupBenchmark` compares no compilation with the baseline profile, but Macrobenchmark numbers from an emulator are not meaningful and no physical device is available here. Run `./gradlew :baselineprofile:connectedBenchmarkReleaseAndroidTest` on a mid-range phone before M26 and record the result here. A scrolling jank benchmark needs a signed-in account on the device, so it waits for the beta programme too.

Progress: M22 done on 2026-12-26. Report: [SECURITY_VERIFICATION.md](SECURITY_VERIFICATION.md).

Notes from M22:

- Every control in section 7 is mapped to MASVS v2 with a test or a written reason. MobSF 4.7.1 on the release APK and mobsfscan with semgrep on the source found nothing in app code that needed more than a justification, apart from the three fixes below. OSV is clean.
- Fixed: changing the log storage location now asks for authentication when app lock is on, and the row warns that it deletes the stored logs. Before, only delete profile, clear logs, remove account and sign out asked.
- Fixed: the widget receivers update only widget IDs the system holds for them (`ownWidgetIds`), so another app's forged update does nothing. A device test sends one.
- Fixed: `MainActivity` has an empty task affinity, against task hijacking.
- MobSF is not in CI. The scan takes about ten minutes and needs a local server. The report lists the commands to repeat it for each release candidate.

### Stage 5. Android extras requested by the community

These build on the typed routes from M2 and the profile index from M4, so they come after the screens they link to exist.

| ID | Milestone | Exit criteria |
|---|---|---|
| M16 | Share target, profile backup and import, offline state, "What's new" screen | Tests for shared URL parsing and backup round trips |
| M17 | Removed. Private DNS switching was dropped (D13). Status reading is part of M14 | None |
| M18 | Home screen widgets ([#626](https://github.com/doubleangels/nextdnsmanager/issues/626)): profile list widget and "Open Private DNS settings" widget, app lock privacy option | Instrumented tests for widget updates, deep links and account removal |
| M19 | App shortcuts ([#604](https://github.com/doubleangels/nextdnsmanager/issues/604)): pin any screen of any profile, dynamic recent shortcuts, cleanup on account or profile removal | Instrumented tests for pinned shortcut intents, validation of tampered intents, app lock on shortcut launch |

### Stage 6. Hardening

| ID | Milestone | Exit criteria |
|---|---|---|
| M20 | Telemetry and diagnostics: Sentry instrumentation off, scrubber tests, fixed uncaught handler, local diagnostics export | No network calls before opt-in |
| M21 | Accessibility, polish and performance: TalkBack pass, chart tables, 200% font, RTL, localized errors, foldable posture tests, budgets met ([#682](https://github.com/doubleangels/nextdnsmanager/issues/682), [#541](https://github.com/doubleangels/nextdnsmanager/issues/541)) | Screenshot and Macrobenchmark results |
| M22 | Security verification: MASVS mapping including the widget, share target and shortcuts, biometric re-auth for destructive actions, MobSF scan, OSV clean | Report committed |

### Stage 7. Release readiness

| ID | Milestone | Exit criteria |
|---|---|---|
| M23 | String freeze and translation round | All locales complete or explicitly deferred |
| M24 | Store and docs: listing, screenshots, Data safety, permission review, privacy policy, README, FAQ (including Private DNS setup and multiple accounts), SECURITY, ADRs | Reviewed and merged |
| M25 | Legacy branch final release with in-app notice and the last FCM push (outside this branch) | Shipped at T-8 weeks |
| M26 | Beta programme: internal, closed, open | Crash-free budget met, parity checklist and section 4 issues signed off |

Progress: M23 and M24 done on 2026-12-26. M24 still needs the maintainer's review and merge.

Notes from M23:

- String freeze: 97 unused strings were removed from the base and every locale. The base has 534 strings. Ten are marked `translatable="false"` because they are labels or formats that read the same in every language (protocol names such as DoH and IPv6, Web3, VPN, the Android and Windows guide titles, the list tab count and the shortcut label).
- All 13 locales (de, es, fi, fr, in, it, ja, nl, pl, pt, sv, tr, zh) now translate every string, including all plural quantities each language needs. The 12 legacy human translations were kept as they were.
- Style per locale: formal Sie (de), vous (fr), Anda (in) and polite forms (ja, tr), informal tú (es), tu (it), je (nl), du (sv) and the informal imperative (fi, pl). Portuguese is European. Chinese is Simplified. Cache Boost and CNAME Flattening stay in English, as on my.nextdns.io.
- These translations are machine assisted. They were checked against a glossary, and lint validates placeholders and plurals, but a native speaker has not read them. Before release they go to Weblate or the Tally form for review, and anything a reviewer flags is fixed before M26.
- `app/lint.xml` is gone, so `MissingTranslation` is an error in every build. The old `check-strings.py` was deleted. CI never ran it, it counted untranslatable strings as missing, and lint already fails on what it checked: `MissingTranslation`, `ExtraTranslation`, `StringFormatMatches`, `StringFormatCount`, `MissingQuantity` and `Typos`.
- Screenshot tests render Security and Settings in German and Setup in Finnish, the two locales with the longest words. Nothing clips.

Notes from M24:

- README, CONTRIBUTING and SECURITY were rewritten for the native app. The README FAQ covers the API key, Private DNS setup (and why the app can't switch it), multiple accounts, the account website, F-Droid, Sentry, widget names and supported versions. New: [ARCHITECTURE.md](ARCHITECTURE.md), ADRs 0001 to 0014 in [adr/](adr/README.md), [PRIVACY_POLICY.md](PRIVACY_POLICY.md) and [PLAY_STORE.md](PLAY_STORE.md) (listing sources, Data safety answers, permission review, content rating and the pre-beta checklist).
- The privacy policy is source text. The page at the policy URL still has the old WebView wording and must be replaced before the beta opens. This repository can't publish it.
- The app had no in-app link to the privacy policy, source, issue tracker, translation form or donations. About in App settings now lists them, with the non-affiliation disclaimer. Unused URL strings were removed from `donottranslate.xml`.
- D7 (favicons always) had never been built. It was added after M24's first commit: log rows (status as a badge), list entries and Overview top domains show icons from `favicons.nextdns.io`, with monograms while loading and on failure. The service only accepts sizes 16, 32 and 48 and answers 404 for unknown sites. The privacy policy, the Data safety notes and ADR 0008 were updated in the same change. Store screenshots show monograms, because previews have no network.
- Store screenshots come from `Store*` previews that put the real screens with sample data inside the shell, at 1079x2158 (phone, 8) and 1920x1200 (tablet, 3). `scripts/store-screenshots.sh` renders them and replaces the fastlane images. The old WebView screenshots, the 7-inch set and the TV banner were deleted. The feature graphic was a flat blue rectangle and now shows the icon, name and tagline. The store icon is 512x512, built from the launcher layers (it was 192x192, below Play's minimum).
- Listing text and release notes were rewritten in all 17 store locales, from the same translations as the app. Like those, they need a native speaker's read before release.
- The version is now 6.0.0 (code 300). The gap from 274 leaves 275 to 299 for the legacy branch's last releases in M25, since Play only accepts rising codes.
- Section 10.7: the icon and graphics are an original shield, and the app bundles no NextDNS artwork, so nothing needs replacing.

### Stage 8. Launch and follow-up

| ID | Milestone | Exit criteria |
|---|---|---|
| M27 | Staged production rollout and launch announcements. Close the resolved issues in section 4 | 100% rollout |
| M28 | F-Droid retirement merge request, README cleanup | Listing disabled |
| M29 | Retrospective and v1.1 planning (encrypted offline cache) | Plan committed |

---

## 13. Risks

| Risk | Likelihood | Impact | Mitigation |
|---|---|---|---|
| Undocumented endpoints reject API keys | Medium | Setup, sharing and recreation drop to web hand-off | Verify in M0.2 before building them |
| F-Droid users do not see the notice | Medium | Users stuck on an old build | Four-week notice window, README, community posts |
| Upgrading users abandon the app at the API key step | Medium | Uninstalls, poor reviews | Explainer screen, clear instructions, beta feedback on copy |
| NextDNS API breaking changes (the API is still labelled beta) | Medium | Features break | Typed decoding with `Unknown`, fixture tests, fast release pipeline |
| Parity scope delays launch | Medium | Late release | Stage 4 and Stage 5 milestones are independent. Lower-value items can ship in v1.1 |
