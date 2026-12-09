# Android signing key — ZadAlMaad

Canonical repository-relative location for the original Android signing file:

`signing/zad-al-maad-debug.keystore`

Keep this file locally at that path for development builds. The CI workflow on the active v0.2.8 development branch restores the original key from its protected legacy cache path (`~/.android/zad-al-maad-debug.keystore`) and copies it to the canonical project path before signing.

Security:
- This is the original v0.1.52 signing identity; never generate a replacement key for updates.
- Never commit or publish the keystore. Git ignores `signing/*.keystore`.
- Keep an encrypted offline backup.
- The password and alias are not a replacement for the keystore file.
- CI may receive the file only through GitHub's protected cache or encrypted Actions secrets. Never put the file or Base64 contents in source, issues, pull requests, or logs.

Verify locally:
```bash
keytool -list -keystore signing/zad-al-maad-debug.keystore -alias zadalmaad
```
