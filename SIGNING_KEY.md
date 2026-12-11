# Android APK signing — ZadAlMaad

## Permanent signing identity

All builds from the first clean-install release onward must use the same private keystore provisioned through GitHub Actions secrets.

- Keystore filename: `zad-al-maad-release-signing.jks`
- Alias: `zadalmaad-release`
- SHA-256 certificate fingerprint:

`C9:E2:6B:76:4A:99:79:9B:6D:F5:89:CA:F0:CB:ED:8D:0D:37:F9:47:C3:0B:CD:86:8A:69:8C:70:65:98:0C:54`

The private keystore is not committed to this repository. Keep the downloaded JKS file and its passwords in separate secure backups. Never put the keystore, its Base64 content, or passwords in source files, commits, issues, pull requests, or workflow logs.

## Required GitHub Actions repository secrets

In the repository, open **Settings → Secrets and variables → Actions → New repository secret** and create:

| Secret name | Value |
|---|---|
| `ANDROID_SIGNING_KEY_BASE64` | Base64 content of the exact JKS file |
| `ANDROID_KEYSTORE_PASSWORD` | Keystore password supplied with the key |
| `ANDROID_KEY_ALIAS` | `zadalmaad-release` |
| `ANDROID_KEY_PASSWORD` | Private-key password supplied with the key |

The workflow checks the certificate fingerprint before building and stops if a secret is missing or the fingerprint does not match. The pinned fingerprint identifies the permanent key generated for this release.

## Compatibility notice

This newly generated key is a new signing identity. Versions signed with a different certificate cannot be updated in place and must be uninstalled before installing the first APK signed with this key. Versions older than v0.1.99 are outside the supported migration scope. Compatibility with v0.1.99 is not established unless its installed APK has this exact certificate; if it does not, users must uninstall it before installing v0.1.100. Every later update must retain this exact key.

The proposed first clean-install build is version `0.1.100` (versionCode `100100`).
