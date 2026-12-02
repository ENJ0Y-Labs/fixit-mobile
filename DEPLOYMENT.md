# Mobile production configuration

The mobile app uses the same deployed FastAPI base URL as the customer/provider/admin web apps.

## Local development

The Android emulator default is `http://10.0.2.2:8000/api/v1/`. This maps to the host machine's FastAPI port 8000. A physical Android device must use the host computer's LAN IP address instead, or a reachable HTTPS development URL.

## Release builds

Release variants must not silently target the Android emulator. Supply the production API URL through a Gradle property or environment variable:

```bash
FIXIT_API_BASE_URL=https://api.example.com/api/v1/ gradle :app:assembleRelease
```

PowerShell:

```powershell
$env:FIXIT_API_BASE_URL = "https://api.example.com/api/v1/"
gradle :app:assembleRelease
```

The release task fails unless the URL uses HTTPS and ends with a slash (Retrofit base URL requirement). Do not commit production URLs if they are environment-specific, and never place API secrets in the Android app. Anything packaged in the APK is public.

The Android CI workflow continues to run:

```bash
gradle :app:testDebugUnitTest :app:assembleDebug
```

It additionally compiles a release variant against a non-secret HTTPS placeholder to validate the release configuration. The uploaded CI APK remains a debug artifact and is not suitable for store distribution. Before publishing, configure a protected Android signing key and credentials in the release pipeline; do not commit the keystore or passwords.

## Production smoke test

After the backend is deployed:
1. Build a release variant with the real HTTPS API base URL.
2. Install on a physical device using a production-like network.
3. Sign in and restore the session after app restart.
4. Perform an authenticated CSRF-protected mutation.
5. Confirm logout invalidates the server session.
6. Confirm API failures show an error instead of falling back to local demo data.

The existing Compose workspaces still contain demo-driven screens. Passing transport/build checks does not mean every mobile workflow has been migrated to live backend data.
