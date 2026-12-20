# Privacy

VST What Changed has no internet permission, no accounts, no ads and no analytics. The app can't send anything anywhere by itself.

## What it reads

- The list of installed apps, with versions, permissions and whether they are switched on. This is how it finds what changed.
  This includes your own apps, only to warn you if an update changes them, for example by switching one back on or giving it a new
  permission. The app never looks inside them.
- Facts about the system: model, Android version, build, security patch, kernel, GPU driver, modem, default apps.
- Texts, names of screens and pictures, and feature switches inside system apps. Searching in them happens only on your phone.

## What stays on your phone

The snapshots, and one result for each update, are kept in the app's own storage, which other apps can't open and which is not in Android's backup.
Uninstalling the app deletes them.

## What leaves the app, only when you choose it

- **Picture, HTML report and saved snapshot file:** they hold your phone's model, build and system apps. Your own apps and your
  choices about them are left out.
- Android hands them to the app or folder you pick. Pictures you save stay in your gallery after the app is gone.
- Links such as the official security bulletin open in your browser.
- **Check for updates**, and the few reminders about new versions, open our page https://vst007.github.io/vst-what-changed/ in your
  browser. The page is on GitHub and asks GitHub for the list of versions, so GitHub sees that visit, like any website. The app puts
  its own version at the end of the address, in a part that browsers don't send to any server. The page has no cookies and no analytics.

## Permissions

| Permission | Why |
| --- | --- |
| See all installed apps | Compare the system apps before and after an update, and warn you if it changed one of your own |
| Run at startup | Notice after a restart that the phone was updated |
| Notifications | Say once that the result is ready, and once that a new version of the app was planned. Optional, and each can be switched off |

## Questions

Open an issue: https://github.com/VST007/vst-what-changed/issues. Issues are public, so please leave out personal details.
