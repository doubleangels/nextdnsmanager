# 0006. One build, Firebase removed, F-Droid ends

- Status: Accepted
- Date: 2026-12-15
- Source: D5 and plan section 5

## Context

5.x had a Google build with Firebase Cloud Messaging and a FOSS build for F-Droid and de-Googled phones. F-Droid signed with its own key and shipped up to two weeks late. Mixed sources caused failed updates, and every release was built twice.

## Decision

Ship one build with no Google services, on Google Play and GitHub. Replace push announcements with an in-app "What's new" screen. Stop publishing to F-Droid after the last 5.x release, with notice in the app, the README and the F-Droid listing.

## Consequences

- One artifact to build, test and support, and it works on de-Googled phones.
- No push messages. Release notes reach users on their next start.
- F-Droid users must uninstall and reinstall once. The FAQ walks them through it.
