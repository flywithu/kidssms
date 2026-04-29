# GitHub Actions setup

## Workflows

- `android-ci.yml`
  - Runs on push / pull request / manual trigger
  - Builds `assembleDebug`
  - Uploads `app-debug.apk` as an artifact

- `android-release.yml`
  - Runs on tag push like `v1.0.0` or manual trigger
  - If signing secrets exist, builds signed `assembleRelease`
  - Otherwise falls back to `assembleDebug`
  - Publishes the APK to GitHub Releases

## Optional signing secrets

Add these repository secrets in GitHub if you want signed release APKs:

- `SIGNING_KEYSTORE_BASE64`
- `SIGNING_STORE_PASSWORD`
- `SIGNING_KEY_ALIAS`
- `SIGNING_KEY_PASSWORD`

### How to create `SIGNING_KEYSTORE_BASE64`

On Windows PowerShell:

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("C:\path\to\your-release-keystore.jks"))
```

Paste the output into the GitHub secret value.

## Release flow

### Automatic by tag push

```powershell
git tag v1.0.0
git push origin v1.0.0
```

### Manual workflow dispatch

Open GitHub Actions -> `Android Release` -> `Run workflow` and enter a tag like `v1.0.0`.

