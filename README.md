# FixIt Mobile

Native Android application for the FixIt marketplace, built with Kotlin and Jetpack Compose. The product specification is ENJ0Y-Labs/fixit-frontend. This is a native implementation, not a WebView wrapper.

## Current status

- Current app version: `0.9.0` (versionCode `900`).
- Phase 9/10/11 foundation: JVM tests cover session and CSRF cookie scoping, expiry handling, and explicit session clearing. OkHttp adds CSRF headers to mutations. Release builds now require an HTTPS `FIXIT_API_BASE_URL`; CI checks debug tests/build and compiles the release variant. The versioned debug APK remains a CI artifact.

- Phase 1: Android project foundation and role-separated workspace navigation.
- Phase 2: Shared native design system and reusable Compose components.
- Phase 3: Native customer marketplace and customer workflows, using isolated local demonstration data.
- Phase 4: Native provider dashboard, profile, services, availability, job discovery, quotes, accepted-job progress, earnings, reviews and settings.
- Phase 5: Native admin dashboard, customer/provider directories, verification queue, job oversight, disputes/support, categories, analytics, settings and read-only admin account.
- Phase 6 foundation: Retrofit/OkHttp transport, route declarations, role repositories, cookie handling, timeout configuration, and normalized API errors.
- Phase 7: native customer/provider/admin sign-in, customer/provider registration, password recovery/reset, email verification, backend session restoration, role-locked workspaces, logout, CSRF headers, and AES-GCM encrypted persistent session cookies backed by Android Keystore.
- Phase 8 adds notification read/feed and multipart upload/download route declarations. See [BACKEND_INTEGRATION.md](./BACKEND_INTEGRATION.md).

The customer, provider and admin workspaces still use local demonstration records. The Phase 6 repositories are available, but the Compose screens have not yet been migrated to remote data. Provider messaging is excluded because the source frontend's root engineering guide explicitly excludes in-app chat and inbox workflows for both customers and providers.

## Production configuration

See [DEPLOYMENT.md](./DEPLOYMENT.md) for the production API URL, release-build validation, CI behavior, signing boundary, and device smoke tests.

## Stack

- Kotlin and Jetpack Compose
- Material 3 and AndroidX
- Coil for image previews
- JUnit and Compose UI tests

## Build and run the app

### Requirements

- Android Studio (current stable release recommended).
- JDK 17. Android Studio's bundled JBR 17 can be selected in **Settings → Build, Execution, Deployment → Build Tools → Gradle → Gradle JDK**.
- Android SDK 36 and the Android SDK Build-Tools installed through **Tools → SDK Manager**.
- An Android emulator (created in **Tools → Device Manager**) or a physical Android device with USB debugging enabled.

### Open the project in Android Studio

1. Clone or download this repository.
2. In Android Studio, select **File → Open** and choose the repository root, the folder containing `settings.gradle.kts`.
3. Wait for Gradle sync to finish. Install any SDK components Android Studio prompts for.
4. Select an emulator from the device dropdown, or connect an Android phone with USB debugging enabled.
5. Select the **app** run configuration and click **Run ▶**. Android Studio will build, install and launch FixIt on the selected device.

If Android Studio does not show an `app` run configuration, use **Run → Edit Configurations → + → Android App**, select the `app` module, and apply.

### Build from the terminal

The repository currently does not include the Gradle Wrapper, so the terminal commands below require Gradle to be installed and available on your PATH, plus JDK 17.

From the repository root:

```bash
gradle :app:assembleDebug
```

The generated debug APK is:

```text
app/build/outputs/apk/debug/fixit.apk
```

To run the unit tests:

```bash
gradle :app:testDebugUnitTest
```

To build and test in one go:

```bash
gradle :app:testDebugUnitTest :app:assembleDebug
```

To install the debug APK on a connected device or running emulator (with Android Debug Bridge available):

```bash
adb install -r app/build/outputs/apk/debug/fixit.apk
```

Then open **FixIt** from the device's app launcher. Alternatively, use Android Studio's Run button to build, install and launch it in one step.

On Windows PowerShell, run the same Gradle tasks using `gradle :app:assembleDebug` and `gradle :app:testDebugUnitTest`.


