# Phase 6: Mobile backend integration

The Android app has a Retrofit/OkHttp client mapped to the proposed FixIt v1 endpoint catalogue in the frontend repository README.

## API base URL

The frontend contract documents http://localhost:8000/api/v1 for local development. Android emulators reach the host machine through 10.0.2.2, so the default is http://10.0.2.2:8000/api/v1/.

Override this with a Gradle property or environment variable named FIXIT_API_BASE_URL. For example, put FIXIT_API_BASE_URL=https://your-api-host.example/api/v1/ in your user-level Gradle properties. Do not commit private values. Use HTTPS for deployed environments.

## Implemented

- Retrofit service declarations for shared authentication, public marketplace, customer, provider, admin, and optional upload routes.
- OkHttp session cookie handling for server-issued cookies.
- Connection, read, write, and total call timeouts.
- Coroutine-friendly API results with normalized network and HTTP errors.
- Separate authentication, customer, provider, and admin repositories.
- Flexible JSON payloads while the backend schema remains undocumented.
- Cursor/limit support for customer job pagination and query maps for list filters.
- No fake-success fallback when the network is unavailable.

## Contract gaps

The backend now implements the role-scoped API routes in the backend repository. The exact production deployment URL is configured at build time; keep payload fields, response envelopes, status enums, pagination, money units, upload field names/limits, cookie expiry, CSRF protection, and admin authorization aligned with the backend's published API contract.

The frontend engineering guide excludes customer/provider messaging and inbox UI. Messaging has therefore not been added to the mobile app even though message routes appear in the proposed catalogue. That product rule must be explicitly changed before implementation.

## Current limitation

The repositories are ready for ViewModels and screens to consume, but existing Compose screens still use local demo fixtures. This commit establishes the transport and repository foundation; it does not claim that screens are fully switched to a backend that does not yet exist. Requests to the default local URL fail clearly if no API is running.

## Verification

Run ./gradlew testDebugUnitTest and ./gradlew assembleDebug. Then verify authentication, customer jobs/bids/payments/reviews, provider profile/services/availability/bids/progress/earnings, admin operations, pagination, and uploads against a service implementing the proposed contract.


## Phase 8: notifications and uploads

The backend now implements these role-scoped notification routes:

- `GET /customer/me/notifications` and `PATCH /customer/me/notifications/{id}`
- `GET /provider/me/notifications` and `PATCH /provider/me/notifications/{id}`
- `GET /admin/me/notifications` and `PATCH /admin/me/notifications/{id}`

The notification payload includes `items`, `unreadCount`, `read`, `createdAt`, and an `emailStatus` field. Current events are new bid, accepted bid, job completed, and new review. Email delivery is through Mailgun; in-app notifications persist independently of email delivery.

Multipart uploads use `POST /uploads` with parts `file`, `purpose`, and optional `jobId`. Supported purposes are `PROFILE_IMAGE`, `PROVIDER_DOCUMENT`, and `JOB_IMAGE`. The backend validates file signatures and enforces a 10 MiB limit and ownership rules. Private file retrieval uses `GET /uploads/{id}`; the public image route is restricted to a provider's currently selected active avatar. Use the Retrofit upload method with the file part named `file`, a `purpose` request body, and optional `jobId` request body. Keep private document downloads authenticated and do not cache them publicly.

These API declarations do not migrate the existing Compose screens from local demo state. Screen/ViewModel integration, upload progress, previews, notification empty/loading/error states, and end-to-end validation remain separate UI work. Backend storage currently uses a private local filesystem path; deployments must mount durable shared storage at the configured path.
