# Security verification (M22)

Verified on 2026-12-26 against version 5.5.25 (274), release build, commit after M21. This maps every control in section 7 of the [rewrite plan](REWRITE_PLAN.md) to OWASP MASVS v2 and names the test or the reason behind it. Re-run the scans in "How to repeat" for each release candidate.

Test names are `Class.method`. Core tests run on the JVM (`./gradlew test`). Device tests run on a Gradle Managed Device in CI (`:app:api34DebugAndroidTest`, `:platform:api34DebugAndroidTest`).

## Summary

- MobSF 4.7.1 static scan of the release APK: no high findings in app code. The one high finding is "missing code signing certificate", because the scan used the unsigned CI build. Play builds are signed in the deploy workflow.
- mobsfscan with semgrep on the source: one error, a false positive (StrandHogg 2.0, see below), and informational items, each justified below.
- OSV-Scanner: clean. Ignored advisories are all in build tooling or androidTest only, each with a reason and an expiry in `osv-scanner.toml`.
- Fixed during M22:
  - Changing the log storage location now asks for authentication when app lock is on, like the other destructive actions. The row also says that changing it deletes the stored logs.
  - The widget receivers update only widget IDs the system holds for them. A forged update with other IDs does nothing.
  - `MainActivity` has an empty task affinity.

## MASVS mapping

### MASVS-STORAGE

| Control | Evidence |
|---|---|
| STORAGE-1. The API key is encrypted with an AES-GCM key in Android Keystore. No plaintext ever reaches disk, and there is no plaintext fallback | `VaultTest.noPlaintextOnDisk`, `VaultTest.noPlaintextFallbackWhenKeystoreUnavailable`, `KeystoreVaultTest.fileLivesOutsideBackupsAndHoldsNoPlaintext`, `KeystoreVaultTest.roundTripAcrossInstances` |
| STORAGE-1. Entries are bound to their account, so swapping them in the file fails authentication. Damage is reported, never reset silently | `VaultTest.perAccountIsolationSwappedEntriesFail`, `VaultTest.wrongKeyMarksAccountsDamagedNotPlaintext`, `VaultTest.truncatedEntryIsDamagedNotFatal`, `KeystoreVaultTest.swappedEntriesFailAuthentication`, `KeystoreVaultTest.corruptFileIsReportedNotReset` |
| STORAGE-1. A lost or invalidated Keystore key never yields data. Recovery is "sign out and wipe" | `KeystoreVaultTest.lostKeystoreKeyNeverYieldsData`, `VaultTest.invalidatedKeyIsReported`, `SessionTest.invalidatedKeystoreKeyRecoversThroughWipe` |
| STORAGE-1. The widget and shortcut profile index is encrypted with the same vault. The widget reads only the index, never keys | `VaultTest.indexViewReadsOnlyTheIndexOfStoredAccounts`, `VaultTest.indexRowsMustBelongToTheAccount`, `VaultTest.profileIndexPerAccount` |
| STORAGE-1. Removing the last account deletes the file and the Keystore key | `VaultTest.removingTheLastAccountDeletesFileAndKey`, `KeystoreVaultTest.removingLastAccountDeletesFileAndKeystoreKey` |
| STORAGE-2. No backups: `allowBackup="false"`, and the data extraction rules exclude shared preferences, databases and files from cloud backup and device transfer. The vault lives in `no_backup` | Manifest, `res/xml/backup_rules.xml`, `res/xml/data_extraction_rules.xml`, `KeystoreVaultTest.fileLivesOutsideBackupsAndHoldsNoPlaintext` |
| STORAGE-2. No logging in release. App code has no `Log` or `println` calls (checked with grep). Library log lines in the APK (Compose, OkHttp platform warnings, ProfileInstaller, Sentry) carry no app data | MobSF `android_logging`: all 32 hits are in libraries |
| STORAGE-2. Clipboard. The DNS hostname copied by the widget and the setup screen carries `EXTRA_IS_SENSITIVE`, so it is hidden from clipboard previews | MobSF `android_clipboard_copy`: the single call site sets the flag |
| STORAGE-2. No HTTP cache. Log downloads and backups are written only where the user picks in "Save as" | `ApiClient` builds OkHttp without a cache. `LogDownloadTest`, `ShareAndBackupTest.backupRoundTrip` |
| STORAGE-2. The crash record in `no_backup` is scrubbed and capped, and wiped on sign out | `DiagnosticsTest` (5 tests), `TelemetryTest.optingInStartsSentryAndSigningOutStopsIt` |

