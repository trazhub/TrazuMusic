<div align="center">
  <img src="assets/icon/icon.png" alt="TrazuMusic app icon" width="96">
  <h1>TrazuMusic</h1>
  <p><strong>YouTube Music, native on Android.</strong></p>
  <p>A fast, light music app written in Rust. No embedded web player, and music that keeps playing with the screen off.</p>

  <p>
    <a href="https://github.com/trazhub/TrazuMusic/releases/latest"><img src="https://img.shields.io/github/v/release/trazhub/TrazuMusic?style=flat-square&color=ff4e45" alt="Latest release"></a>
    <a href="https://github.com/trazhub/TrazuMusic/releases"><img src="https://img.shields.io/github/downloads/trazhub/TrazuMusic/total?style=flat-square&color=ff4e45" alt="Downloads"></a>
    <img src="https://img.shields.io/badge/platform-Android%208.0%2B-333?style=flat-square" alt="Android 8.0+">
    <a href="LICENSE"><img src="https://img.shields.io/github/license/trazhub/TrazuMusic?style=flat-square&color=333" alt="License: GPL-3.0"></a>
  </p>

  <p>
    <a href="https://trazhub.github.io/TrazuMusic/">Wiki</a> ·
    <a href="https://github.com/trazhub/TrazuMusic/releases/latest">Download</a> ·
    <a href="https://trazhub.github.io/TrazuMusic/install.html">Install</a> ·
    <a href="https://trazhub.github.io/TrazuMusic/troubleshooting.html">Troubleshooting</a> ·
    <a href="https://github.com/trazhub/TrazuMusic/issues">Report a bug</a>
  </p>
</div>

<p align="center">
  <img src="docs/android/home.jpg" alt="Home feed" width="23%">
  <img src="docs/android/explore.jpg" alt="Explore" width="23%">
  <img src="docs/android/library.jpg" alt="Library" width="23%">
  <img src="docs/android/settings.jpg" alt="Settings" width="23%">
</p>

## What it does

- **Your music feed:** Home with mood filters and song mixes, Explore with new releases and charts, and search across songs, albums, artists and playlists.
- **Sign in with Google:** your library, liked songs, history and personal feed, through Google's own sign-in page inside the app.
- **Made for every phone:** the player bar and bottom navigation clear notches, status bars and gesture bars, and the layout adds columns on tablets, foldables and in landscape.
- **Background playback:** a media notification with controls keeps music going when you leave the app, and it shows up on Android Auto.
- **Native and light:** the interface is drawn by the app itself (Rust and egui) instead of a hidden browser.

## Install

1. On your phone, open the [latest release](https://github.com/trazhub/TrazuMusic/releases/latest) and download `ytm-rs-android.apk`.
2. Open it and allow installs from your browser or file manager if Android asks.
3. Tap **Install**, then **Open**.

Needs Android 8.0 or newer on a 64-bit ARM phone. Step-by-step help is in the [wiki](https://trazhub.github.io/TrazuMusic/install.html).

## Updates

Updates are published on this repository's [Releases](https://github.com/trazhub/TrazuMusic/releases). The app checks there and tells you when a newer version is out; download the APK and open it to install over the old one, keeping your data. More in the [wiki](https://trazhub.github.io/TrazuMusic/updates.html).

## Build from source

```bash
source android/env.sh
cargo build --lib --profile android --target aarch64-linux-android
VERSION_CODE=3 bash android/package.sh   # -> target/ytm-rs-android.apk
```

Requirements and the release checklist are in the [wiki](https://trazhub.github.io/TrazuMusic/build.html).

## Credits and license

TrazuMusic is built on [ytm-rs](https://github.com/grapedjuice/ytm-rs) by grapedjuice, a native YouTube Music app, and adds the Android app, sign-in, phone layout and packaging. Some online features (lyrics, Listen together) use services run by that project.

Free software under the [GNU GPL v3](LICENSE); the original copyright notices stay with the original work. Not affiliated with YouTube or Google. YouTube is a trademark of Google LLC. See [PRIVACY.md](PRIVACY.md).
