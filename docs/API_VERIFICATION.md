# NextDNS API verification (M0.2)

Run on 2026-12-15 against a dedicated test account with an API key sent as `X-Api-Key`. Reads ran on the account's existing profile. Every write ran on temporary profiles that were deleted afterwards. The account was left with only its original profile.

This file records status codes, response shapes and error codes. It records no profile IDs, IPs, tokens or other values.

## Summary

| Result | Endpoints |
|---|---|
| Works with an API key | Everything profile-level: profiles, setup, linked IP, access (sharing), security, privacy, parental control with recreation, lists, settings, rewrites, all analytics, logs, log download, log stream, all catalogs |
| Session only (403 with an API key) | `/accounts/@me`, `/accounts/@me/usage`, `/account/apiKeys` |
| Not tested | Sending a real sharing invite (it emails a real person), leaving a shared profile, `ipv4.api.nextdns.io` |

Section 3 of the plan holds: every profile-level feature can be built in the app, and account features hand off to the web. **Account usage is web hand-off too**, since `/accounts/@me/usage` rejects API keys.

## Findings that change the plan

1. **Errors in a 200 response.** List adds, rewrite creation, linked IP DDNS and sharing invites return HTTP 200 with `{"errors": [...]}` for invalid or duplicate input. Schema errors return 400. The client must check the body for `errors` on every status, as M3 already plans to test.
2. **The server stores invalid recreation times.** `PATCH /parentalControl` with `"start": "25:00:00"` returns 204 and reads back unchanged. Validation of recreation times must happen in `:core` (M2), not rely on the server.
3. **Profile creation is rate limited hard.** After about ten profile create attempts in a few minutes, the API returned `429 {"errors":[{"code":"rateLimit"}]}` for every write, including deletes, for several minutes. Reads kept working. Duplicate and import flows must handle 429 without leaving half-built profiles, and must say "try again in a few minutes". I did not capture the 429 response headers, so whether NextDNS sends `Retry-After` is unconfirmed. The client needs its own backoff either way.
4. **Duplicate and backup import (D11) need a defined recipe.** `POST /profiles` with a full configuration is accepted only after:
   - removing `id`, `fingerprint`, `setup` and `rewrites` (`rewrites` returns `extraneous`)
   - reducing catalog items to their writable fields: blocklists, natives and TLDs to `{id}`, services and categories to `{id, active, recreation}` (otherwise `extraneous` on `/privacy/blocklists/0/name` and similar)
   - then adding each rewrite with `POST /rewrites`

   Done that way, the copy matched the source in every section. The same reduced format is the backup file format.
5. **Security has far more toggles than the public docs.** The profile returns 24 booleans in `security`, including `aiThreatDetection`, `newlyActiveDomains`, `freeHostingDomains`, `tunnelingEndpoints`, `dataDropServices`, `residentialHosting`, `untrustedCertificates`, `fastFluxNetworks`, `dnsDataExfiltration`, `dnsPayloadDelivery`, `decentralizedWebGateways`, `highRiskTlds`, `parking` and `csam`. PATCH accepts them. DTOs must keep unknown boolean fields rather than drop them, so new toggles appear without an app update.
6. **Age verification is stored as `settings.bav`.** PATCH with `ageVerification` returns `400 extraneous /ageVerification`. The dashboard labels its `bav` switch with the `settings.ageVerification` strings, so `bav` is that setting. Settings also has `web3` and `csam`.
7. **Log stream sends no headers until the first event.** `GET /logs/stream` holds the connection silently until a query happens, then answers `200 text/event-stream`. The client must not treat a slow first byte as a failure. Each event has an `id:` line, and reconnecting with `?id=<last id>` replays only later events, so resume works as M7 plans.
8. **Log download is a redirect to a signed URL.** `GET /logs/download` returns 302 to a URL on `api.nextdns.io` whose path carries a signed token. The client follows this one redirect itself, without the API key, and treats the URL as a secret. Redirects stay off everywhere else.
9. **Favicons for D7.** The dashboard loads `https://favicons.nextdns.io/hex:<hex of the UTF-8 domain>.png?size=<16 × density, up to 48>&theme=light|dark`. It answers `200 image/png`. A plain domain in the path redirects (301) to the same image.
10. **Logs `limit` is 10 to 1000.** Outside that range is `400` with codes `minimum` or `maximum` on parameter `limit`.

