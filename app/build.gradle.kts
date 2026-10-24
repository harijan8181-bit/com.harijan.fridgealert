import java.util.Properties

// AdMob ID. 디버그 빌드는 항상 구글 테스트 ID (테스트 중 실제 광고를 누르면 계정이 정지될 수 있음),
// 출시 빌드는 실제 ID. 냉장고 알리미용 앱·배너 단위를 AdMob에서 만든 뒤 아래 두 줄에 넣을 것.
val admobTestAppId = "ca-app-pub-3940256099942544~3347511713"
val admobTestBannerId = "ca-app-pub-3940256099942544/9214589741"
val admobReleaseAppId = ""      // 예: ca-app-pub-7221134732423996~xxxxxxxxxx
val admobReleaseBannerId = ""   // 예: ca-app-pub-7221134732423996/xxxxxxxxxx

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    id("com.google.devtools.ksp")
}

android {
    namespace = "com.yeoncompany.fridgealert"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.yeoncompany.fridgealert"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.1"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // 식품안전나라 API 키는 git에 올라가지 않는 local.properties 에 FOOD_API_KEY=... 로 넣는다
        val localProps = Properties().apply {
            rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
        }
        buildConfigField("String", "FOOD_API_KEY", "\"${localProps.getProperty("FOOD_API_KEY", "")}\"")
    }

    buildTypes {
        debug {
            manifestPlaceholders["admobAppId"] = admobTestAppId
            buildConfigField("String", "BANNER_AD_UNIT_ID", "\"$admobTestBannerId\"")
        }
        release {
            // 실제 ID를 넣기 전까지는 테스트 ID로 빌드된다 (Play 업로드용 bundleRelease는 아래 검사에서 막음)
            manifestPlaceholders["admobAppId"] = admobReleaseAppId.ifBlank { admobTestAppId }
            buildConfigField("String", "BANNER_AD_UNIT_ID", "\"${admobReleaseBannerId.ifBlank { admobTestBannerId }}\"")
            // 코드 축소·난독화 + 안 쓰는 리소스 제거. 추가 규칙은 src/main/keepRules/rules.keep
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    // DB 마이그레이션 테스트가 app/schemas 의 구조 기록을 읽을 수 있게
    sourceSets.getByName("androidTest") {
        assets.srcDir("$projectDir/schemas")
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

// Room DB 구조 기록 (app/schemas/*.json, 버전 관리에 포함할 것)
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    // Jetpack Compose & Material 3
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation("androidx.compose.material:material-icons-extended:1.7.5")
    implementation(libs.androidx.activity.compose)
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")

    // Google AdMob
    implementation("com.google.android.gms:play-services-ads:23.3.0")
    // 광고 개인정보 동의 (유럽 등 GDPR 지역)
    implementation("com.google.android.ump:user-messaging-platform:3.1.0")

    // ML Kit 온디바이스 한국어 OCR (오프라인/비용 0원)
    implementation("com.google.mlkit:text-recognition-korean:16.0.1")

    // 바코드 스캐너 (구글 Play 서비스 제공 화면 — 카메라 권한 불필요)
    implementation("com.google.android.gms:play-services-code-scanner:16.1.0")

    // Room DB
    val roomVersion = "2.8.5"
    implementation("androidx.room:room-runtime:$roomVersion")
    implementation("androidx.room:room-ktx:$roomVersion")
    ksp("androidx.room:room-compiler:$roomVersion")
    // room-testing이 요구하는 직렬화 버전으로 맞춤 (앱은 1.7.3이 잡혀 마이그레이션 테스트가 실행 중 깨졌음)
    implementation(platform("org.jetbrains.kotlinx:kotlinx-serialization-bom:1.8.1"))

    // WorkManager (백그라운드 스케줄러)
    implementation("androidx.work:work-runtime-ktx:2.9.1")

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    testImplementation(libs.junit)
    testImplementation("org.json:json:20240303") // 단위 테스트에서 실제 JSON 파서 사용
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation("androidx.room:room-testing:$roomVersion")
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}

// Play에 올릴 AAB(bundleRelease)를 테스트 광고 ID로 만들지 않도록 막는다
val releaseAdIdsReady = admobReleaseAppId.isNotBlank() && admobReleaseBannerId.isNotBlank()
tasks.configureEach {
    if (name == "bundleRelease") {
        doFirst {
            check(releaseAdIdsReady) { "app/build.gradle.kts 맨 위 admobReleaseAppId / admobReleaseBannerId 에 실제 AdMob ID를 넣어 주세요." }
        }
    }
}
