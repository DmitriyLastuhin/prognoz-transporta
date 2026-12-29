import java.io.FileInputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.Properties

plugins {
    id("com.android.application")
}

val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) {
        FileInputStream(keystorePropertiesFile).use { load(it) }
    }
}

// Версия всегда привязана к дате сборки: и имя APK, и экран «О приложении»
// показывают актуальную дату. Номер пересборки растёт вместе с versionCode
// (1174 — versionCode исходного APK, поэтому 1184 = rebuild10).
val appVersionCode = 1357
val appVersionName = SimpleDateFormat("dd.MM.yyyy", Locale.US).format(Date()) +
        "-a11y-rebuild" + (appVersionCode - 1174) +
        (if (project.hasProperty("wamBeta")) "-beta" else "")

android {
    namespace = "com.noillicedert.bus_unofficial_client"
    compileSdk {
        version = release(37)
    }
    buildToolsVersion = "36.0.0"

    defaultConfig {
        applicationId = "com.noillicedert.bus_unofficial_client"
        minSdk = 29
        targetSdk = 37
        versionCode = appVersionCode
        versionName = appVersionName
        vectorDrawables.useSupportLibrary = true
    }

    signingConfigs {
        create("release") {
            if (keystorePropertiesFile.exists()) {
                storeFile = rootProject.file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            isShrinkResources = false
            signingConfig = if (keystorePropertiesFile.exists()) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        debug {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        viewBinding = true
    }

    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }

    packaging {
        // Сжимаем DEX внутри APK: при медленной раздаче важнее
        // размер загрузки, чем ускорение установки на несколько секунд.
        dex {
            useLegacyPackaging = true
        }
        resources {
            excludes += setOf(
                "META-INF/DEPENDENCIES",
                "META-INF/LICENSE",
                "META-INF/LICENSE.txt",
                "META-INF/NOTICE",
                "META-INF/NOTICE.txt"
            )
        }
    }
}

dependencies {
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.core)
    implementation(libs.androidx.fragment)
    implementation(libs.androidx.recyclerview)
    implementation(libs.androidx.swiperefreshlayout)
    implementation(libs.androidx.viewpager)
    implementation(libs.androidx.drawerlayout)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.preference)

    implementation(libs.material)
    implementation(libs.play.services.location)

    implementation(libs.rxjava)
    implementation(libs.rxandroid)

    implementation(libs.okhttp)

    implementation(libs.osmdroid)
    implementation(libs.osmbonuspack)
    // osmbonuspack тянет старые версии с известными уязвимостями (OSV):
    // поднимаем их явно до исправленных.
    implementation(libs.gson)
    implementation(libs.commons.lang3)

    implementation(libs.kotlin.stdlib)
    // Anko Р±РѕР»СЊС€Рµ РЅРµ РїСѓР±Р»РёРєСѓРµС‚СЃСЏ: РёСЃРїРѕР»СЊР·СѓРµС‚СЃСЏ Р»РѕРєР°Р»СЊРЅР°СЏ Р·Р°РјРµРЅР° org.jetbrains.anko.AsyncKt

    testImplementation(libs.junit)
}

// Release-сборка автоматически выкладывает APK в корень проекта
// под именем «prognoz-transporta-<versionName>.apk» (versionName берётся из
// defaultConfig этого файла, поэтому имя меняется вместе с версией).
val apkExportName = "prognoz-transporta-${android.defaultConfig.versionName}.apk"

val exportReleaseApk = tasks.register("exportReleaseApk") {
    group = "build"
    description = "Копирует release-APK в корень проекта как $apkExportName"
    dependsOn("assembleRelease")
    doLast {
        val apkDir = layout.buildDirectory.dir("outputs/apk/release").get().asFile
        val apk = apkDir.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".apk") && !it.name.contains("unsigned") }
            ?.maxByOrNull { it.lastModified() }
            ?: throw GradleException("release-APK не найден в $apkDir")
        val dest = rootProject.projectDir.parentFile.resolve(apkExportName)
        apk.copyTo(dest, overwrite = true)
        println("APK выложен: ${dest.absolutePath}")
    }
}

afterEvaluate {
    tasks.named("assembleRelease") {
        finalizedBy(exportReleaseApk)
    }
}
