# DocID Scanner (`app.docscanner.idcard.ocr`)

Native Android Document, ID Card & Offline OCR Scanner built with **Kotlin, Jetpack Compose (Material 3), Clean Architecture + MVVM, Hilt, Room, DataStore, Google ML Kit, PdfBox-Android, AdMob & UMP**.

## Competitor Review Pain Points Solved
1. **Zero Forced Watermarks:** Clean PDFs by default (optional user-chosen security watermark like `FOR KYC ONLY`).
2. **100% Offline & Zero Login Wall:** All scans, OCR, and PDFs stay on-device; excluded from unencrypted cloud backups.
3. **True-Scale 1-Page ID Card Sheet:** Guided Front + Back capture stitched onto a single A4 page preserving exact ISO/IEC 7810 ID-1 card proportions (`1.586:1`) plus optional expiry tracking.
4. **Free On-Device OCR + Searchable Index:** ML Kit Text Recognition extracts editable text and indexes it in Room so searching any word finds the scan.
5. **Flexible Save-to-Device (SAF):** Export directly to Downloads, SD card, or any folder via Storage Access Framework without requesting `MANAGE_EXTERNAL_STORAGE`.
6. **Memory-Safe Batch Handling:** Subsampled `inSampleSize` decoding + disk thumbnails + `Dispatchers.IO` coroutines prevent OOM crashes on budget devices.
7. **Policy-Safe Ad Monetization:** Google UMP consent, safely padded Adaptive Banner, 2.5-min cooldown post-export Interstitial, and opt-in Rewarded Ad for a 24-hour Ad-Free Pass.

## Pre-Release Play Store Checklist
1. **Replace AdMob Test IDs:**
   - `app/src/main/AndroidManifest.xml` → replace `com.google.android.gms.ads.APPLICATION_ID` with your production AdMob App ID.
   - `app/src/main/java/app/docscanner/idcard/ocr/ads/AdConfig.kt` → replace `PROD_BANNER_ID`, `PROD_INTERSTITIAL_ID`, and `PROD_REWARDED_ID`.
2. **Update Store Links (`app/src/main/res/values/strings.xml`):**
   - `privacy_policy_url` → host `PRIVACY_POLICY.md` and paste your live HTTPS URL.
   - `developer_more_apps_query` → replace `pub:Wishpool` with your exact Google Play developer name.
3. **Release Signing:**
   - Add `key.properties` in the project root (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`).
4. **Play Console Data Safety:**
   - Declare **Device or other IDs (Advertising ID)** collected by Google AdMob SDK (encrypted in transit, used for Advertising/Marketing, optional via UMP consent).
   - Scanned documents & OCR text: **Not collected / processed on-device only**.
5. **Store Icon Asset:**
   - Ready-to-upload 512×512 PNG icon is located in `store_assets/play_store_icon_512.png`.
