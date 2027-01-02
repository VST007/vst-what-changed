# VST What Changed

<p>
<a href="https://github.com/VST007/vst-what-changed/releases"><img align="middle" src="https://img.shields.io/github/v/release/VST007/vst-what-changed?include_prereleases&style=for-the-badge&label=Download&color=F2B84B" alt="Download the latest version"></a>
<a href="https://youtu.be/7GQ3PMyO-vc"><img align="middle" src="https://img.shields.io/badge/Watch_on-YouTube-FF3B3B?style=for-the-badge&logo=youtube&logoColor=white" alt="Watch the video on YouTube"></a>
<a href="https://github.com/VST007/vst-what-changed/releases"><img align="middle" src="https://img.shields.io/github/downloads/VST007/vst-what-changed/total?label=downloads&color=F2B84B" alt="Downloads"></a>
<a href="https://github.com/VST007/vst-what-changed/issues/new?template=problem.yml"><img align="middle" src="https://img.shields.io/badge/report_a-problem-6B717C" alt="Report a problem"></a>
</p>

See what a system update changed on your phone. A free, open-source Android app from the VelianSpeaksTech channel.

It saves a snapshot of your phone before an update, notices the update by itself, and shows what is different: new,
removed and updated system apps, the security patch, kernel, GPU driver and modem, and clues about features that aren't out yet.

**This is a beta.** It is made for **Samsung Galaxy and Google Pixel** phones. OPPO, Xiaomi, Redmi, POCO and other brands have basic support.

**Private by design.** No internet permission, no ads, no accounts, no tracking. The app sees the list of your apps, but never looks
inside your own ones, and nothing leaves your phone unless you share it: [what the app reads, and why](PRIVACY.md).

<p align="center">
  <img src="docs/screenshots/result.webp" width="24%" alt="The result after an Android beta update on a Pixel 10 Pro: 34 of 379 system apps changed">
  <img src="docs/screenshots/changes.webp" width="24%" alt="One group opened: the apps that changed, with the old and the new version">
  <img src="docs/screenshots/app.webp" width="24%" alt="The page about one app: what it does, what changed in it, its version, size and permissions">
  <img src="docs/screenshots/search.webp" width="24%" alt="Search: clues and system apps that fit the word ims">
</p>

## New in 1.0-beta3

- **Search in hidden texts:** type a word such as "scam" and see where it appears inside the key system apps, also without an update
- **System UI on Samsung** can be read now, on One UI 9.0 and the 9.5 beta
- **Lists of apps inside the system**, such as Samsung's AI agent apps: what an update added or removed
- **Xiaomi, Redmi and POCO:** basic support
- **The Update button** looks for your phone maker's own update page first

All changes: [release notes](https://github.com/VST007/vst-what-changed/releases). **Coming from an older beta?** Download beta 3 and install it over the old app.
Don't uninstall it first: your snapshots and results stay.

## Install

1. On your phone (Android 13 or newer), open the [releases](https://github.com/VST007/vst-what-changed/releases) and download the `.apk` file.
2. Open it. Android may ask you to allow installs from your browser.
3. Open the app and tap **Save a snapshot**. Do this **before** your next system update.

**Already updated?** The app can't look back. You see your phone as it is now, and the first result comes after the next update.
If someone with the same phone model shares a "before" file, you can open that instead.

**New versions:** the app has no internet access, so it can't look for them. **Check for updates** in its menu opens
[our page](https://vst007.github.io/vst-what-changed/) in your browser, which shows if you have the newest one.
Each release lists the APK's SHA-256, so you can check that your download is the original file.

## What it does

- **Your phone now:** system apps and their versions, security patch, kernel, GPU driver and modem, sorted into groups.
- **After an update:** one notification, then the result. One sentence says what kind of update it was, and the most interesting changes come first.
- **Uninvited:** apps that came back and permissions that were switched on.
- **Search, and a page for every system app:** what it does, its version, size and permissions, and what the last update changed in it.
- **Update history:** every result stays on your phone, one for each update.
- **Search in hidden texts:** what is written inside key system apps such as Settings and Camera. It may be in use already, or never launch.
- **Clues:** new texts, lists of apps and feature switches inside the system and its apps. Not confirmed: the feature may never launch.
- **Share:** a picture for posts and videos, or one HTML file that works offline: every change, or your phone as it is now. Your own apps are never in them.
- **Snapshot files:** save your phone as it is now or as it was before the update, for after a factory reset or for others with the
  same phone model.

The HTML report, opened on a computer:

<p align="center">
  <img src="docs/screenshots/report.webp" width="100%" alt="The HTML report: the same Pixel update with the security patch, modem, build and every changed app">
</p>

## What it can't see

Android hides some things from apps: a new look without new texts, features switched on later from a server, most hidden
settings, and changes inside the camera or modem firmware. So the app never claims to show everything.

## Problems

[Report a problem](https://github.com/VST007/vst-what-changed/issues/new?template=problem.yml) (needs a free GitHub account). Issues are public.

## Build it

**Who makes this?** I'm VelianSpeaksTech, a tech reviewer on YouTube. I co-build this app with Claude, an AI assistant: we trade ideas, Claude writes the code, and I test it on my own phones, call out what needs fixing, and decide what ships. All the code is public, so anyone can check what the app reads on your phone.

Kotlin and Jetpack Compose, minSdk 33. GitHub Actions runs the tests, builds the APK and uses the app on an emulated phone
(`ci/smoke.py`). Making a release: [RELEASING.md](RELEASING.md).

## License

The code is under the [GNU General Public License v3.0](LICENSE): you may use, change and share it, and changed versions
that you share must stay open under the same license. Fonts and libraries: [CREDITS.md](CREDITS.md).

This project is not connected to Samsung, Google, Xiaomi or any other phone maker.
