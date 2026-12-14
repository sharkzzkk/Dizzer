# Developing Dizzer

Everything about building Dizzer and finding your way around its code. For
what the app does and how to install it, see the [README](../README.md)
([português](../README.md), [English](../README.en.md)).

The project lives in [`src/`](../src/): every command below is run from there.

> **0.1 reset:** version numbering restarted at 0.1 and the release signing
> key was regenerated. The application ID and Kotlin namespace remain
> `dev.shark.dizzer` (source paths therefore retain `dev/shark/dizzer`), but
> because the certificate changed, builds before 0.1 cannot be updated in
> place — uninstall the old app once. From 0.1 on, the signing key below must
> never be regenerated, or every following release breaks the same way again.

This `docs/` folder, the READMEs and the licence sit at the repository root.

- [Architecture](#architecture)
- [Building](#building)
- [Signing a release build](#signing-a-release-build)
- [Releases and the download link](#releases-and-the-download-link)
- [Audit notes for 0.1](AUDIT-0.1.md)
- [Notes for anyone reading the code](#notes-for-anyone-reading-the-code)

## Architecture

```
┌───────────────────────────────────────────────────────────┐
│ Compose UI                                                │
├───────────────────────────────────────────────────────────┤
│ MediaController ──► MediaSession                          │  notification, lock screen, Bluetooth
├───────────────────────────────────────────────────────────┤
│ PlaybackService                                           │  foreground service, owns the player
├───────────────────────────────────────────────────────────┤
│ MusicBackend            selected once, swapped on change  │
├──────────────────────────┬────────────────────────────────┤
│ SpotifyBackend           │ YouTubeBackend                 │
│   LibrespotPlayer        │   ExoPlayer                    │
│     : SimpleBasePlayer   │     + YouTubeStreamResolver    │
├─────────────────┬────────┼──────────────────┬─────────────┤
│ Web API (HTTPS) │ JNI ──►│ NewPipeExtractor │ innertube   │
│ search, top     │ libsq… │ search, streams  │ the account │
│ tracks, devices │ libre… │ anonymous        │ library     │
└─────────────────┴────────┴──────────────────┴─────────────┘
```

Spotify plays through [librespot](https://github.com/librespot-org/librespot):
audio is streamed in-process by a native Rust core, reached over JNI. YouTube
Music plays through ExoPlayer.

`MusicBackend` is the seam: every catalogue read and the `Player` itself come
from it, so no screen has to know which service is answering. A backend that
cannot do something, as YouTube Music has no Connect device list, returns the
empty value rather than throwing, and that is what keeps one UI usable on both.

On the YouTube side the split is by what needs an account, not by preference.
Search, trending and stream URLs are public and go through NewPipeExtractor,
which is why the app works before anyone signs in and for anyone who never does.
The library is the account's own, so it goes through the vendored
[`src/innertube/`](../src/innertube/) module with the session cookie attached.

On the Spotify side the catalogue comes from the access point
(`src/native/src/catalog.rs`), not from `api.spotify.com`: the Web API meters
requests per application, and there is no streaming endpoint there at all. The
Web API is used only where the access point has nothing to offer: search, the
account's top tracks, the Connect device list and editing playlists. That is why
Dizzer asks you to register an application of your own.

The player keeps no copy of the engine's state: `LibrespotPlayer` reports only
what the engine has confirmed by event. That is why the seek bar never runs
ahead of the audio.

## Building

Requirements (the same ones CI installs, see [`.github/actions/setup`](../.github/actions/setup/action.yml)):

- JDK 21 (the code targets Java 17)
- Android SDK platform 37, build-tools 36.0.0, CMake 3.22.1 and
  **NDK 28.2.13676358**
- Rust (stable) with the Android targets
- `cargo-ndk` 4.1.2

```bash
rustup target add aarch64-linux-android armv7-linux-androideabi
cargo install cargo-ndk --version 4.1.2 --locked
sdkmanager --install "ndk;28.2.13676358"
```

Then, from `src/`:

```bash
cd src
./gradlew :app:assembleDebug
```

The `cargoBuild` task cross-compiles the core and copies the `.so` files into
`app/src/main/jniLibs`. A local build makes the `arm64-v8a` APK alone. The release workflow builds the additional 32-bit native libraries to assemble one universal APK; `-Pdizzer.allAbis=true` enables all ABI variants for local testing.

Tests: `./gradlew :app:testDebugUnitTest`.

Tools that regenerate assets are run from `src/` too, and write into `../docs`:

```bash
python3 -m pip install --user Pillow  # once, for icon generation
python3 tools/icon.py            # every launcher/notification icon, from app/icon-src/dizzer.jpg
python3 tools/social-preview.py  # docs/social-preview.png (macOS font required)
```

## Signing a release build

The release build is signed with a real key when `keystore.properties` exists
beside the project, and with the debug key otherwise. The file and the keystore
are both ignored by git and must stay that way.

```bash
keytool -genkey -v -keystore dizzer-release.jks -keyalg RSA \
        -keysize 2048 -validity 10000 -alias dizzer
```

```properties
# keystore.properties, never commit this
storeFile=dizzer-release.jks
storePassword=…
keyAlias=dizzer
keyPassword=…
```

## Releases and the download link

The release workflow assembles the ABI variants and publishes exactly one file:
`dizzer-universal.apk`. That single APK works across 32-bit and 64-bit Android
devices. Before uploading, the workflow removes existing APK attachments from
the target release so reruns cannot leave duplicate ABI or versioned packages.
The current release is `v0.1` (`versionName = "0.1"`, `versionCode = 1`). The release workflow may replace the APK attached to this same release while the version remains 0.1. A future version name creates a fresh release.
The in-app updater uses the same universal APK.


If the link gives a 404, the workflow has not finished (or failed): check the
**Actions** tab, and that **Releases** on the repository page lists a release
with `dizzer-universal.apk`.

### Signing with your own key (do this once)

The release workflow now refuses to publish unless a persistent signing
key is configured. This is essential: hosted CI runners are disposable, so a
debug key generated on one run is not the key from the next run. Android
rejects an APK signed with a different certificate as an update.

Create one release key and keep a secure backup. Do not regenerate it for a
future version: losing it means existing installations signed with it cannot
be updated in place.

```bash
keytool -genkey -v -keystore dizzer-release.jks -keyalg RSA \
        -keysize 2048 -validity 10000 -alias dizzer
base64 -w0 dizzer-release.jks    # macOS: base64 -i dizzer-release.jks
```

**One-time migration warning (0.1):** the pre-0.1 releases were wiped and the
signing key regenerated for 0.1. An APK signed before the reset cannot be
updated in place by 0.1 or anything after it. Back up anything important,
uninstall the old Dizzer once, then install 0.1. Every release from 0.1 on
uses the same persistent key and updates in place.

Then add four secrets under **Settings → Secrets and variables → Actions**:
`SIGNING_KEYSTORE_BASE64` (the output above), `SIGNING_STORE_PASSWORD`,
`SIGNING_KEY_ALIAS` (`dizzer`) and `SIGNING_KEY_PASSWORD`. Keep the `.jks` file
somewhere safe: lose it and no later build can update the installed apps.

## Notes for anyone reading the code

**Karaoke is centre masking, not stem separation.** How the vocal reduction
works on every playback path, why cloud separation APIs and on-device neural
models are not the default, and what adopting them would take:
[VOCAL-SEPARATION.md](VOCAL-SEPARATION.md).

**`librespot-core` is patched.** A local copy under `native/vendor/`, wired in
with `[patch.crates-io]`. Five changes: the advertised OS is pinned to
`"linux"` so it agrees with the desktop client id, Mercury gained POST and
header fields so listening events can be posted, the session carries a language
so artwork comes back in it, a non-premium account no longer exits the process,
and audio keys are retried, remembered and their refusals reported. All five are explained in
[src/native/vendor/README.md](../src/native/vendor/README.md).

**OAuth uses the keymaster client id on a fixed port.** The redirect has to be
exactly `http://127.0.0.1:5588/login`, the only one registered for that id, and
the socket must be bound to the IPv4 loopback explicitly: on Android
`InetAddress.getLoopbackAddress()` answers `::1` and the browser then fails the
redirect with `ERR_CONNECTION_REFUSED`.

**`MediaSession.Callback` is not optional.** A session never hands a
controller's `MediaItem`s to the player directly; it asks the app to resolve
them first, and the default implementation rejects every item without a
playable URI. Ours carry only a `mediaId`, so without `onAddMediaItems` the call
vanishes silently.

**Do not rebuild the playlist in `getState()`.** It runs on every
`invalidateState`, which includes each position update: rebuilding dozens of
`MediaItemData` twice a second makes enough garbage to be heard as stuttering.
The list is cached and dropped only when the queue actually changes.

**Keep NewPipeExtractor current.** YouTube breaks extraction deliberately and
often, and a version a few months stale does not fail loudly: v0.24.6 still
searched fine while every stream answered "The page needs to be reloaded". If
YouTube playback stops working and search does not, bump that version first.

**`vergen` is pinned to 9.0.6.** `librespot-core` 0.8.0's build script does not
compile against 9.1.0, a semver-compatible bump that changed the `Add` trait.
The pin lives in `native/Cargo.lock`.

**Token refresh is serialised.** `TokenStore.validAccessToken()` takes a mutex
before refreshing. Spotify rotates refresh tokens, so without it two parallel
requests around expiry would each refresh and the loser would save a token that
is already dead. It is the bug behind the random logouts in most other clients.
