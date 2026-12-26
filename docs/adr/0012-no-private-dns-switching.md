# 0012. No Private DNS switching

- Status: Accepted
- Date: 2026-12-15
- Source: D13 and D14, issue #646

## Context

Changing Private DNS needs `WRITE_SECURE_SETTINGS`. Apps can only get it through ADB from a computer or a privileged helper such as Shizuku. Either would let the app change any secure setting.

## Decision

Don't switch Private DNS. Read its status with public `LinkProperties` APIs, generate the hostname, copy it and open network settings. No quick settings tile and no persistent notification. Issue #646 is closed as won't fix.

## Consequences

- No dangerous permission and no setup involving a computer.
- Switching takes a few taps in Android's settings. The Setup screen and widget make those taps short.
