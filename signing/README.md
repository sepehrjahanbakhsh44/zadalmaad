# Permanent Android release signing key

The permanent signing identity is the private JKS keystore described in [../SIGNING_KEY.md](../SIGNING_KEY.md).

The workflow reads the keystore only from the `ANDROID_SIGNING_KEY_BASE64` Actions secret, verifies the newly generated permanent SHA-256 certificate fingerprint documented in `SIGNING_KEY.md`, and signs the APK using the four repository secrets documented there.

Never commit the JKS file, its Base64 encoding, or passwords. Never replace the key after publishing the first APK with this identity. The first release using it requires users to uninstall older builds signed with other certificates.
