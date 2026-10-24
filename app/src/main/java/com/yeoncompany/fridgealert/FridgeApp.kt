package com.yeoncompany.fridgealert

import android.app.Application

// 번역 표(assets/i18n)를 앱이 뜰 때 바로 쓸 수 있게 한다.
// 알림 버튼·위젯·매일 알림처럼 화면 없이 도는 부분도 이 다음에 실행된다.
class FridgeApp : Application() {
    override fun onCreate() {
        super.onCreate()
        I18n.init(this)
    }
}