Added during M6 fixture recording:

11. **`;series` must not be encoded.** `/analytics/status;series` works and `/analytics/status%3Bseries` answers 404. The client sends a raw `;series` only through a dedicated request flag.
12. **List entries must be punycode.** Adding `bücher.example` returns `400 format` on `/id`. `xn--bcher-kva.example` is accepted. The app always sends the ASCII form.
13. **New profiles start with logging off.** Logs and analytics stay empty until `settings.logs.enabled` is turned on. Onboarding and the duplicate flow should say so.
14. **Four security switches are dead.** `PATCH /security` answers 204 to `googleSafeBrowsing`, `idnHomographs`, `typosquatting` and `dga` but keeps them off. Checked one at a time on a new profile on 2026-12-16. The other 20 security switches, the three privacy switches and the three parental control switches all read back as sent. The app hides the four dead ones and still refetches after a refused edit.

Added during M13 (2026-12-16, on new profiles that were then deleted):

15. **Lists hold at most 5,000 entries.** Going over answers `400 listLimitExceeded` with `list` and `limit` in the error. A request body over 1 MiB answers `413 contentTooLarge` with `limitBytes`.
16. **`PATCH /parentalControl` replaces the whole `recreation` object.** Days left out are removed, and a missing `timezone` becomes null. The app always sends the full schedule with a timezone, the device's when the profile has none. New profiles start with no times and a null timezone.
17. **An empty schedule turns off every recreation flag.** Sending `times: {}` also set `recreation` to false on every service and category. The app shows this before it happens and applies it to its own copy.
18. **Categories take PATCH.** `PATCH /parentalControl/categories/:id` with `active` and `recreation` answers 204 and reads back, as for services.
19. **The update URL links an IP with no key.** `GET https://link-ip.nextdns.io/<profile>/<updateToken>` answers 200 with the linked IP as plain text (served as `text/html`) and `GET /setup` then shows it. The host has IPv4 addresses only, so it links an IPv4 address. A new profile has an empty `ipv4` list, two `ipv6` addresses, two `linkedIp.servers`, a 16-character alphanumeric `updateToken` and a `dnscrypt` stamp starting with `sdns://`. Checked on a temporary profile on 2026-12-17.
20. **DDNS answers in a 200 body.** A malformed hostname answers `invalid`, and a well-formed one that does not resolve to the linked IP answers `different`. Neither is saved. `{"ddns": null}` clears it and answers 200 with the `linkedIp` object.
21. **Settings, sharing and rewrites, checked 2026-12-17 on temporary profiles.** Log `location` takes `us`, `eu` and `ch` (others answer 400 `enum`) and now reads back. `PATCH /access/:email` with `role` (`editor` or `viewer`, `owner` answers `enum`) and `DELETE /access/:email` answer 204, with the email percent-encoded (`%40`). Deleting an unknown member also answers 204. The owner is not in the `access` list. An invite to the reserved `example.com` domain answered `500 internalServerError` yet listed a pending member, so the app fetches the list again after any invite failure. Rewrites to an IPv6 address get type `AAAA`, and two rewrites may share a name.

## Error format

Every error body is `{"errors": [ ... ]}`. Each item has `code`, and optionally `source.pointer` (JSON pointer into the request body), `source.parameter` (query parameter) and `detail`.

