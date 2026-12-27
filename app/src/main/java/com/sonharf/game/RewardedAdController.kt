package com.sonharf.game

import android.app.Activity
import android.content.Context
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.gms.ads.rewarded.ServerSideVerificationOptions

/** A late SDK result must not revive a load invalidated by consent, PRO or screen disposal. */
internal class RewardAdLoadEpoch {
    private var generation = 0L
    fun begin(): Long = ++generation
    fun invalidate() { generation++ }
    fun isCurrent(request: Long): Boolean = request == generation
}

/** Optional rewarded ads. The thin non-game banner is handled separately by the app shell. */
class RewardedAdController(private val context: Context) {
    private var rewardedAd: RewardedAd? = null
    private var loading = false
    private val loadEpoch = RewardAdLoadEpoch()
    var ready: Boolean = false
        private set

    fun load(onState: (() -> Unit)? = null) {
        if (!AdPrivacyManager.adsAllowed) {
            clear()
            onState?.invoke()
            return
        }
        if (loading || rewardedAd != null) {
            onState?.invoke()
            return
        }
        loading = true
        val request = loadEpoch.begin()
        RewardedAd.load(
            context.applicationContext,
            BuildConfig.ADMOB_REWARDED_AD_UNIT_ID,
            AdRequest.Builder().build(),
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    if (!loadEpoch.isCurrent(request)) return
                    if (!AdPrivacyManager.adsAllowed) { clear(); onState?.invoke(); return }
                    rewardedAd = ad
                    loading = false
                    ready = true
                    onState?.invoke()
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    if (!loadEpoch.isCurrent(request)) return
                    rewardedAd = null
                    loading = false
                    ready = false
                    onState?.invoke()
                }
            },
        )
    }

    fun clear() {
        loadEpoch.invalidate()
        rewardedAd = null
        loading = false
        ready = false
    }

    fun show(
        activity: Activity,
        onEarned: (String) -> Unit,
        onUnavailable: () -> Unit,
        onClosed: (() -> Unit)? = null,
        verificationUserId: String? = null,
        verificationData: String? = null,
    ) {
        if (!AdPrivacyManager.adsAllowed || activity.isFinishing || activity.isDestroyed ||
            verificationUserId.isNullOrBlank() || verificationData.isNullOrBlank()) {
            onUnavailable()
            return
        }
        val ad = rewardedAd
        if (ad == null) {
            onUnavailable()
            return
        }
        rewardedAd = null
        ready = false
        ad.setServerSideVerificationOptions(ServerSideVerificationOptions.Builder()
            .setUserId(verificationUserId).setCustomData(verificationData).build())
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                onClosed?.invoke()
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                onUnavailable()
                onClosed?.invoke()
                load()
            }
        }
        // SDK callbacks are not trusted as a reward grant; the caller must still claim
        // the verified server intent. Suppress duplicate callbacks for the same video.
        var delivered = false
        ad.show(activity) {
            if (!delivered) {
                delivered = true
                onEarned(verificationData)
            }
        }
    }
}
