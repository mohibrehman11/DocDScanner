package app.docscanner.idcard.ocr.ads

import app.docscanner.idcard.ocr.BuildConfig

/**
 * Centralized AdMob configuration.
 * Uses Google's official Test Ad Unit IDs in debug builds.
 * Replace the PROD_* IDs with your AdMob unit IDs before publishing to Google Play.
 */
object AdConfig {
    private const val TEST_BANNER_ID = "ca-app-pub-3940256099942544/9214589741"
    private const val TEST_INTERSTITIAL_ID = "ca-app-pub-3940256099942544/1033173712"
    private const val TEST_REWARDED_ID = "ca-app-pub-3940256099942544/5224354917"

    // TODO: Replace with your real AdMob Ad Unit IDs before Play Store release
    private const val PROD_BANNER_ID = TEST_BANNER_ID
    private const val PROD_INTERSTITIAL_ID = TEST_INTERSTITIAL_ID
    private const val PROD_REWARDED_ID = TEST_REWARDED_ID

    val bannerUnitId: String
        get() = if (BuildConfig.DEBUG) TEST_BANNER_ID else PROD_BANNER_ID

    val interstitialUnitId: String
        get() = if (BuildConfig.DEBUG) TEST_INTERSTITIAL_ID else PROD_INTERSTITIAL_ID

    val rewardedUnitId: String
        get() = if (BuildConfig.DEBUG) TEST_REWARDED_ID else PROD_REWARDED_ID

    /** Policy-safe cooldown between post-action interstitials (2.5 minutes). */
    const val INTERSTITIAL_COOLDOWN_MS: Long = 150_000L

    /** Cap interstitials per app session to protect retention & ratings. */
    const val MAX_INTERSTITIALS_PER_SESSION: Int = 6

    /** Reward duration when a user opts into watching a rewarded video ad (24 hours). */
    const val REWARDED_AD_FREE_DURATION_MS: Long = 24L * 60L * 60L * 1000L
}
