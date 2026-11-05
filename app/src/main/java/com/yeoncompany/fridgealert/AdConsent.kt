package com.yeoncompany.fridgealert

import android.app.Activity
import android.util.Log
import com.google.android.gms.ads.MobileAds
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import java.util.concurrent.atomic.AtomicBoolean

// 광고 동의(UMP). 유럽 등 동의가 필요한 지역에서만 동의 창이 뜨고, 한국 사용자에겐 아무것도 뜨지 않는다.
// 동의 창 문구는 AdMob 콘솔 > 개인정보 보호 및 메시지에서 만든다.
object AdConsent {
    private const val TAG = "AdConsent"
    private val adsInitialized = AtomicBoolean(false)

    // onReady(canRequestAds, privacyOptionsRequired)
    fun gather(activity: Activity, onReady: (Boolean, Boolean) -> Unit) {
        val info = UserMessagingPlatform.getConsentInformation(activity)
        val params = ConsentRequestParameters.Builder().build()

        fun finish() {
            val required = info.privacyOptionsRequirementStatus ==
                    ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
            if (info.canRequestAds()) initAds(activity)
            onReady(info.canRequestAds(), required)
        }

        info.requestConsentInfoUpdate(
            activity, params,
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { error ->
                    error?.let { Log.w(TAG, t("동의 창 오류: %1\$s", it.message)) }
                    finish()
                }
            },
            { error ->
                // 네트워크 오류 등: 이전 동의 상태 기준으로 진행
                Log.w(TAG, t("동의 정보 갱신 실패: %1\$s", error.message))
                finish()
            }
        )
        // Google 권장 순서: 갱신을 '요청한 뒤'에 확인해야 지난 실행의 동의 상태가 읽힌다.
        // 이미 동의를 받았다면 서버 응답을 기다리지 않고 바로 광고를 시작한다 (중복 시작은 막혀 있음)
        if (info.canRequestAds()) initAds(activity)
    }

    fun showPrivacyOptions(activity: Activity, onDone: () -> Unit) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { onDone() }
    }

    private fun initAds(activity: Activity) {
        if (adsInitialized.getAndSet(true)) return
        MobileAds.initialize(activity.applicationContext) {}
    }
}
