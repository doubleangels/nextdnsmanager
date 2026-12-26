# Architecture

NextDNS Manager is a native Android client for the [NextDNS API](API_VERIFICATION.md). It has no backend. Everything runs on the phone, and the only servers it talks to are NextDNS (and Sentry, if the user turns on crash reports).

Why things are built this way is recorded in the [decision records](adr/README.md). The security model is in [SECURITY.md](../SECURITY.md).

## Modules

```
:core              Pure Kotlin/JVM, no Android. Most of the logic and most of the tests.
:platform          Android services without UI.
:app               Compose UI, view models, widgets, shortcuts and the dependency graph.
:baselineprofile   Baseline profile generator and startup benchmark.
```

Dependencies point one way. `:app` depends on `:platform` and `:core`, and `:platform` depends on `:core`. `:core` knows nothing about Android, so it runs on the JVM with plain JUnit tests and needs no emulator. It compiles with explicit API mode and warnings as errors, and CI requires at least 85% line coverage.

### `:core`

| Package | What it holds |
| --- | --- |
| `favicon` | `FaviconUrl`, the URL format of NextDNS's icon service. |
| `net` | `ApiClient` on OkHttp. No cache, no redirects, bounded response sizes, and an interceptor that adds `X-Api-Key` only for the NextDNS API hosts. |
| `api` | DTOs and typed calls for every NextDNS endpoint the app uses, and the catalogs (blocklists, services, TLDs and so on). |
| `error` | `AppError`, the sealed type every failure maps to, and `ApiResult`. |
| `model`, `analytics`, `logs`, `stream`, `setup` | Domain models, analytics queries, log paging and filters, the server-sent events parser for live logs, and Private DNS hostname logic. |
| `edit` | `EditableResource`, which serialises writes to one resource and shows pending edits as an optimistic overlay. A failed edit removes only itself. |
| `session` | The `Session` state machine (accounts, the selected profile, key rejection) and app lock timing on an injected clock. |
| `vault` | The `Vault` interface for API keys, with an in-memory version for devices without secure storage. |
| `validation`, `text` | Validators for every kind of input, and sanitising of text from the server. |
| `route`, `shortcut`, `widget`, `share`, `backup`, `diagnostics` | Typed screen routes and their parsing from untrusted intents, the widget's profile index, shared text parsing, the profile backup format and the scrubbed diagnostics report. |

### `:platform`

| Package | What it holds |
| --- | --- |
| `vault` | The Keystore-backed vault. AES-256-GCM, StrongBox where available, usable only while the phone is unlocked, written with `AtomicFile`. |
| `auth` | `DeviceAuth`, the wrapper around `BiometricPrompt`. |
| `net` | Connectivity and Private DNS status from `ConnectivityManager` and `LinkProperties`. |
| `prefs`, `locale`, `cert`, `legacy` | App preferences, per-app language, the NextDNS block page certificate check and clean-up of data left by the old app. |

### `:app`

One package per area: `overview`, `logs`, `lists`, `profile` (setup, security, privacy, parental control and settings), `accounts`, `onboarding`, `share`, `shell` (navigation, lock screen and App settings), `widget`, `shortcuts`, `diagnostics` and `design` (theme, shared components and the favicon loader, which has its own HTTP client without the API key). The theme is Material 3 Expressive: expressive motion, rounder shapes, and Plus Jakarta Sans (SIL OFL 1.1, licence in `app/src/main/assets/licenses`) for display, headline and title text. Settings-style screens put rows in `ListGroup` surfaces under a `GroupHeading`.

`AppGraph` is the hand-written dependency graph. It is created once in `NextDnsApplication` and passed to view models. There is no DI framework.

## How a screen works

1. A typed route `(account, profile, destination)` identifies every screen. The same routes are used by navigation, shortcuts and the widget, so all three go through one parser that checks the account and profile exist.
2. Navigation 3 keeps the back stack, and saves it across process death.
3. Each screen has a view model with one immutable state, exposed as a `StateFlow` and collected with `collectAsStateWithLifecycle`.
4. The view model calls `:core`, which returns `ApiResult`. Errors become `AppError` and the screen shows a localised message with a retry.
5. Each section of a screen loads and fails on its own, so one failed chart doesn't blank the Overview.
6. Writes go through `EditableResource`. The UI updates at once, the request runs in order with other writes to the same resource, and a failure rolls back only that edit.

Reads are retried at most twice, honouring `Retry-After`. Writes are never retried automatically. Data refreshes when the app returns to the foreground, so changes made on the website show up.

## Accounts and the session

- Any number of accounts. Each has an ID, a label and the last four characters of its key. The key itself is only in the vault.
- `SessionState` is one of `Initializing`, `StorageUnavailable`, `NoAccounts`, `Locked`, `Active` or `KeyRejected`.
- Switching accounts cancels the old account's work and clears its data from memory before the new one loads.
- A 401 or 403 moves only that account to `KeyRejected`, where the user can replace the key.

## Data on the phone

| Where | What |
| --- | --- |
| Memory only | Decrypted API key for the session, statistics, logs and catalogs. Cleared on profile switch, account switch and sign out. |
| Vault file (encrypted) | API keys, one per account. |
| Profile index (encrypted) | Account ID, profile ID and profile name, for the widget and shortcuts when the app isn't running. |
| Preferences | Active account and selected profile, app lock timeout, crash report opt-in, widget name visibility and the log time format. Android keeps the per-app language. |
| Files the user chooses | Log downloads and profile backups, through the system "Save as" dialog. |

There is no HTTP cache and no database.

## Testing

| Layer | Tool | Where |
| --- | --- | --- |
| Logic, parsing, validation, API calls against recorded fixtures | JUnit 4 | `core/src/test` |
| Vault, Private DNS, preferences on a device | AndroidX Test | `platform/src/androidTest` |
| Navigation, screens, widgets, shortcuts, accessibility checks, fold sizes | Compose UI tests on a managed API 34 emulator | `app/src/androidTest` |
| Every screen in light, dark, large font, right to left, German and Finnish, phone and tablet | Compose Preview Screenshot Testing | `app/src/screenshotTest` |
| Cold start with and without the baseline profile | Macrobenchmark | `baselineprofile` |

Device tests point the app at a closed local port, so they never reach NextDNS.
