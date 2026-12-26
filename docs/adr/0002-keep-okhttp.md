# 0002. Keep OkHttp

- Status: Accepted
- Date: 2026-12-15
- Source: D1

## Context

The networking stack had to be chosen between OkHttp and the platform `HttpURLConnection` with our own code around it. The old app leaked its API key to any host a request was redirected to (S1).

## Decision

Keep OkHttp. Turn off redirects and add an interceptor that attaches `X-Api-Key` only to `api.nextdns.io` and `ipv4.api.nextdns.io`. Leave Sentry's OkHttp instrumentation off.

## Consequences

- HTTP/2, connection pooling and cancellation without owning that code.
- The key can't follow a redirect to another host, which closes S1.
- One more dependency to verify and keep updated.
