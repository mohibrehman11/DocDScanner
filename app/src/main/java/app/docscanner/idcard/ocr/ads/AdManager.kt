package app.docscanner.idcard.ocr.ads

import android.app.Activity
import android.content.Context
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Policy-safe AdMob manager enforcing post-action interstitial cooldowns,
 * session caps, and opt-in rewarded ads.
 */
@Singleton
class AdManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val consentManager: ConsentManager
) {
    private val isMobileAdsInitialized = AtomicBoolean(false)
    private var interstitialAd: InterstitialAd? = null
    private var isLoadingInterstitial = false

    private var rewardedAd: RewardedAd? = null
    private var isLoadingRewarded = false

    private var lastInterstitialShownMillis: Long = 0L
    private var interstitialsShownInSession: Int = 0

    fun initializeIfConsented() {
        if (!consentManager.canRequestAds.value) return
        if (isMobileAdsInitialized.getAndSet(true)) return

        MobileAds.initialize(context) {
            preloadInterstitial()
            preloadRewarded()
        }
    }

    fun preloadInterstitial() {
        if (!consentManager.canRequestAds.value || isLoadingInterstitial || interstitialAd != null) return
        isLoadingInterstitial = true

        InterstitialAd.load(
            context,
            AdConfig.interstitialUnitId,
            AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    interstitialAd = ad
                    isLoadingInterstitial = false
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    interstitialAd = null
                    isLoadingInterstitial = false
                }
            }
        )
    }

    fun preloadRewarded() {
        if (!consentManager.canRequestAds.value || isLoadingRewarded || rewardedAd != null) return
        isLoadingRewarded = true

        RewardedAd.load(
            context,
            AdConfig.rewardedUnitId,
            AdRequest.Builder().build(),
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    rewardedAd = ad
                    isLoadingRewarded = false
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    rewardedAd = null
                    isLoadingRewarded = false
                }
            }
        )
    }

    /**
     * Shows a frequency-capped interstitial ONLY at natural post-task breakpoints
     * (e.g., right after exporting a PDF). Never blocks the user if unavailable.
     */
    fun maybeShowPostActionInterstitial(
        activity: Activity,
        isAdFreeActive: Boolean,
        onComplete: () -> Unit
    ) {
        val now = System.currentTimeMillis()
        val ad = interstitialAd
        val withinCooldown = (now - lastInterstitialShownMillis) < AdConfig.INTERSTITIAL_COOLDOWN_MS
        val reachedCap = interstitialsShownInSession >= AdConfig.MAX_INTERSTITIALS_PER_SESSION

        if (isAdFreeActive || !consentManager.canRequestAds.value || ad == null || withinCooldown || reachedCap) {
            preloadInterstitial()
            onComplete()
            return
        }

        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                interstitialAd = null
                preloadInterstitial()
                onComplete()
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                interstitialAd = null
                preloadInterstitial()
                onComplete()
            }
        }

        lastInterstitialShownMillis = now
        interstitialsShownInSession++
        ad.show(activity)
    }

    fun showRewardedAd(
        activity: Activity,
        onRewardEarned: () -> Unit,
        onUnavailable: () -> Unit
    ) {
        val ad = rewardedAd
        if (!consentManager.canRequestAds.value || ad == null) {
            preloadRewarded()
            onUnavailable()
            return
        }

        var earned = false
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                rewardedAd = null
                preloadRewarded()
                if (earned) onRewardEarned()
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                rewardedAd = null
                preloadRewarded()
                onUnavailable()
            }
        }

        ad.show(activity) {
            earned = true
        }
    }
}