## Provider demo limitations

- Job opportunities, accepted jobs, bids, reviews and earnings are sample records, not live platform data.
- Profile, service, availability, preference, quote and job-progress changes remain in local Compose state for the current app session.
- Saving a quote does not send it to a customer. A quote is not an accepted job.
- Accepted-job status changes are local demonstrations. The customer has not been notified and no real job state has changed.
- Earnings are illustrative and separated into estimated, agreed and paid categories. No payout, withdrawal or bank-account action is available.
- Provider messaging is excluded by the source product rules.
- The provider Compose screens still use local fixtures; the repository layer is being aligned with the implemented backend contract, but the screens are not yet wired to it.

## Customer demo limitations

- Provider listings and seeded jobs are sample data, not live marketplace records.
- New jobs, cancellation, profile edits and reviews remain in local Compose state for the current app session.
- Payment options are informational only. No card, bank transfer, escrow, or payment-provider operation is performed.
- Image selection previews a local content URI only. No image is uploaded.
- The customer Compose screens still use local fixtures; the repository layer is being aligned with the implemented backend contract, but the screens are not yet wired to it.

## Admin demo limitations

- Admin records, metrics, verification decisions, account-status changes, job-status changes, support-case status changes, category edits and settings are local session demonstrations only.
- Admin access now requires a real backend admin session. Public admin registration is intentionally unavailable; admin accounts must be provisioned through the backend's controlled operator workflow.
- The admin Compose screens still use local fixtures; the repository layer is being aligned with the implemented backend contract, but the screens are not yet wired to it.
- Verification document names are sample metadata; no private documents are attached. Support case controls do not send messages, assign real cases, resolve real disputes or issue refunds.
- Admin account information is read-only. MFA and administrator self-service session management are not part of the current backend contract.
- Backend authorization must protect every admin operation. Hiding screens or requiring a local demo password does not secure admin data.

## Backend integration boundary

The FastAPI backend is implemented in [fixit-backend](https://github.com/ENJ0Y-Labs/fixit-backend). Mobile uses its session-cookie and CSRF contract. Persistent session and CSRF cookies are encrypted at rest with AES-GCM and an Android Keystore key; the raw session cookie is never exposed to Compose UI. A production API URL has not been assumed or committed. Existing Compose screens remain on demo fixtures until each screen is migrated and verified against a running deployment. Cookie expiry, request/response fields, money units, pagination, upload rules, and admin permissions must remain aligned with the backend contract. Release builds now require an explicit HTTPS API base URL; see [DEPLOYMENT.md](./DEPLOYMENT.md).

The frontend engineering guide excludes customer/provider messaging and inboxes, so those workflows remain excluded from mobile.


## Phase 8 API contract

The API interface now declares customer/provider notification feeds and read-state updates, multipart profile/document/job-image uploads, private upload downloads, and public provider avatar downloads. These are transport declarations only: Compose screens still use demo fixtures until dedicated ViewModels and screens are migrated and verified against a running backend. Provider documents and private job files must never be treated as public URLs. The current app version is 0.9.0 (versionCode 900); CI names the APK artifact from `versionName`. See [QUALITY_ASSURANCE.md](./QUALITY_ASSURANCE.md) for automated coverage and the physical-device release checklist.


## Phase 7 authentication boundary

The root app restores the current account with `GET /auth/me` before showing a workspace. A successful login must return a role matching the selected sign-in role. The app then opens only the corresponding Customer, Provider, or Admin workspace; workspace switching is disabled. Sign-out calls the backend and clears local cookies even if the network request fails.

Customer and Provider can register. Admin has login only because the backend explicitly rejects public admin registration. Registration does not create a session; the user must verify the email token and sign in. Password reset and email verification use the backend's single-use token endpoints.

The cookie jar persists only persistent cookies, scoped by host and path. Cookie values are encrypted using AES/GCM/NoPadding with a key generated in Android Keystore. A 401 response clears the local cookie store. The backend remains responsible for authorization on every protected route.

The workspace content itself is still demo data. Authentication and role gating do not mean the customer/provider/admin feature screens have been migrated to live API data. Backend role enforcement is authoritative.
