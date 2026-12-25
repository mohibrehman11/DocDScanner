# Privacy Policy — DocID Scanner

**Effective Date:** December 24, 2026  
**Application Package:** `app.docscanner.idcard.ocr`

DocID Scanner ("the App") is designed with a strict **offline-first, privacy-first** architecture.

## 1. Local Document & ID Card Processing
- All document scans, ID card captures, image enhancements, e-signatures, OCR text extraction (powered by on-device Google ML Kit), and PDF exports happen **100% locally on your device**.
- We **do not** require account creation or login, and we **do not** upload, transmit, or store your scanned documents, ID cards, or extracted OCR text on any external server.
- Sensitive local scan folders and databases are explicitly excluded from Android unencrypted cloud backups (`backup_rules.xml` and `data_extraction_rules.xml`).

## 2. Permissions Used
- **No Camera or Broad Storage Permissions Required:** Scanning uses Google Play Services ML Kit Document Scanner, and importing/saving uses Android's built-in Photo Picker and Storage Access Framework (SAF).
- **Internet & Network State:** Used exclusively for displaying advertisements (Google AdMob), gathering ad privacy consent (Google UMP), and Play Store review/share links.
- **Advertising ID (`AD_ID`):** Used by Google AdMob in accordance with your regional consent settings (GDPR/CCPA).

## 3. Advertising, Diagnostics & Consent (Google AdMob, UMP & Firebase)
- The App displays ads via **Google AdMob** to keep all core scanning, ID card, OCR, and PDF tools free with zero forced watermarks.
- Users in applicable regions (EEA, UK, and certain US states) are shown Google's User Messaging Platform (UMP) consent dialog and can update their ad privacy choices at any time in **Settings → Manage Ad Privacy Choices**.
- The App uses **Firebase Crashlytics** and **Firebase Analytics** solely for crash diagnostics and aggregate app stability metrics. No scanned documents, ID cards, or OCR text are ever included in crash logs or analytics events.
- Google's privacy policy for advertising and Firebase is available at: https://policies.google.com/technologies/ads

## 4. Data Deletion
- Because all scans live strictly on your device, deleting a document inside the App immediately removes its local image files, thumbnails, and OCR index. Uninstalling the App removes all remaining local data.

## 5. Contact
If you have any questions about this Privacy Policy, please contact the developer via the support email listed on the Google Play Store listing for `app.docscanner.idcard.ocr`.
