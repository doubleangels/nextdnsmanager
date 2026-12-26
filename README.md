<p align="center">
  <img src="https://img.shields.io/github/release/doubleangels/NextDNSManager.svg?logo=github&label=GitHub%20Build&style=for-the-badge" alt="GitHub Build">
  <img src="https://img.shields.io/github/actions/workflow/status/doubleangels/nextdnsmanager/.github/workflows/ci.yml?label=CI&style=for-the-badge" alt="CI">
  <img src="https://img.shields.io/github/issues/doubleangels/nextdnsmanager?label=GitHub%20Issues&style=for-the-badge" alt="GitHub Issues">
</p>

<p align="center">
  <img src="icons/web/icon-192.png" alt="NextDNS Manager icon" width="96">
  <br>
  <a href="https://play.google.com/store/apps/details?id=com.doubleangels.nextdnsmanagement">
    <img src="https://play.google.com/intl/en_us/badges/static/images/badges/en_badge_web_generic.png" alt="Get it on Google Play" height="48">
  </a>
</p>

<p align="center">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1.png" alt="Overview screen of NextDNS Manager" width="250">
</p>

# NextDNS Manager

NextDNS Manager is an Android app for managing [NextDNS](https://nextdns.io), the cloud DNS filter and firewall. It is a native app built on the NextDNS API. You see your statistics and query logs and change your settings without opening the website.

It runs on Android 13 or later.

> NextDNS Manager is open source and is **not** affiliated with NextDNS.

## Contents

- [Features](#features)
- [Installation](#installation)
- [FAQ](#faq)
- [Reporting issues](#reporting-issues)
- [Contributing](#contributing)
- [Security](#security)
- [Privacy and terms](#privacy-and-terms)
- [Donations](#donations)
- [License](#license)

## Features

- **Overview.** Queries over time, top domains, block reasons, devices, protocols, query types, a country heat map and Big Tech traffic, for any date range and device, compared with the period before. Tap a domain to block, allow, allow for 15 minutes or watch it, tap a device to filter by it, and share a report picture. The last Overview shows at once while new numbers load.
- **Logs.** Live or paged query logs with search, status filters, saved filters, tracker details and CSV download. Block, allow, allow for 15 minutes or watch a domain straight from a log entry.
- **Filtering.** The NextDNS blocklists the profile uses, with entry counts and update dates, and the denylist and allowlist with search, sorting, bulk paste, text import and export, undo and validation of every domain. Swipe between lists, and touch and hold an entry to copy or remove it. A Profile tab opens protection, setup and settings, with a search across every setting.
- **Security, privacy and parental control.** Every NextDNS protection, blocklists, native tracking protection, blocked TLDs, apps, categories and recreation time.
- **Setup.** Shows whether Private DNS on this phone uses your profile and works, with the hostname, endpoints, linked IP and DDNS.
- **Settings.** Logs and retention, block page, performance, rewrites, sharing, and duplicating, creating, backing up, restoring and deleting profiles. Copy any part of a profile onto another one.
- **Several accounts.** Add any number of NextDNS accounts, each with its own API key, and switch from the top bar.
- **Home screen extras.** A profile widget, a statistics widget, a Private DNS settings widget and shortcuts to any screen of any profile.
- **Alerts.** A daily or weekly summary, a notification when a watched domain is queried, and a warning when Private DNS stops using your profile.
- **Share to block.** Share a link from any app to block or allow its domain.
- **Private by design.** API keys are encrypted with a hardware-backed key. App lock uses your fingerprint, face or screen lock. Crash reports are off by default.
- Material You, dark theme, tablet and foldable layouts, TalkBack support, large fonts and 14 languages.

## Installation

- **Google Play.** [Get it on Google Play](https://play.google.com/store/apps/details?id=com.doubleangels.nextdnsmanagement). Updates install automatically.
- **GitHub.** Download `app-release.apk` from the [releases page](https://github.com/doubleangels/NextDNSManager/releases).

There is one build. It contains no Google services, so it also works on de-Googled phones.

> **F-Droid users.** F-Droid stops at the last version of the old app. F-Droid signs apps with its own key, so Android won't update an F-Droid install from Play or GitHub. Uninstall the F-Droid version, then install from Play or GitHub. You only need your API key again. See [Moving from F-Droid](#move-from-fdroid).

## FAQ

Please read this list **before** opening an issue.

- [Are you associated with NextDNS? Is this an official app?](#are-you-associated-with-nextdns-is-this-an-official-app)
- [Why does the app need an API key?](#api-key)
- [Where do I find my API key?](#find-api-key)
- [Is my API key safe? Can you see my account or my queries?](#is-this-app-secure-can-you-access-my-account-or-view-my-dns-queries)
- [How do I set up NextDNS on this phone?](#private-dns-setup)
- [Why can't the app turn NextDNS on or off?](#private-dns-switch)
- [Can I manage several NextDNS accounts?](#multiple-accounts)
- [Why do account and billing settings open the website?](#account-website)
- [What can't the app do?](#what-features-wont-be-able-to-be-added-to-this-app-since-its-not-official)
- [Why did F-Droid support end?](#fdroid)
- [How do I move from F-Droid?](#move-from-fdroid)
- [What is Sentry, and is it tracking me?](#what-is-sentry-and-is-it-tracking-me)
- [Why does the widget show "Profile 1" instead of names?](#widget-names)
- [Why does my update fail?](#update-failed)
- [Why doesn't the app support Android 12L and older?](#supported-android-versions)
- [I'm new to NextDNS. Can you help me?](#i-am-new-to-using-nextdns-and-i-dont-understand-how-to-use-it-can-you-teach-me)
- [I still have a question.](#ive-read-all-of-this-and-still-have-a-question-what-now)

### <a id="are-you-associated-with-nextdns-is-this-an-official-app"></a>Are you associated with NextDNS? Is this an official app?

No. This is not an official app and I have no ties to NextDNS. The app uses the public NextDNS API, the same one the NextDNS dashboard uses.

### <a id="api-key"></a>Why does the app need an API key?

Older versions showed the NextDNS website inside the app, so you signed in with your password. The app now talks to the NextDNS API directly. That is faster, works like a real Android app and never sees your password. The API accepts an API key instead of a password, so the app asks for it once per account.

### <a id="find-api-key"></a>Where do I find my API key?

Sign in at [my.nextdns.io](https://my.nextdns.io), open **Account** and scroll to the **API** section at the bottom. Copy the key and paste it into the app.

### <a id="is-this-app-secure-can-you-access-my-account-or-view-my-dns-queries"></a>Is my API key safe? Can you see my account or my queries?

The app has no server. Your API key and your data go only between your phone and NextDNS.

- The key is encrypted with an AES-256 key held in your phone's secure hardware. It never leaves the phone except to `api.nextdns.io`, and the app attaches it to no other host.
- Logs are held in memory and never written to disk, except when you download them yourself. The last Overview is kept in the app's private storage only while app lock is off, so it shows at once next time.
- With app lock on, the app asks for your fingerprint, face or screen lock when it opens and again before deleting a profile, clearing logs, changing the log location or signing out.
- The code is open, so anyone can check this. [SECURITY.md](SECURITY.md) has the full model.

An API key gives full control of your NextDNS account. If you think it leaked, create a new one on my.nextdns.io and replace it in **Manage accounts**.

### <a id="private-dns-setup"></a>How do I set up NextDNS on this phone?

Open **Profile**, then **Setup**. The top card says whether Private DNS on this phone uses the selected profile and works.

1. Optionally type a device name, so the phone has its own name in your logs.
2. Tap **Copy hostname**, then **Open settings**.
3. In Android's settings, open **Network & internet**, then **Private DNS**, choose **Private DNS provider hostname** and paste.

The menu names vary between phone makers. The profile widget does the same in one tap.

### <a id="private-dns-switch"></a>Why can't the app turn NextDNS on or off?

Android lets only system apps change Private DNS. Doing it anyway would need a permission granted over USB with a computer, which most people can't use and which would let the app change system settings it has no business touching. So the app reads the Private DNS status, copies the hostname for you and opens the right settings page. There is no quick settings tile for the same reason.

### <a id="multiple-accounts"></a>Can I manage several NextDNS accounts?

Yes. Open the account menu in the top bar and choose **Add account**, then paste that account's API key. Switch accounts from the same menu. Each account keeps its own key and its own profiles, and nothing is shared between them.

NextDNS can still see that the same phone and IP address manage these accounts. The app doesn't try to hide that.

### <a id="account-website"></a>Why do account and billing settings open the website?

The NextDNS API doesn't cover the account itself. Email, password, two-factor authentication, billing and API keys can only be changed on [my.nextdns.io/account](https://my.nextdns.io/account), so the app opens that page in your browser.

### <a id="what-features-wont-be-able-to-be-added-to-this-app-since-its-not-official"></a>What can't the app do?

- Turn NextDNS on or off, from the app or a quick settings tile. Android allows this only for system apps. See [above](#private-dns-switch).
- Connect through a NextDNS VPN like the old official app did. That needs NextDNS servers this app has no access to.
- Change account, payment or API key settings. The API doesn't offer them.
- Change how NextDNS itself works, or add features the API doesn't have.

### <a id="fdroid"></a>Why did F-Droid support end?

F-Droid builds lagged Play and GitHub by up to two weeks, because F-Droid builds and signs every release itself. The app now has a single build with no Google services, published on Play and GitHub. A third channel with its own signing key made updates fail for many people (see [Why does my update fail?](#update-failed)) and doubled the release work.

### <a id="move-from-fdroid"></a>How do I move from F-Droid?

1. Note which NextDNS accounts you use, and have their API keys ready.
2. Uninstall NextDNS Manager.
3. Install it from [Google Play](https://play.google.com/store/apps/details?id=com.doubleangels.nextdnsmanagement) or [GitHub](https://github.com/doubleangels/NextDNSManager/releases).
4. Paste your API key.

Your NextDNS settings live on NextDNS, so you lose nothing. Turn app lock on again in App settings if you used it.

### <a id="what-is-sentry-and-is-it-tracking-me"></a>What is Sentry, and is it tracking me?

No. [Sentry](https://sentry.io) receives crash reports, and only if you turn on **Send crash reports** in App settings. It is off by default.

When the app crashes with reports on, it sends the type of error, its message and the stack trace, along with the app version. API keys, profile names, domains and IP addresses are removed from the message before it leaves the phone. Nothing about your device, your settings or what you were doing is sent. There is no analytics and no tracking.

For a bug report without Sentry, use **Share diagnostics** in App settings. It creates a text summary of the app, device and connection with no keys, names or domains, and you choose where to share it.

### <a id="widget-names"></a>Why does the widget show "Profile 1" instead of names?

With app lock on, the widget hides profile names, because anyone can see your home screen. To show names anyway, turn on **Show profile names on the widget** in App settings.

### <a id="update-failed"></a>Why does my update fail?

Android only updates an app when the new version is signed with the same key as the installed one. Each source signs differently.

| Source | Signing key |
| --- | --- |
| [Google Play](https://play.google.com/store/apps/details?id=com.doubleangels.nextdnsmanagement) | Google Play App Signing key |
| [GitHub Releases](https://github.com/doubleangels/NextDNSManager/releases) | Maintainer key |
| F-Droid (ended) | F-Droid key |
| Third-party stores such as APKPure | Usually the Play-signed APK |

Update from the source you installed from. If you're not sure, uninstall and install fresh from Play or GitHub, then paste your API key again.

### <a id="supported-android-versions"></a>Why doesn't the app support Android 12L and older?

The app relies on Android 13 for per-app language, hiding its content from the recent apps screen and the newer permission model. Phones on Android 12L and older keep the last version of the old app, which still works but gets no updates.

### <a id="i-am-new-to-using-nextdns-and-i-dont-understand-how-to-use-it-can-you-teach-me"></a>I'm new to NextDNS. Can you help me?

Happily. Open an issue for setup or configuration questions and I'll help where I can. The r/nextdns community on Reddit is also very helpful.

### <a id="ive-read-all-of-this-and-still-have-a-question-what-now"></a>I still have a question.

Open an [issue](https://github.com/doubleangels/NextDNSManager/issues).

## Reporting issues

1. Check the [FAQ](#faq).
2. Open a [GitHub issue](https://github.com/doubleangels/NextDNSManager/issues/new/choose). **Share diagnostics** in App settings gives a summary you can paste.

Wrong translations can be reported in the app under **App settings**.

This project is maintained in my free time, so replies may take a while.

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md). The [architecture overview](docs/ARCHITECTURE.md) and the [decision records](docs/adr/README.md) explain how the app is built and why.

## Security

See [SECURITY.md](SECURITY.md) for the security model and how to report a vulnerability privately.

## Privacy and terms

- [Privacy policy](https://doubleangels.github.io/privacypolicy/nextdns.html)
- [Terms and conditions](https://doubleangels.github.io/privacypolicy/nextdns_terms.html)

## Donations

Donations are optional and always appreciated. [Donate here](https://donate.stripe.com/4gw8yhbvH0mg6SQ7ss).

## License

NextDNS Manager is released under the [GPLv3 license](LICENSE).
