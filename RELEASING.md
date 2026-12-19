# Releasing VST What Changed

## Once: the signing key

Every version must be signed with the same key. If the key is lost, nobody can update the app any more: they would have to
uninstall it and lose their snapshots. If someone else gets it, they can publish fake updates.
So: keep two backups (for example a password manager and a USB stick), and never put it in the repo or in a chat.

You need `keytool`. It comes with Java and with Android Studio (`C:\Program Files\Android\Android Studio\jbr\bin\keytool.exe`).
In PowerShell, in a folder that is **not** this repo:

```powershell
keytool -genkeypair -v -storetype PKCS12 -keystore vst-what-changed-release.p12 -alias vst-what-changed -keyalg RSA -keysize 4096 -validity 10000
```

Choose a long password. The name can be just `VST What Changed`: it is visible in every APK. The alias must stay `vst-what-changed`.

Copy the key as text:

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("$PWD\vst-what-changed-release.p12")) | Set-Clipboard
```

On GitHub, open Settings > Secrets and variables > Actions > New repository secret and add:

| Name | Value |
| --- | --- |
| `RELEASE_KEYSTORE_BASE64` | the text you just copied |
| `RELEASE_KEYSTORE_PASSWORD` | the password |

## Every release

1. Raise `versionCode` and `versionName` in `app/build.gradle.kts` and add `release-notes/<version>.md`.
   Choose `nextVersionPlanned` there too: around that day the app says once that a new version was planned. A build with the real key
   stops when this date is missing or over, or when the version still has a test name.
2. Actions > Android build > Run workflow, once as it is (tests on an emulated phone) and once with **signed** ticked.
   The second run gives back the real APK. Install and test it.
3. Actions > Release > Run workflow on `main`. It makes a draft release with the APK and its SHA-256. Versions with "beta" in the name are marked as a pre-release.
4. Install the draft's APK over the old version, then press **Publish release**. That also creates the tag.

A test build (`what-changed-<version>-test`) is a separate app, "VST What Changed Test", so both can be on one phone.

## Google's developer verification

From January 2027 Google rolls this out worldwide, step by step. On most Android phones, apps from unverified developers
then lose the normal install experience, also when the APK comes from GitHub. Choices and current rules:
https://developer.android.com/developer-verification