| Code | Seen on | HTTP |
|---|---|---|
| `notFound` | Unknown profile | 404 |
| `duplicate` | Adding an existing list entry | 200 |
| `invalid` | Bad domain or URL in a list, bad rewrite answer, bad DDNS hostname, bad invite email | 200 |
| `extraneous` | Unknown field in a PATCH or POST body | 400 |
| `enum` | Retention not in the allowed set, unknown sharing role | 400 |
| `minLength`, `maxLength`, `type`, `oneOf` | Profile name empty or over 255 characters | 400 |
| `minimum`, `maximum` | Logs `limit` out of range | 400 |
| `format` | Unicode domain in a list entry | 400 |
| `rateLimit` | Too many writes | 429 |
| `listLimitExceeded` | A denylist or allowlist over 5,000 entries. The body also carries `list` and `limit` (checked 2026-12-16) | 400 |
| `contentTooLarge` | A request body over 1 MiB. The body carries `limitBytes` | 413 |
| `different` | A DDNS hostname that does not resolve to the linked IP (checked 2026-12-17) | 200 |

Account endpoints return a bare `403 Forbidden` body that is not JSON. A path containing `..` is rejected with 403 before reaching the API.

## Results

### Profiles and configuration

| Method | Path | Status | Notes |
|---|---|---|---|
| GET | `/profiles` | 200 | `{id, fingerprint, role, name}` |
| POST | `/profiles` | 200 | Returns `{id, fingerprint, role, name}`. Accepts a full configuration (finding 4) |
| PATCH | `/profiles/:id` | 204 | Rename, and nested sections such as `{"settings": {"web3": true}}` |
| DELETE | `/profiles/:id` | 204 | |
| GET | `/profiles/:id` | 200 | Full configuration including `setup` |
| GET | `/profiles/:id/setup` | 200 | `{ipv4, ipv6, linkedIp: {servers, ip, ddns, updateToken}, dnscrypt}` |
| PATCH | `/profiles/:id/setup/linkedIp` | 200 | Invalid DDNS returns `invalid`, and one not pointing to the linked IP returns `different`, both in a 200 body (finding 20) |
| GET | `/profiles/:id/access` | 200 | List of members, without the owner |
| PATCH, DELETE | `/profiles/:id/access/:email` | 204 | Change role, remove member or cancel invite (finding 21) |
| POST | `/profiles/:id/access` | 200 / 400 | Invalid email: `invalid` in 200. Unknown role: 400 `enum`. A valid invite was not sent |
| GET, PATCH | `/profiles/:id/security` | 200, 204 | 24 toggles plus `tlds` (finding 5) |
| POST, DELETE | `/profiles/:id/security/tlds[/:tld]` | 204 | |
| GET, PATCH | `/profiles/:id/privacy` | 200, 204 | `disguisedTrackers`, `rotatingAdDomains`, `allowAffiliate`, `blocklists`, `natives` |
| POST, DELETE | `/profiles/:id/privacy/blocklists[/:id]` | 204 | |
| POST, DELETE | `/profiles/:id/privacy/natives[/:id]` | 204 | |
| GET, PATCH | `/profiles/:id/parentalControl` | 200, 204 | Includes `recreation: {times: {<weekday>: {start, end}}, timezone}` (findings 2, 16 and 17) |
| POST, PATCH, DELETE | `/profiles/:id/parentalControl/services[/:id]` | 204 | PATCH sets the per-item `recreation` flag |
| POST, PATCH, DELETE | `/profiles/:id/parentalControl/categories[/:id]` | 204 | PATCH sets `active` and `recreation` (finding 18) |
| GET, POST, PATCH, DELETE | `/profiles/:id/denylist[/:domain]` | 200, 204 | Punycode accepted. Duplicate and invalid in 200 bodies |
| PUT | `/profiles/:id/denylist` | 204 | Replaces the whole list |
| GET, POST, PATCH, DELETE | `/profiles/:id/allowlist[/:domain]` | 200, 204 | Same behaviour as the denylist |
| GET, PATCH | `/profiles/:id/settings` | 200, 204 | `logs`, `blockPage`, `performance`, `bav`, `web3`, `csam` (finding 6) |
| PATCH | `/profiles/:id/settings/logs` | 204 / 400 | Retention and `location` (`us`, `eu`, `ch`) must be allowed values (400 `enum` otherwise). Both read back (finding 21) |
| PATCH | `/profiles/:id/settings/blockPage` | 204 | |
| PATCH | `/profiles/:id/settings/performance` | 204 | `ecs`, `cacheBoost`, `cnameFlattening` |
| GET, POST, DELETE | `/profiles/:id/rewrites[/:id]` | 200, 204 | POST returns `{id, name, type, content}`. `type` is `A` for an IP and `CNAME` for a hostname |

