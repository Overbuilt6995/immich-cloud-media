# AGENTS.md: immich-cloud-media (Joash's fork)

Fork of [Dreaming-Codes/immich-cloud-media](https://github.com/Dreaming-Codes/immich-cloud-media): shows an Immich library in Android's photo picker. `README.md` is upstream's. This repo is **public**: no private hostnames, tokens or keys in it.

- **What we added (2026-12-31):** custom headers at sign-in, for a server behind Cloudflare Access (`network/CustomHeaders.kt`; README § "Use a server behind a proxy that needs headers"), and a fix for sign-out crashing while a connection is open (`ApiClient.replaceClient`).
- **Branches:** `feat/custom-headers` is what goes upstream, without these agent files. `master` is upstream plus that branch plus these files. Pushing to `upstream` is disabled.
- **Update:** `git fetch upstream && git merge upstream/master` on `master`, then build.
- **Open items:** [docs/needs-attention.md](docs/needs-attention.md).

## Build and install

```sh
cd ~/Documents/projects/immich-cloud-media && export ANDROID_HOME=~/Android/Sdk JAVA_HOME=/usr/lib/jvm/temurin-21-jdk
sh ./gradlew testDebugUnitTest assembleRelease
BT=~/Android/Sdk/build-tools/36.0.0; O=app/build/outputs/apk/release
"$BT"/zipalign -f -p 4 $O/app-release-unsigned.apk $O/immich-cloud-media-headers.apk
"$BT"/apksigner sign --ks ~/.android/debug.keystore --ks-pass pass:android $O/immich-cloud-media-headers.apk
adb -s "$(~/Documents/projects/workstation/devices/pixel-9-pro-xl/adb-pixel.sh)" install -r $O/immich-cloud-media-headers.apk
```

- Always sign with `~/.android/debug.keystore`. An APK from upstream's releases has another key, so switching means uninstalling first.
- Unit tests run on the JVM and cannot show main-thread network crashes. Check sign-in and sign-out on an emulator (`-gpu host`) against an HTTPS server.
