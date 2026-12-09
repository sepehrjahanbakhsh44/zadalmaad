# Android signing key — ZadAlMaad

## Canonical local path

Keep the original Android signing file at:

`signing/zad-al-maad-debug.keystore` (relative to the repository root).

The build workflow uses the same project-relative path through the `ANDROID_KEYSTORE_PATH` environment variable. For compatibility with the original GitHub Actions cache, CI restores the legacy cached copy from `~/.android/zad-al-maad-debug.keystore` and copies it to this canonical project path before building.

## Important security rules

- This is the original v0.1.52 signing identity. Do not generate a replacement key.
- Never commit, upload as a normal repository file, or publish the keystore. The `signing/*.keystore` pattern is ignored by Git.
- Keep a secure backup outside the repository (for example, encrypted offline storage).
- The keystore password and alias are build configuration, not substitutes for the keystore file.
- GitHub Actions should receive the key only through its encrypted cache or a protected Actions secret. Do not put the key or its Base64 contents in source code, issues, pull-request comments, or logs.

## Recovery and verification

The original file is expected to contain alias `zadalmaad`. Verify it locally with:

```bash
keytool -list -keystore signing/zad-al-maad-debug.keystore -alias zadalmaad
```

The current CI recovery workflow is designed to produce an encrypted, short-lived recovery artifact when its required recovery secret is configured. Do not upload or publish a plaintext keystore artifact.
