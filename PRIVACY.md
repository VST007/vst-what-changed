# Privacy

VST What Changed has no internet permission, no accounts, no ads and no analytics. The app can't send anything anywhere by itself.

## What it reads

- The list of installed apps, with versions, permissions and whether they are switched on. This is how it finds what changed.
  This includes your own apps, only to warn you if an update changes them, for example by switching one back on or giving it a new
  permission. The app never looks inside them.
- Facts about the system: model, Android version, build, security patch, kernel, GPU driver, modem, default apps.
- Texts and feature switches inside system apps.

## What stays on your phone

The snapshots and results are kept in the app's own storage, which other apps can't open and which is not in Android's backup.
Uninstalling the app deletes them.

## What leaves the app, only when you choose it

- **Picture, HTML report and saved snapshot file:** they hold your phone's model, build and system apps. Your own apps and your
  choices about them are left out.
- Android hands them to the app or folder you pick. Pictures you save stay in your gallery after the app is gone.
- Links such as the official security bulletin open in your browser.

## Permissions

| Permission | Why |
| --- | --- |
| See all installed apps | Compare the system apps before and after an update, and warn you if it changed one of your own |
| Run at startup | Notice after a restart that the phone was updated |
| Notifications | Say once that the result is ready. Optional |

## Questions

Open an issue: https://github.com/VST007/vst-what-changed/issues. Issues are public, so please leave out personal details.