### MASVS-CRYPTO

| Control | Evidence |
|---|---|
| CRYPTO-1. Only platform crypto: AES-256-GCM through Android Keystore, random IVs from the Keystore cipher. No custom algorithms | `platform/vault/KeystoreVaultKey` (StrongBox when available), `KeystoreVaultTest` |
| CRYPTO-2. Account IDs come from `SecureRandom`. `kotlin.random.Random` is used only for retry jitter, which needs no secrecy | `core/model/Ids.kt`, `ApiClient`, `LogStream` |
| MobSF "insecure random" and "SHA-1" | All hits are in libraries (Compose animation, Kotlin collections, Sentry option hashing). None protect app data |

### MASVS-AUTH

| Control | Evidence |
|---|---|
| AUTH-1. The API key is validated before it is stored. A rejected key is never kept, and a 401 affects only that account | `SessionTest.rejectedKeyIsNotStored`, `SessionTest.cancelledSignInStoresNothing`, `SessionTest.keyRejectionAffectsOnlyThatAccount`, `SessionTest.a401WhileLoadingProfilesMovesToKeyRejected` |
| AUTH-2. App lock uses the platform `BiometricPrompt` with a strong biometric or the device credential. A cold start shows no account data before unlock | `SessionTest.coldStartWithAppLockNeverShowsAccountDataBeforeUnlock`, `AppLockTest` (6 tests), `AppFlowTest` |
| AUTH-2. The lock timeout uses the monotonic clock, and a clock that runs backwards locks | `SessionTest.backgroundTimeoutUsesTheMonotonicClock`, `SessionTest.aClockThatRunsBackwardsLocks`, `SessionTest.immediateTimeoutLocksAsSoonAsTheAppLeaves` |
| AUTH-2. The app lock flag is authenticated inside the vault, so it cannot be turned off by editing the file | `VaultTest.appLockFlagCannotBeFlippedInTheFile` |
| AUTH-3. Re-authentication for destructive actions while app lock is on: delete profile, clear logs, change log location, remove account, sign out and wipe, and turning app lock on or off | `MainActivity.reauthenticate`, `removeAccount`, `signOutAndWipe`, `setAppLock`. Device tests fake the screen lock with `TestAuth`, since managed devices have none. `ShortcutTest` covers app lock before a shortcut opens |
| AUTH-3. If the screen lock is removed, only "sign out and wipe" is offered. There is no bypass | `SessionTest.removedScreenLockOffersOnlyWipe` |

### MASVS-NETWORK

| Control | Evidence |
|---|---|
| NETWORK-1. HTTPS only. `cleartextTrafficPermitted="false"`, and the client refuses plain HTTP | `res/xml/network_security_config.xml`, `ApiClientTest.keyNotSentOverPlainHttpWhenHttpsRequired`, MobSF network config: secure |
| NETWORK-1. `X-Api-Key` is attached only to `api.nextdns.io`. Redirects are not followed | `ApiClientTest.keyNeverSentToOtherHosts`, `ApiClientTest.redirectsAreNotFollowed` |
| NETWORK-2. No certificate pinning (D4). The NextDNS API uses public CAs that rotate. Pinning would brick the app on rotation, and system trust anchors only (no user CAs) stop an installed proxy certificate | Decision D4. MobSF reports "SSL pinning" as present because OkHttp's `CertificatePinner` class is in the APK. The app does not use it |
| Certificate Transparency (mobsfscan info) | Not enforced by the app. Enforcing it on every supported Android version needs a third-party library. With no pinning and system trust anchors only, the threat model does not justify one |

### MASVS-PLATFORM

