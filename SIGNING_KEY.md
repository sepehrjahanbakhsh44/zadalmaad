# Android APK signing — ZadAlMaad

## Permanent signing identity

All builds from the first clean-install release onward must use the same private keystore provisioned through GitHub Actions secrets.

- Keystore filename: `zad-al-maad-release-signing.jks`
- Alias: `zadalmaad-release`
- SHA-256 certificate fingerprint:

`30:F1:95:82:F0:20:92:FE:88:A5:14:E1:ED:88:D5:1C:30:7A:C8:04:B8:6A:03:D6:8D:3A:EF:B4:1A:BC:AF:E9`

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

This new key is intentionally a new signing identity. It does not match the certificates used by v0.1.52 or v0.1.99. Users on those versions must uninstall the old app and install the first APK signed with this new key. Every later update must retain this exact key.

The proposed first clean-install build is version `0.1.100` (versionCode `100100`).
