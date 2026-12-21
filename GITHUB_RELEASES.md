# Publishing BR@VO Updates via GitHub Releases

Students install BR@VO once from the signed APK you share on Telegram. After that, BR@VO automatically checks this repository's **latest public release** in the background (at most once every 12 hours on app start, plus anytime via **Check for Updates** in Settings or the Home menu).

**Repository:** `https://github.com/hundesatesfa-debug/BR-VO`

---

## 1. Important: Keep Your Signing Key Permanent

Android will **only** install an in-app update over an existing BR@VO installation if the new APK:
1. Keeps the exact same `applicationId`: `com.aistudio.grade12exam.zqmrxk`
2. Has a strictly higher `versionCode` than the installed version
3. Is signed with the **exact same keystore** (`my-upload-key.jks`, alias `upload`)

> Back up `my-upload-key.jks` and its passwords safely offline. Never commit your `.jks` file or passwords to GitHub.

---

## 2. Building the First Distributable APK (for Telegram)

Currently in `app/build.gradle.kts`:
- `versionCode = 1`
- `versionName = "1.0"`

Build the signed release APK locally using your upload keystore:

```bash
export KEYSTORE_PATH="/path/to/my-upload-key.jks"
export STORE_PASSWORD="your-store-password"
export KEY_PASSWORD="your-key-password"

./gradlew :app:assembleRelease
```

The signed APK will be generated at:
```text
app/build/outputs/apk/release/app-release.apk
```

Rename a copy to include the version and build code:
```text
BRVO-v1.0-vc1.apk
```

Share `BRVO-v1.0-vc1.apk` with students through Telegram for their first installation.

*(Optional but recommended)* Also publish `v1.0` on GitHub Releases so existing users see `"You are using the latest version of BR@VO."` instead of a 404.

---

## 3. Publishing Future Updates on GitHub Releases

Every time you release an update:

### Step A — Bump Version in `app/build.gradle.kts`
Increment `versionCode` by at least 1, and update `versionName`:

```kotlin
defaultConfig {
    applicationId = "com.aistudio.grade12exam.zqmrxk" // NEVER change
    versionCode = 2                                   // Must strictly increase (1 -> 2 -> 3...)
    versionName = "1.1"
}
```

### Step B — Build the Signed Release APK
Use the **same** keystore as Step 2:

```bash
./gradlew :app:assembleRelease
```

Rename the APK using the recommended naming convention:
```text
BRVO-v<versionName>-vc<versionCode>.apk
```
Example:
```text
BRVO-v1.1-vc2.apk
```

### Step C — (Recommended) Generate SHA-256 & `update-manifest.json`
Compute the SHA-256 hash of your APK:

```bash
sha256sum BRVO-v1.1-vc2.apk
```

Create `update-manifest.json`:
```json
{
  "versionCode": 2,
  "versionName": "1.1",
  "apkName": "BRVO-v1.1-vc2.apk",
  "sha256": "<64-character-lowercase-hex-sha256>",
  "releaseNotes": "Faster exam loading\nFixed physics diagram rendering\nImproved offline review"
}
```

*(Note: `update-manifest.json` is optional if your APK filename already contains `vc<N>` or your release body contains `versionCode: <N>`, because BR@VO also reads GitHub's built-in SHA-256 asset digest when available. Uploading `update-manifest.json` is recommended because it provides authoritative version metadata and checksum verification.)*

### Step D — Create a Public GitHub Release
1. Open: `https://github.com/hundesatesfa-debug/BR-VO/releases/new`
2. **Tag:** `v1.1` (must match `versionName`)
3. **Title:** `BR@VO v1.1`
4. **Description (release notes):** Write student-friendly notes, and include the fallback metadata line:
   ```text
   - Faster exam loading
   - Fixed physics diagram rendering
   - Improved offline review

   versionCode: 2
   ```
   *(BR@VO automatically hides the `versionCode: 2` line from the notes shown to students.)*
5. **Attach Assets:**
   - `BRVO-v1.1-vc2.apk` (required)
   - `update-manifest.json` (recommended)
6. **Important checkboxes:**
   - Leave **"Set as a pre-release"** **UNCHECKED**.
   - Click **"Publish release"** (do NOT save as Draft).

---

## 4. How BR@VO Validates Updates

Before downloading and installing, BR@VO automatically checks:
- Only non-draft, non-prerelease releases from `hundesatesfa-debug/BR-VO`
- HTTPS-only GitHub domains (including across redirects)
- Valid `versionCode` strictly higher than the installed build
- Exact APK file size cap and ZIP header check
- SHA-256 checksum (from `update-manifest.json` or GitHub asset digest)
- Package name matches `com.aistudio.grade12exam.zqmrxk`
- APK internal `versionCode` matches release metadata and is strictly newer
- APK signing certificate SHA-256 matches the installed app's signing certificate

When students are taking an active exam, update prompts are postponed automatically until the exam ends.
