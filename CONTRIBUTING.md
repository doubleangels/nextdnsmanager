# Contributing

Contributions are welcome. That includes bug fixes, features, translations and documentation.

For anything bigger than a small fix, please open an issue first, so we can agree on the approach before you spend time on it. Read the [architecture overview](docs/ARCHITECTURE.md) and the [decision records](docs/adr/README.md) too. Some features, such as switching Private DNS from the app, were left out on purpose.

## Building

You need JDK 21 and the Android SDK. Open the project in Android Studio, or use the Gradle wrapper.

```sh
./gradlew assembleDebug                 # debug APK in app/build/outputs/apk/debug
./gradlew installDebug                  # install on a connected phone or emulator
```

The debug build uses the same application ID as the store version, so uninstall one before installing the other. Builds include the project's Sentry DSN, so crash reports from users who turn them on reach the maintainer. Pass `-PsentryDsn=` to build without the crash report option.

## Checks

CI runs these on every push and pull request, and a pull request needs them green.

```sh
./gradlew test :core:jacocoTestCoverageVerification :app:validateDebugScreenshotTest
./gradlew lint lintRelease
./gradlew assembleRelease :baselineprofile:assemble
./gradlew :platform:api34DebugAndroidTest :app:api34DebugAndroidTest    # managed emulator, slow
```

- **Unit tests** live in `:core` (JUnit 4) and must keep line coverage at 85% or more.
- **Lint** treats every warning as an error, in every module, with no baseline. That includes missing translations.
- **Kotlin** compiles with warnings as errors in `:core`, which also uses explicit API mode.
- **Screenshot tests** compare Compose previews in `app/src/screenshotTest` with the images in `app/src/screenshotTestDebug/reference`. After an intended UI change, run `./gradlew :app:updateDebugScreenshotTest`, look at every changed image and commit them with the change. The `Store*` previews double as the Google Play screenshots. Run `scripts/store-screenshots.sh --no-render` after updating them to copy them into fastlane.
- **Device tests** run on a Gradle managed emulator (API 34). They never reach NextDNS, because the app under test points at a closed local port.
- **Dependencies** are pinned in `gradle/libs.versions.toml` and checked against `gradle/verification-metadata.xml`. After adding or updating one, run `./gradlew --write-verification-metadata sha256 assemble lint test --no-configuration-cache` and review the diff.

## Code

- Modules and layers are described in [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md). Logic that doesn't need Android belongs in `:core`, with tests.
- Parse and validate input at the boundary with the validators in `:core`. That includes anything from the API, intents, shortcuts, widgets and shared text.
- Never log API keys, profile IDs, domains or IP addresses, and never put real ones in tests or fixtures. The fixtures in `core/src/test/resources/fixtures` are scrubbed recordings, and their README says how.
- Every screen needs a screenshot preview. New interactive elements need a content description and a touch target of at least 48 dp.
- User-facing text goes in `app/src/main/res/values/strings.xml`. Text that must not be translated goes in `donottranslate.xml` or gets `translatable="false"`.

## Translations

The app ships in 14 languages. If you spot a wrong translation, use **Report a wrong translation** in App settings, or open a pull request against `app/src/main/res/values-<language>/strings.xml`.

When you add an English string, lint fails until every language has it. Add your best translation to each file and mention that in the pull request, so a native speaker can review it before the release.

## Commits and pull requests

- Branch from `dev` and open the pull request against `dev`.
- Keep a pull request to one change and describe what it does and how you tested it. Screenshots help for UI changes.
- Security problems go through [private vulnerability reporting](SECURITY.md), not a pull request.

By contributing, you agree that your work is released under the [GPLv3 license](LICENSE).