| Control | Evidence |
|---|---|
| PLATFORM-1. Exported components: only `MainActivity` (launcher, share target) and the two widget receivers. `WidgetActionActivity` and every other component are not exported | MobSF: 0 exported activities besides the launcher, 0 services, 0 providers, 3 receivers (two widgets, `ProfileInstallReceiver` protected by `DUMP`) |
| PLATFORM-1. Widget receivers must be exported for the system to reach them. They handle only `onUpdate`, and only for widget IDs the system holds for them. A forged broadcast with other IDs is ignored | `WidgetIds.ownWidgetIds`, `WidgetTest.aForgedUpdateWithForeignIdsIsIgnored` |
| PLATFORM-1. Shortcut and widget intents are untrusted. Routes are parsed and validated against stored accounts and profiles, and unknown values fall back to Overview | `ShortcutRoutesTest`, `RouteAndErrorTest.malformedRoutes`, `RouteAndErrorTest.unknownDestinationOpensOverview`, `RouteAndErrorTest.resolveAgainstStoredAccounts`, `ShortcutTest` (six tampered intents), `WidgetTest.anUnknownWidgetLinkKeepsWhatIsOpen` |
| PLATFORM-1. The share target accepts only text, reduces it to a domain and its parents, and adds nothing without the user picking a list | `ShareAndBackupTest.sharedLinksGiveTheHostAndItsParents`, `ShareAndBackupTest.sharedTextWithoutADomainGivesNothing` |
| PLATFORM-1. Profile backup import validates and reduces hand-edited files | `ShareAndBackupTest.handEditedFilesAreReducedAgain`, `ShareAndBackupTest.badFilesAreRefused` |
| PLATFORM-1. Mutable `PendingIntent` (mobsfscan info). The widget list's click template is mutable so each row can fill in its account and profile. Its component is explicit, so a fill-in cannot redirect it, and `WidgetActionActivity` validates what arrives | `ProfileWidget.copyTemplate`, `WidgetActionActivity` uses `WidgetRows.hostnameFor` |
| PLATFORM-1. Task hijacking. `MainActivity` and `WidgetActionActivity` have an empty task affinity. mobsfscan still reports StrandHogg 2.0 because it reads `targetSdk` from the source manifest, where it is unset (Gradle sets 37). The OS fixed StrandHogg 2.0 in Android 10, and minSdk is 33 | False positive |
| PLATFORM-2. No WebView. The legacy WebView screens are gone | No `WebView` in the APK's app code |
| PLATFORM-3. `FLAG_SECURE` and no Recents thumbnail while app lock is on. While locked, the widget shows profile names only if the user allows it | `MainActivity` (`setRecentsScreenshotEnabled`), `WidgetRowsTest`, `WidgetTest` |
| PLATFORM-3. Tapjacking (mobsfscan info). Android 12 and later block touches through untrusted overlays for every app, and minSdk is 33 | Platform control |

### MASVS-CODE

| Control | Evidence |
|---|---|
| CODE-1. minSdk 33, targetSdk 37 | `app/build.gradle.kts` |
| CODE-2. No in-app update mechanism. Updates come from Play | Not applicable |
| CODE-3. Dependencies: exact pins, Gradle dependency verification (sha256), wrapper validation, OSV-Scanner and secret scanning in CI | `gradle/verification-metadata.xml`, `.github/workflows/ci.yml`, `osv-scanner.toml` |
| CODE-4. Server data is untrusted: typed decoding, `Unknown(raw)` for unknown enums, 4 MiB body cap, 64 KiB SSE line cap, control and bidi characters stripped | `ApiClientTest.oversizeBodyIsRejected`, `ApiClientTest.malformedJson`, `ApiClientTest.unknownErrorCodesAreKept`, `SseParserTest.oversizeLineDropsItsWholeEvent`, `SafeTextAndPathTest.stripRemovesBidiControlAndInvisible`, `ValuesTest`, `NextDnsApiTest` |
| CODE-4. Input validation for keys, IDs, domains (IDN to ASCII, lengths), IP literals and URL path segments, which are encoded one at a time with `.` and `..` rejected | `ValuesTest`, `DomainNameTest`, `IpLiteralTest`, `SafeTextAndPathTest.pathSegments`, `ApiClientTest.pathSegmentsAreEncodedAndTraversalRejected` |

