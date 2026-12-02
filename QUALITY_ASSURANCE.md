# FixIt Mobile Quality Assurance

Phase 8 adds repeatable automated checks for the current native mobile implementation.

## Automated checks

The Android CI workflow runs:

1. JVM unit tests: `gradle :app:testDebugUnitTest`
2. Debug APK assembly: `gradle :app:assembleDebug`
3. Release configuration validation and release assembly using an HTTPS API URL.
4. Compose instrumentation tests on Android API 29 and API 35 emulators: `gradle :app:connectedDebugAndroidTest`
5. Versioned debug APK upload as a GitHub Actions artifact.

The JVM suite covers API error parsing, cookie host/path scoping, cookie expiry and clearing, repository request contracts, authentication request payloads, role-specific customer/provider/admin API routes, authorization failures, and offline-to-online retry behavior.

The emulator suite covers customer, provider and admin navigation, customer form validation, shared components, authentication form validation, and rejection of a login response whose backend role does not match the selected workspace.

## Architecture note

The current mobile app does not yet contain dedicated ViewModel classes. Its repositories are invoked from Compose screens. Phase 8 tests the existing repository boundary directly rather than introducing unused ViewModels solely to satisfy a test checklist. When a screen is migrated to a ViewModel, add ViewModel state-transition tests alongside that migration.

## Manual physical-device checklist

Emulator CI is not a substitute for testing physical devices. Before a production release, run the following on at least one small Android phone and one larger phone/tablet, and record device model, Android version, and result:

- Install, launch, background, resume, and force-stop/relaunch.
- Sign in as Customer, Provider, and Admin; verify each account opens only its own workspace.
- Sign out, expire/revoke a session, and verify the app returns to sign-in.
- Exercise registration, email verification, forgot-password, and reset-password against a staging backend.
- Navigate customer marketplace, job creation/validation, job list, and account.
- Navigate provider opportunities, quote validation, accepted jobs, progress, and account.
- Navigate admin overview, directories, verification, jobs, support, categories, and settings.
- Toggle airplane mode during a request, restore connectivity, and retry without losing entered form data.
- Verify keyboard behavior, scrollability, touch targets, system bars, and layouts at 320dp, 360dp, 393dp, 600dp, and 840dp widths where available.
- Verify no crashes, clipped controls, inaccessible labels, or unexpected workspace switching.

Physical-device and live staging-backend checks require an operator and are not represented as completed by CI.
