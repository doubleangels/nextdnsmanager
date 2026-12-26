# 0013. Widgets with RemoteViews

- Status: Accepted
- Date: 2026-12-15
- Source: D12 and D15, issue #626

## Context

A widget can be built with Jetpack Glance or the platform `AppWidgetProvider` with `RemoteViews`. Glance adds a large dependency and its own runtime for two simple widgets.

## Decision

Use `AppWidgetProvider` and `RemoteViews` with the system's dynamic colour resources. Ship a profile widget and a Private DNS settings widget, and no quick settings tile.

## Consequences

- Small, with no extra runtime.
- Layouts are XML and less flexible than Compose. Both widgets are simple enough for that.
- While app lock is on, the widget shows "Profile 1", "Profile 2" unless the user allows names.
