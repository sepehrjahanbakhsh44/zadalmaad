# Android signing key — ZadAlMaad

> **The one permanent signing identity for every future version is the original v0.1.52 key. Never create a replacement.**

## One canonical file path

**Repository root:** `signing/zad-al-maad-debug.keystore`

This is the only path future builds and maintainers should use. Keep a local copy at this path when building on a developer machine.

**GitHub Actions recovery/cache path:** `~/.android/zad-al-maad-debug.keystore`

CI restores the original key from that protected cache location, then copies it to the canonical path above. The workflow passes the canonical absolute path to Gradle using `ANDROID_KEYSTORE_PATH`. Do not introduce a new filename or a different key path in later versions.

## Key identity

- Original key lineage: v0.1.52
- Alias: `zadalmaad`
- Keystore filename: `zad-al-maad-debug.keystore`
- Keystore type: Java keystore (version-52 compatible)

The keystore file itself is intentionally **not stored in this public repository**. The directory contains this README as a permanent pointer to the canonical location.

## Security — do not weaken this

- Never commit the keystore, paste its Base64 contents into source, or attach it to an issue/PR.
- `.gitignore` explicitly excludes `/signing/*.keystore`, `*.jks`, `*.p12`, and `*.pfx`.
- Keep a separate encrypted offline backup of the original file.
- CI may access it only through the existing protected GitHub Actions cache or a protected encrypted secret.
- Never print the keystore contents, passwords, or encoded key data in CI logs.
- If the original key cannot be restored, stop the build. **Do not generate a new key**, because users would no longer be able to install the update over the existing app.

## Local setup

1. Place the original file at `signing/zad-al-maad-debug.keystore`.
2. Verify that it is the expected key (keytool will prompt for the password):

   ```bash
   keytool -list -keystore signing/zad-al-maad-debug.keystore -alias zadalmaad
   ```

3. Build with `ANDROID_KEYSTORE_PATH` pointing to that exact file.

## For every future version

Before changing the version number or building an APK, read this file. Keep the canonical path, alias, and original key unchanged. The authoritative CI implementation is `.github/workflows/build-apk.yml`.