### MASVS-RESILIENCE

Out of scope by the threat model (section 7.2: rooted or compromised OS). The app holds the user's own API key and does nothing a rooted owner could not do through the NextDNS website. So there is no root detection, attestation (mobsfscan "SafetyNet"), or anti-tampering. R8 shrinks and obfuscates the release build. MobSF's "root detection", "anti_vm" and "anti_debug" hits come from Sentry and AndroidX device checks, not from app logic.

### MASVS-PRIVACY

| Control | Evidence |
|---|---|
| PRIVACY-1. Permissions: `INTERNET`, `ACCESS_NETWORK_STATE`, `USE_BIOMETRIC`, and the system-generated dynamic receiver permission. No location, contacts, storage or phone permissions | MobSF permission list |
| PRIVACY-1. No analytics. Firebase is removed. Sentry, the one tracker MobSF lists, is off until the user turns on "Send crash reports", and nothing starts before that | `TelemetryTest.nothingStartsBeforeOptIn`, merged manifest without Sentry providers, `io.sentry.auto-init=false` |
| PRIVACY-2. Crash reports are scrubbed of URLs, emails, IPs, domains, long tokens, and the session's profile IDs, names and account labels. Breadcrumbs, request, user, tags, extras and device context are dropped | `DiagnosticsTest`, `Telemetry.startSentry` `beforeSend` |
| PRIVACY-3. "Share diagnostics" builds a scrubbed text report and opens the share sheet. The app sends nothing itself | `DiagnosticsTest`, `MainActivity.shareDiagnostics` |
| PRIVACY-4. Sign out and wipe removes keys, the index, shortcuts, widgets' data, the crash record and Sentry state | `SessionTest`, `WidgetTest.theWidgetFollowsSignInSwitchingAndAccountRemoval`, `TelemetryTest.optingInStartsSentryAndSigningOutStopsIt` |

## MobSF findings and dispositions

| Finding | Severity | Disposition |
|---|---|---|
| Missing code signing certificate | high | The scan used the unsigned CI APK. Release builds are signed in the deploy workflow |
| Widget receivers not protected | warning | Required by the widget framework. Hardened with `ownWidgetIds` and tested |
| `ProfileInstallReceiver` protected by `DUMP` | warning | AndroidX. `DUMP` is a signature permission, so only the shell and system hold it |
| Hardcoded sensitive information | warning | False positive. All 17 hits are Kotlin `toString` output such as `NavEntry(key=…)` |
| Insecure random | warning | Library code, and retry jitter in app code. No security use |
| External storage, `su` detection | warning | Sentry's root checker, which the app turns off |
| SHA-1 | warning | Sentry option hashing. Not used for security |
| Privacy tracker (Sentry) | warning | Opt-in only, see PRIVACY-1 |
| Logging | info | Library code only, see STORAGE-2 |
| Clipboard | info | Sets `EXTRA_IS_SENSITIVE` |
| Secret in strings | info | The Sentry DSN public key. Sentry designs it to ship in clients. It can only submit events |

## How to repeat

Run these for each release candidate. They need Python 3.10 or later and a JDK, and take about ten minutes.

```sh
./gradlew assembleRelease
python3 -m venv .venv-mobsf && .venv-mobsf/bin/pip install mobsf mobsfscan semgrep
# MobSF reads its REST API key from MOBSF_API_KEY.
MOBSF_API_KEY=<any local value> .venv-mobsf/bin/mobsf 127.0.0.1:8765 &
curl -F file=@app/build/outputs/apk/release/app-release-unsigned.apk -H "Authorization: $MOBSF_API_KEY" http://127.0.0.1:8765/api/v1/upload
curl -X POST --data "hash=<hash from upload>" -H "Authorization: $MOBSF_API_KEY" http://127.0.0.1:8765/api/v1/scan > mobsf.json
PATH=.venv-mobsf/bin:$PATH mobsfscan --json -o mobsfscan.json core/src/main app/src/main platform/src/main
```

Compare against the dispositions above. Any new finding in app code, or a new exported component, blocks the release until it is fixed or justified here.
