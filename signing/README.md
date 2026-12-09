# Permanent Android signing key

The permanent key for builds from v0.1.99 onward is the exact keystore verified by SHA-256 certificate fingerprint:

`9D:03:A9:13:91:53:86:35:75:04:8D:1A:9E:C3:3E:F4:67:0E:58:3B:39:6C:44:74:80:29:FE:B1:08:7C:C4:CC`

The private keystore is deliberately excluded from Git. Store its Base64 value and credentials only in GitHub Actions repository secrets. See [../SIGNING_KEY.md](../SIGNING_KEY.md) for the required secret names, recovery procedure, and the important v0.1.52 compatibility limitation.

Never generate a replacement key. The workflow verifies the certificate fingerprint and fails closed if the expected key is unavailable or incorrect.
