# F-Droid submission preparation

Status: upstream listing metadata published; request for packaging submitted:
https://gitlab.com/fdroid/rfp/-/work_items/4524
Inclusion and the buildserver recipe are not yet validated. The vocal-removal and karaoke systems were removed in version 0.1; the current
playback feature set is described in the user guide.

Local verification (last checked before the 0.1 release): `./gradlew :app:assembleRelease --offline`
completed successfully with JDK 21 and Rust 1.97.1. This used existing local
dependency caches and native outputs; it is not a clean buildserver test or a
reproducibility check. Docker and fdroidserver are not installed on this host.

> **Compatibility note:** `dev.shark.dizzer` remains the application ID; it is not the user-facing app name. Versioning and signing restarted at 0.1, so pre-0.1 installs cannot be updated in place. Uninstall one before installing 0.1; later updates use the persistent 0.1 signing key.

## Listing

English listing assets are in `src/fastlane/metadata/android/en-US`. The current
release is 0.1, versionCode 1. Screenshots and icon are copied from the
existing documentation.

## Review questions

- Spotify and YouTube Music are proprietary network services. Propose
  `NonFreeNet`; let reviewers determine additional labels.
- `src/app/src/main/assets/websdk/player.html` dynamically loads
  `https://sdk.scdn.co/spotify-player.js` in an optional WebView playback mode.
  The SDK is not bundled. The official policy does not explicitly resolve
  this specific case: ask reviewers whether it is acceptable or requires a
  build variant excluding that mode. A network-service label alone does not
  establish acceptance of proprietary executable code.
- Screenshots show third-party album artwork. Verify redistribution rights or
  replace them with screenshots using cleared/demo artwork before submission.
- Review the GitHub updater's consent and signing behavior for F-Droid builds;
  APKs signed by F-Droid cannot update using the upstream signing key.

## Build recipe still to validate

- JDK 21; compile SDK 37 (`platforms;android-37` in current CI), build tools
  36.0.0, NDK 28.2.13676358, CMake 3.22.1. Confirm availability and toolchain
  acceptance in F-Droid's buildserver.
- Pin a Rust toolchain compatible with the full Cargo.lock dependency tree;
  current CI uses moving `stable`. cargo-ndk is pinned to 4.1.2.
- Prefetch Bungee and its submodules as pinned source before the offline build;
  the current Gradle fetch task clones from GitHub when sources are absent.
- Resolve and audit Maven/JitPack dependencies, including the Jellyfin FFmpeg
  decoder AAR and MetrolistExtractor; verify licenses and source availability.
- Compile both Rust ABIs and Bungee from source. Do not reuse local jniLibs.
- Start with the universal release APK. ABI-specific APKs currently share the
  same versionCode, so a split listing needs a deliberate version-code scheme.
- Run fdroid scanner/lint and a clean build of the selected tagged revision.
  Do not claim a working recipe or reproducibility until these checks pass.

## References

- https://f-droid.org/docs/Submitting_to_F-Droid_Quick_Start_Guide/
- https://f-droid.org/docs/Inclusion_Policy/
- https://f-droid.org/docs/Anti-Features/

After the review questions and build checks are resolved, submit a merge
request to fdroid/fdroiddata with `metadata/dev.shark.dizzer.yml` and the
verified build instructions. Upstream metadata must be present in the chosen
release tag; the existing `v0.1` tag is the release selected for the current listing; its recipe and reproducibility still need F-Droid validation.
