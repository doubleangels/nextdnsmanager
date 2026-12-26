# NextDNS Manager privacy policy

> **Source text.** The published policy lives at <https://doubleangels.github.io/privacypolicy/nextdns.html>, which is the link in the app and on Google Play. Replace that page with this text before the beta opens, and set the date below to the day it goes live. Change this file and the page together, and update the Play Data safety form ([PLAY_STORE.md](PLAY_STORE.md)) whenever this changes.

Effective date: _set on publication_

NextDNS Manager ("the app") is an open-source Android app for managing a [NextDNS](https://nextdns.io) account. It is developed by an independent developer ("I", "me") and is not affiliated with NextDNS Inc. This policy explains what data the app handles and where it goes. The app's source code is public at <https://github.com/doubleangels/nextdnsmanager>, so every statement here can be checked.

## Summary

- The app has no server. I don't receive your API key, your NextDNS settings, your logs or anything else you see in the app.
- Your data travels only between your phone and NextDNS.
- There are no ads, no analytics and no tracking. Nothing is sold or shared.
- Crash reports are off unless you turn them on. If you do, a crash sends a scrubbed error report to me through Sentry.

## Data the app handles

### Your NextDNS API key

You paste an API key so the app can act on your NextDNS account. The key is encrypted on your phone with a key held in its secure hardware and is only usable while the phone is unlocked. It is sent only to the NextDNS API (`api.nextdns.io` and `ipv4.api.nextdns.io`), with every request that needs it. It is never sent to me or to anyone else.

### Your NextDNS data

Your profiles, settings, statistics, query logs, lists and members come from NextDNS and are shown in the app. Changes you make are sent to NextDNS. This data stays in the phone's memory while the app runs, with these exceptions.

- **Log downloads, list exports, profile backups and report pictures** are saved or shared only when you ask, through Android's "Save as" dialog or share sheet. A shared report picture holds totals, a trend line and block reason names. It has no domains, devices, IP addresses or profile names.
- **A small list of your profile names and IDs** is kept encrypted on the phone so the home screen widget and shortcuts work when the app is closed.
- **The last Overview of each profile** is saved in the app's private storage so the screen shows numbers at once and refreshes after. It includes top domains, devices and client IP addresses. It is saved only while app lock is off, is deleted when you turn app lock on or sign out and wipe, and is excluded from backups.
- **Alert settings** you choose (watched domains, the summary frequency, domains allowed for a limited time, saved log filters and the numbers shown by the statistics widget) are stored with the app's settings.

How NextDNS handles your data is covered by the [NextDNS privacy policy](https://nextdns.io/privacy).

### Site icons

Next to domains, the app shows the site's icon from NextDNS's own icon service (`favicons.nextdns.io`), the same one the NextDNS website uses. The request names only the domain. It carries no API key, account or profile, and it never goes to the site itself or to anyone else. Icons are cached on the phone for up to a week and deleted with the app's cache.

### Settings stored on your phone

The app stores its own settings on your phone, such as which account and profile you last used, app lock options and whether crash reports are on. They never leave the phone. Android device backups are turned off for the app.

### Notifications and background checks

If you allow notifications, the app creates them on your phone. They are not sent from a server, and allowing them shares nothing with anyone.

If you turn on an alert (a daily or weekly summary, a watched domain, the Private DNS alert, a domain allowed for 15 minutes) or place the statistics widget, the app checks every 15 minutes in the background. It asks the NextDNS API for what that alert needs, with your API key, exactly as when the app is open. Nothing goes anywhere else. While app lock is on, the key stays sealed, so these checks wait until you next unlock the app. The Private DNS alert reads only this phone's own settings and needs no request.

### Crash reports (optional)

Crash reports are **off by default**. If you turn on **Send crash reports** in App settings and the app crashes, it sends a report to [Sentry](https://sentry.io), a crash reporting service, which passes it to me. A report contains only these items.

- The type of error and its message, with API keys, profile names, domains and IP addresses removed on the phone before sending.
- The stack trace, which shows where in the app's code the error happened.
- The app version.

Reports don't include your DNS queries, domains, profiles, device model, language, time zone, settings, account, logs, location, or any identifier for you or your phone. There are no screenshots, screen recordings, activity trails or performance traces. Sentry sees your IP address as part of the connection, as every server does. The app tells Sentry not to attach it or any other personal data to the report. Reports are used only to find and fix bugs and are deleted automatically after Sentry's retention period. Sentry's own handling is described in the [Sentry privacy policy](https://sentry.io/privacy/). Turning the setting off stops all reports.

### Diagnostics you share

**Share diagnostics** in App settings creates a text summary for bug reports. It lists the app and Android versions, the device model, the language, how many accounts and profiles you have, whether app lock, crash reports and Private DNS are on, whether you're online and the last crash with personal details removed. It contains no keys, profile names, domains or IP addresses. Nothing is sent. Android's share sheet opens, and you choose whether and where to send it.

## Network connections

The app itself connects only to these hosts.

| Host | When | What is sent |
| --- | --- | --- |
| `api.nextdns.io`, `ipv4.api.nextdns.io` | Whenever you use the app | Your API key and the requests for the screen you're on |
| `favicons.nextdns.io` | When a screen lists domains (logs, lists, top domains) | The domain whose icon is shown, with no key or account details |
| `link-ip.nextdns.io` | Only when you tap **Link this network's IP** | Your profile's linked IP token |
| Sentry | Only after a crash, if crash reports are on | The report described above |

Links such as the NextDNS test page, the certificate download, your NextDNS account page, this policy and the project's GitHub pages open in your browser. They are not requests by the app.

## Permissions

| Permission | Why |
| --- | --- |
| Internet | To talk to NextDNS. |
| View network connections | To show when you're offline and whether Private DNS on this phone uses NextDNS. |
| Use biometric hardware | For app lock, which is optional. |
| Show notifications | For alerts, only if you allow it. |
| Run at startup, prevent the phone from sleeping | So Android's job scheduler can run the background checks above, only while one is turned on. |

The app doesn't ask for location, contacts, storage, camera, microphone or phone permissions.

## Your choices

- **Remove an account** in Manage accounts. Its API key and profile list are deleted from the phone.
- **Sign out and wipe** in App settings deletes every key and setting the app stored.
- **Uninstalling** the app deletes everything it stored. Files you saved yourself stay where you put them.
- To change or delete data in your NextDNS account, use NextDNS. The app can delete profiles and logs on NextDNS when you ask it to.
- To ask about crash reports linked to a crash you remember, open an issue or contact me through the GitHub repository. Reports can't be tied to you without details you give me.

## Children

The app is a tool for managing a NextDNS account and is not directed at children under 13.

## Changes

If this policy changes, the new version is published at the same address with a new effective date, and the change is listed in the app's release notes.

## Contact

Questions about this policy can be asked through [GitHub issues](https://github.com/doubleangels/nextdnsmanager/issues). Security problems can be reported privately as described in [SECURITY.md](https://github.com/doubleangels/nextdnsmanager/blob/main/SECURITY.md).
