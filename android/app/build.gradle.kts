import java.util.Properties

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.compose.compiler)
}

// Firebase(시장 환율·목표 환율 푸시): Firebase 콘솔에서 받은 app/google-services.json이 있을 때만 켠다.
// 없으면 고시 환율·기기 안 알림만으로 동작한다. (공개 저장소라 이 파일은 커밋하지 않음)
if (file("google-services.json").exists()) {
  apply(plugin = "com.google.gms.google-services")
}

// 웹 자산을 iOS와 함께 쓰는 앱이면: val webAssets = rootProject.file("<iOS 폴더>/Resources/…") 를 두고 아래 sourceSets에 assets.srcDir(webAssets)

// AdMob: 개발 빌드는 Google 공식 테스트 ID. 출시 빌드는 admob.properties(이 폴더, 커밋 안 함 — 오픈견적과 같은 방식)에
//   ADMOB_APP_ID=ca-app-pub-…~…, ADMOB_BANNER_ID=ca-app-pub-…/… 를 넣어야 만들어진다.
val admobProps = Properties().apply {
  val f = rootProject.file("admob.properties")
  if (f.exists()) f.inputStream().use { load(it) }
}
val testAdmobAppId = "ca-app-pub-3940256099942544~3347511713"
val testAdmobBannerId = "ca-app-pub-3940256099942544/9214589741"
val releaseAdmobAppId = (admobProps.getProperty("ADMOB_APP_ID") ?: findProperty("ADMOB_APP_ID") as String?)?.trim().orEmpty()
val releaseAdmobBannerId = (admobProps.getProperty("ADMOB_BANNER_ID") ?: findProperty("ADMOB_BANNER_ID") as String?)?.trim().orEmpty()

// 출시 서명: keystore.properties(커밋하지 않음)가 있으면 그 업로드 키로 서명한다.
// Play 앱 서명을 쓰므로 이 키는 '업로드 키'다. 잃어버리면 Play Console에서 재설정할 수 있지만 꼭 백업한다.
val keystoreProps = Properties().apply {
  val f = rootProject.file("keystore.properties")
  if (f.exists()) f.inputStream().use { load(it) }
}

android {
  namespace = "com.greego86.exchangealert"
  compileSdk = 36
  defaultConfig {
    applicationId = "com.greego86.exchangealert"
    minSdk = 26
    targetSdk = 36
    versionCode = 1
    versionName = "1.0.0"
    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  signingConfigs {
    if (keystoreProps.getProperty("storeFile") != null) {
      create("upload") {
        storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
        storePassword = keystoreProps.getProperty("storePassword")
        keyAlias = keystoreProps.getProperty("keyAlias")
        keyPassword = keystoreProps.getProperty("keyPassword")
      }
    }
  }



  buildTypes {
    debug {
      manifestPlaceholders["admobAppId"] = testAdmobAppId
      buildConfigField("String", "ADMOB_BANNER_ID", "\"$testAdmobBannerId\"")
    }
    release {
      manifestPlaceholders["admobAppId"] = releaseAdmobAppId.ifEmpty { testAdmobAppId }
      buildConfigField("String", "ADMOB_BANNER_ID", "\"${releaseAdmobBannerId.ifEmpty { testAdmobBannerId }}\"")
      isMinifyEnabled = false
      signingConfigs.findByName("upload")?.let { signingConfig = it }
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }
  buildFeatures {
    compose = true
    buildConfig = true
  }

  packaging {
    resources {
      excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
  }
}

kotlin {
  jvmToolchain(17)
}

dependencies {
  val composeBom = platform(libs.androidx.compose.bom)
  implementation(composeBom)

  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.activity.compose)
  implementation(libs.play.review)
  implementation(libs.android.billing)
  implementation(libs.play.services.ads)

  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.material.icons)
  // 광고 SDK가 끌어오는 옛 Fragment(1.1)를 올린다: 1.3 미만이면 파일 선택(ActivityResult)이 잘못 동작할 수 있음
  implementation(libs.androidx.fragment)
  implementation(platform(libs.firebase.bom))
  implementation(libs.firebase.firestore)
  implementation(libs.firebase.auth)
  implementation(libs.firebase.messaging)
  implementation(libs.kotlinx.coroutines.play)
  implementation(libs.androidx.work)
  testImplementation(libs.junit)
  testImplementation("org.json:json:20250517") // 단위 시험에서 안드로이드 org.json 대신 실제 구현
  debugImplementation(libs.androidx.compose.ui.tooling)
}

// 출시 빌드에 테스트 광고 ID가 들어가지 않게 막는다
val hasReleaseAdmobIds = releaseAdmobAppId.isNotEmpty() && releaseAdmobBannerId.isNotEmpty()
tasks.matching { it.name == "bundleRelease" || it.name == "assembleRelease" }.configureEach {
  val ok = hasReleaseAdmobIds // 설정 캐시와 맞도록 값만 넘긴다
  doFirst {
    check(ok) {
      "출시 빌드에는 실제 AdMob ID가 필요합니다: admob.properties에 ADMOB_APP_ID, ADMOB_BANNER_ID를 넣어 주세요."
    }
  }
}
