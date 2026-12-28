## [1.2.0] - 2026-12-28

### Added

- Tapp-Adjust: `adjustTrackEvent(eventToken, revenue, currency, callbackParameters, partnerParameters, deduplicationId, callbackId)` tracks Adjust events with revenue, callback/partner parameters and identifiers, matching the iOS SDK. Events are validated (blank token, revenue without currency) and queued until Adjust is initialised.

### Changed

- Tapp-Adjust now uses Adjust Android SDK 5.8.1 (was 5.0.0) and Adjust Signature 5.8.0 (was 3.47.0), in line with iOS on the 5.8 line.
- Adjust logs are suppressed in production; sandbox uses verbose logging.
- Documentation now describes link handling per module. `appWillOpen` exists only in Tapp-Adjust; Tapp-Native uses `shouldProcess` and `fetchLinkData`. The README, quickstart and SDK reference previously presented `appWillOpen` as available everywhere.
- Documented the permissions the SDK merges into the app, including `AD_ID`, and how to remove it.

### Deprecated

- `Tapp.dummyMethod()` (Tapp-Native, Tapp-Appsflyer) and `Tapp.handleTesListener()` (Tapp-Native, Tapp-Adjust). They are internal test hooks and will be removed in a future release.

### Fixed

- Play Store purchase verification passed the product ID and purchase token to Adjust in the wrong order.
- A cached Adjust app token was kept after `start()` was called with a different environment, auth token, Tapp token or affiliate. It is now discarded and fetched again, and a secrets response for an outdated configuration is ignored.
- The affiliate service is now created once per `Tapp` instance, so Adjust is no longer re-initialised on every call.
- Adjust events tracked before Adjust is initialised are queued (up to 100, oldest dropped first) and sent once it is ready, instead of being dropped.
- `handleEvent` no longer throws when called before `start()`; it logs a warning and returns.

## [1.1.6] - 2026-10-16

### Fixed

- Restored deferred deep-link delivery when the backend reports an impression as already counted for the device (`HTTP 200 {"error":true}` from `/ref/deeplink`, e.g. a reinstall within 90 days). 1.1.5 treated this as a failure, so Native and Adjust integrations received `didFailResolvingUrl` and the link was lost. Non-2xx and `success:false` responses are still failures.
- Native installs that cannot be attributed now reach the terminal "not attributed" state instead of fingerprinting again on every cold start. A Play Install Referrer that contains no `fpid` no longer triggers a fingerprint request, and the backend's explicit no-match responses (`404 Data miss-match`, and `422 Fpid does not exist` when the real referrer was sent) end processing. Authentication, configuration, other validation and transient failures are not treated as "not attributed", so they are tried again on the next launch.
- The Native fingerprint request is retried once only for transient failures (network errors, timeouts, HTTP 429 and 5xx), not for permanent API errors. Coroutine cancellation is propagated instead of being swallowed.
- Tapp-Core now declares `android.permission.INTERNET`, so it is merged into every consuming app. Before, apps using only Tapp-Native that did not declare it themselves had every SDK request fail with a `SecurityException` (Adjust integrations already received it from the Adjust SDK).

## [1.1.5] - 2026-07-04

### Added

- Added Native and Adjust sample-app flavors for provider-specific testing.
- Added sample actions for Tapp backend events and Adjust-native events.

### Fixed

- Treat non-2xx responses and modern or legacy backend error envelopes as failures.
- Harden Adjust wrapper calls and distinguish event submission, confirmation, and failure.
- Redact credentials, tokens, device identifiers, deeplinks, and request/response payloads from SDK logs.
- Reduce repeated configuration-loading log noise.
