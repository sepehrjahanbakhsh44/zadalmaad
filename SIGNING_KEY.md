# Android APK signing — ZadAlMaad

## Permanent signing identity

All builds from the first clean-install release onward must use the same private keystore provisioned through GitHub Actions secrets.

- Keystore filename: `zad-al-maad-release-signing.jks`
- Alias: `zadalmaad-release`
- SHA-256 certificate fingerprint:

`D7:ED:00:D3:BB:C4:01:2D:49:E8:CE:57:6A:F7:BA:62:8E:F4:D0:CC:C4:A8:06:3B:37:35:DB:FA:86:A7:1E:A5`

The private keystore is not committed to this repository. Keep the downloaded JKS file and its passwords in separate secure backups. Never put the keystore, its Base64 content, or passwords in source files, commits, issues, pull requests, or workflow logs.

## Required GitHub Actions repository secrets

In the repository, open **Settings → Secrets and variables → Actions → New repository secret** and create:

| Secret name | Value |
|---|---|
| `ANDROID_SIGNING_KEY_BASE64` | Base64 content of the exact JKS file |
| `ANDROID_KEYSTORE_PASSWORD` | Keystore password supplied with the key |
| `ANDROID_KEY_ALIAS` | `zadalmaad-release` |
| `ANDROID_KEY_PASSWORD` | Private-key password supplied with the key |

The workflow checks the certificate fingerprint before building and stops if a secret is missing or the fingerprint does not match. It never generates a replacement key.

## Compatibility notice

This newly generated key is a new signing identity. Versions signed with a different certificate cannot be updated in place and must be uninstalled before installing the first APK signed with this key. Versions older than v0.1.99 are outside the supported migration scope. Compatibility with v0.1.99 is not established unless its installed APK has this exact certificate; if it does not, users must uninstall it before installing v0.1.100. Every later update must retain this exact key.

The proposed first clean-install build is version `0.1.100` (versionCode `100100`).
