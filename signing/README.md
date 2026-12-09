# Permanent Android signing key location

The original ZadAlMaad signing file belongs here:

`signing/zad-al-maad-debug.keystore`

This file is deliberately excluded from Git. Do not add the keystore to the repository.

**For every future release, read [../SIGNING_KEY.md](../SIGNING_KEY.md) first.** It documents the single canonical path, the protected CI cache location, verification command, and recovery/security rules.

Never generate a replacement key. If the original key is unavailable, stop the build and recover the original from its protected backup/cache.
