plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// 릴리스 서명: CI(GitHub Actions)가 secret 에서 풀어 놓은 키스토어 경로를
// SIGNING_KEY_FILE 로 넘겨 주면 그 열쇠로 서명하고, 없으면 debug 열쇠로 서명합니다.
val signingKeyFile: File? = System.getenv("SIGNING_KEY_FILE")
    ?.let { File(it) }
    ?.takeIf { it.isFile }
val hasSigningKey = signingKeyFile != null

android {
    namespace = "com.jinisoft.jinibasket"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.jinisoft.jinibasket"
        minSdk = 26
        targetSdk = 34
        versionCode = 5
        versionName = "1.2.0"
    }

    signingConfigs {
        if (hasSigningKey) {
            create("release") {
                storeFile = signingKeyFile
                storePassword = System.getenv("SIGNING_STORE_PASS")
                keyAlias = System.getenv("SIGNING_ALIAS")
                keyPassword = System.getenv("SIGNING_KEY_PASS")
                storeType = if (signingKeyFile!!.name.endsWith(".jks")) "JKS" else "PKCS12"
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = if (hasSigningKey) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
        }
    }

    buildFeatures {
        compose = true
    }

    composeOptions {
        // Kotlin 1.9.24 와 짝이 맞는 Compose 컴파일러
        kotlinCompilerExtensionVersion = "1.5.14"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all { test ->
                // 로보렉트릭 캐시를 build 폴더 안에 둡니다(홈 디렉터리가 없는 빌드 환경 대비).
                val roboHome = layout.buildDirectory.dir("robo-home").get().asFile.apply { mkdirs() }
                test.systemProperty("user.home", roboHome.absolutePath)
                test.systemProperty("java.io.tmpdir", roboHome.absolutePath)
                // 스레드를 적게 쓸 수 있는 환경(작은 CI 러너·컨테이너)에서도 테스트 JVM 이 뜨도록
                // GC/JIT 스레드 수를 줄입니다(테스트 결과에는 영향이 없습니다).
                test.jvmArgs("-XX:ActiveProcessorCount=1", "-Xss512k")
                // 화면 미리보기 테스트(로보렉트릭)는 오래 걸리고 로컬 확인용이므로
                // CI(GitHub Actions 는 CI=true)와 -PskipPreview 에서는 건너뜁니다.
                val skipPreview = project.hasProperty("skipPreview") ||
                    System.getenv("CI") == "true"
                if (skipPreview) {
                    test.filter { excludeTestsMatching("*ScreenRenderTest*") }
                }
            }
        }
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.2")

    implementation(platform("androidx.compose:compose-bom:2024.06.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")

    testImplementation("junit:junit:4.13.2")
    // 단위 테스트(JVM)에서도 org.json 을 실제로 쓰기 위해(안드로이드 런타임에는 기본 포함)
    testImplementation("org.json:json:20240303")

    // 화면을 실제로 그려 보는 검사(로보렉트릭) — 실기기 없이 배치를 눈으로 확인합니다.
    testImplementation("org.robolectric:robolectric:4.13")
    testImplementation("androidx.test.ext:junit:1.2.1")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
