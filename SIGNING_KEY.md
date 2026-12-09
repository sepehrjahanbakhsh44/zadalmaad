# Android APK signing — ZadAlMaad

## Permanent signing identity for future builds

Starting with the validated v0.1.99 build, the permanent signing identity for future APKs is the keystore whose certificate SHA-256 fingerprint is:

`9D:03:A9:13:91:53:86:35:75:04:8D:1A:9E:C3:3E:F4:67:0E:58:3B:39:6C:44:74:80:29:FE:B1:08:7C:C4:CC`

- Keystore filename: `zad-al-maad-debug.keystore`
- CI restore path: `~/.android/zad-al-maad-debug.keystore`
- Alias: `zadalmaad`
- Keystore password used by the validated v0.1.99 run: `android`

The v0.1.99 certificate was verified from the APK artifact and from the successful Actions run. Do not assume it is the same key as v0.1.52: v0.1.52 has a different certificate fingerprint (`12:F7:83:27...`). Consequently, this v0.1.99 key guarantees update compatibility only for installations signed with this same certificate (including v0.1.99 and later builds); it does not by itself enable an in-place update over v0.1.52.

## GitHub Actions secrets (required before a build)

Store the following as repository Actions secrets. Never commit the keystore or its Base64 data.

| Secret name | Value |
|---|---|
| `ANDROID_SIGNING_KEY_BASE64` | Base64 encoding of the exact v0.1.99 keystore file |
| `ANDROID_KEYSTORE_PASSWORD` | Keystore password |
| `ANDROID_KEY_ALIAS` | `zadalmaad` |
| `ANDROID_KEY_PASSWORD` | Private-key entry password |

The workflow decodes the key into the runner's home directory, checks the certificate fingerprint against the pinned v0.1.99 SHA-256 value, and stops if the secret is missing or the fingerprint differs. Gradle signs the debug APK explicitly with that key. There is no fallback to Android's generated debug key and no key-generation step.

To create the Base64 value locally without exposing the key in the repository:

```bash
base64 -w 0 signing/zad-al-maad-debug.keystore
```

Add the output directly as the value of the `ANDROID_SIGNING_KEY_BASE64` Actions secret. Do not paste it into a source file, workflow log, issue, or pull request.

## Key recovery and backup

Keep at least one encrypted offline backup of the exact v0.1.99 keystore. A certificate fingerprint is public identification data; it cannot recreate the private key. If the original keystore is unavailable, stop the build and recover it from a trusted backup. Never generate a replacement silently.

## Legacy v0.1.52 installations

The v0.1.52 APK was signed with a different certificate. The original v0.1.52 private keystore must be recovered separately if seamless upgrades from that release are required. Do not overwrite or relabel the v0.1.99 key as the v0.1.52 key.
