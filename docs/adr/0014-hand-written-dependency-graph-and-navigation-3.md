# 0014. Hand-written dependency graph and Navigation 3

- Status: Accepted
- Date: 2026-12-15
- Source: Plan section 6.3

## Context

The app needs view models, a few singletons and testable fakes. Hilt or Koin would add code generation or runtime reflection, and the graph is small.

## Decision

Build the graph by hand in `AppGraph`, created once by the application and passed to view models. Use type-safe Navigation 3 with a saved back stack, and one typed route `(account, profile, destination)` for navigation, shortcuts and widget links.

## Consequences

- No DI framework, fast builds and a graph that's easy to read.
- Tests swap the graph by overriding `createGraph()`.
- Navigation 3 keeps entry lambdas, so screens read changing inputs through `rememberUpdatedState`. A missed one showed the old account after a switch and was caught by a device test.
