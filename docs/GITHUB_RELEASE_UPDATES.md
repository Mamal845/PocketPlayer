# GitHub Release Updates

PocketPlayer release APKs are published by GitHub Actions from tags matching `v<versionName>-<versionCode>`.

## Required GitHub Secrets

Configure these repository secrets:

- `RELEASE_KEYSTORE_BASE64`: base64-encoded release keystore.
- `RELEASE_STORE_PASSWORD`: keystore password.
- `RELEASE_KEY_ALIAS`: signing key alias.
- `RELEASE_KEY_PASSWORD`: signing key password.

The keystore and passwords stay in GitHub Secrets. They must not be committed to the repository.

## Publish a release

Push a tag whose version code is greater than every existing release tag:

```bash
git tag v1.1-2 && git push origin v1.1-2
```

A separate release workflow listens for successful tag-triggered debug workflow runs. It checks the tag and existing releases, then builds and signs from trusted `main` code before uploading `pocketplayer.apk` and `update.json`. Tag-controlled code never receives signing secrets. Debug APK builds continue to run on pushes to `main` or `master`.