### Analytics

All return `{data: [...], meta: {pagination: {cursor}}}` with status 200. `from`, `to`, `device`, `status` and `root` parameters were accepted. Unknown parameters answer 400 with `extraneous`. Checked again on 2026-12-16 for M11: `domains` also takes an undocumented `reason` parameter that narrows to one blocking reason, `root=true` is accepted on `domains`, and `logs` rejects `reason`.

| Path | Item shape |
|---|---|
| `status` | `{status, queries}` |
| `domains` | `{domain, tracker?, queries}` |
| `reasons` | `{id, name, queries}` |
| `ips` | `{ip, network: {cellular, vpn, isp, asn}, geo: {latitude, longitude, countryCode, country, city}, queries}` |
| `devices` | `{id, queries}`. Unidentified devices share the ID `__UNIDENTIFIED__`. The public docs add name and model fields for identified devices. None were identified in the test |
| `protocols` | `{protocol, queries}` |
| `queryTypes` | `{type, name, queries}` |
| `ipVersions` | `{version, queries}` |
| `dnssec` | `{validated, queries}` |
| `encryption` | `{encrypted, queries}` |
| `destinations?type=countries` | `{code, name, domains, queries}` (confirmed in M6) |
| `destinations?type=gafam` | `{company, queries}` |
| `<name>;series` | `queries` becomes an array, and `meta.series` holds `{times, interval}` |

### Logs

| Method | Path | Status | Notes |
|---|---|---|---|
| GET | `/profiles/:id/logs` | 200 | `{timestamp, domain, root, tracker?, encrypted, protocol, clientIp, status, reasons: [{id, name}]}` The public docs add a `device` object for identified devices. `raw`, `status`, `search`, `device` and `limit` (10 to 1000) accepted. `status` takes `default`, `blocked`, `allowed` and `error` (checked 2026-12-16). The first page carries `meta.stream.id` when it has rows |
| GET | `/profiles/:id/logs/download` | 302 | Finding 8. The signed URL needs no key and answers `text/csv` with a header row (checked 2026-12-16) |
| GET | `/profiles/:id/logs/stream` | 200 | Server-sent events (finding 7) |
| DELETE | `/profiles/:id/logs` | 204 | |

### Public catalogs (no key needed)

| Path | Item shape |
|---|---|
| `/privacy/blocklists?locale=en` | `{id, name, website, entries, updatedOn, description}` |
| `/privacy/natives` | `{id}` |
| `/parentalControl/services` | `{id, website}` |
| `/parentalControl/categories` | `{id}` |
| `/security/tlds` | `{id, spamhaus}` |
| `/trackers/:id` | `{id, name, category, website, company: {name, description, ...}}` |

## Not tested, and why

- **A real sharing invite.** It sends an email to a real address. Validation errors were tested instead.
- **Leaving a shared profile.** Needs a second account that shares a profile with this one.
- **`ipv4.api.nextdns.io`.** No key is configured for that host, and `PATCH /setup/linkedIp` works on `api.nextdns.io`. The app links the current IP through the `updateToken` URL, which needs no key (finding 19).
- **Rate limit headers.** See finding 3.
