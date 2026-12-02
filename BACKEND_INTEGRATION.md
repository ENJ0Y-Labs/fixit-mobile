# Phase 6: Mobile backend integration

The source of truth for mobile API behavior is the implemented FastAPI service in [fixit-backend](https://github.com/ENJ0Y-Labs/fixit-backend), not the frontend prototype's proposed route catalogue.

## API base URL

For the Android emulator, the development default is `http://10.0.2.2:8000/api/v1/`. Override it with the Gradle property or environment variable `FIXIT_API_BASE_URL`. Physical devices must use a reachable LAN address or HTTPS deployment URL. Release builds require an explicitly configured HTTPS URL ending in `/api/v1/`.

Do not commit private deployment URLs, credentials, or secrets.

## Backend contract currently implemented

The Retrofit service maps to documented and implemented routes for:

- Authentication: registration, login, current session, logout, password recovery/reset, and email verification.
- Public marketplace: categories, services, provider directory, provider details, and public provider reviews.
- Customer: profile, jobs, bids, bid acceptance, reviews, favorites, and notifications.
- Provider: profile, service listings, availability, job discovery, bids, accepted-job progress, earnings, reviews, and notifications.
- Admin: dashboard, customer/provider operations, verification decisions, jobs, disputes, support-case operations, categories, analytics, settings, audit events, notifications, and provider-document metadata.
- Uploads: multipart upload, authorized listing, private download, and the restricted active-provider-avatar download route.

Successful responses use a `data` envelope. FastAPI errors use `detail.code` and `detail.message`. Cursor values are opaque. Currency request/display values are NGN while persisted money is integer kobo.

## Authentication and security

The backend issues an HttpOnly `fixit_session` cookie and a readable `fixit_csrf` cookie. OkHttp's cookie jar scopes cookies by host/path, removes expired cookies, and the CSRF interceptor adds `X-CSRF-Token` to state-changing requests when a CSRF cookie exists. Do not replace this with bearer tokens or expose the session cookie to application UI code.

The cookie jar is currently in-memory. A process restart therefore requires the user to authenticate again; secure persisted session-cookie storage is not yet implemented. Logout clears the in-memory cookie jar after the server confirms logout.

## Explicitly unsupported backend behavior

- Payment-intent initialization is a fail-closed placeholder and returns `PAYMENT_PROVIDER_UNCONFIGURED` (HTTP 503). It is not a checkout flow.
- Payment listing/status, escrow, refunds, commissions, payouts, and withdrawals are not implemented.
- Customer/provider chat and messaging are excluded by the frontend product rules.
- Provider settings/dashboard endpoints are not part of the backend contract; provider profile, services, availability, jobs, earnings, and reviews are the supported surfaces.

The Retrofit declarations and repositories must not expose unsupported routes as if they were live features.

## Current implementation boundary

The app has Retrofit/OkHttp transport, session-cookie and CSRF handling, repositories for the role APIs, upload/notification declarations, and normalized API result handling. The repositories are not the same as a completed integration: customer, provider, and admin Compose screens still render local demo fixtures. Their user actions do not yet call the repositories, and demo mutations do not persist to the backend.

The remaining Phase 6 work is to introduce screen-scoped ViewModels and UI state, connect each supported workflow to repository calls, replace demo fixtures screen-by-screen, implement upload selection/progress and private file handling, and validate the flows against a running backend deployment. Keep demo mode visibly separate from remote mode until each screen has completed that migration.

## Verification

Run:

```bash
gradle :app:testDebugUnitTest :app:assembleDebug
```

Then run the app against a local backend and verify registration/login/session restoration behavior, role authorization, CRUD operations, cursor pagination, bid acceptance/progress transitions, notification read state, upload permissions, server error handling, and persistence after restarting the app. Do not mark Phase 6 complete until the Compose screens are using remote data and the important mutations are confirmed in the database after an app restart.
