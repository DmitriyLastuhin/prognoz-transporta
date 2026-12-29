import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.Properties
import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.TaskAction

/**
 * Копирует собранный APK под стандартным именем и пишет SHA-256.
 * Отдельный тип задачи (без замыканий на скрипт) совместим с configuration cache.
 */
abstract class ExportApkTask : DefaultTask() {
    @get:InputDirectory
    abstract val apkDirectory: DirectoryProperty

    @get:Input
    abstract val exportDirectory: Property<String>

    @get:Input
    abstract val exportFileName: Property<String>

    @get:Input
    abstract val sumsFileName: Property<String>

    @TaskAction
    fun export() {
        val apkDir = apkDirectory.get().asFile
        val apk = apkDir.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".apk") && !it.name.contains("unsigned") }
            ?.maxByOrNull { it.lastModified() }
            ?: throw GradleException("release-APK не найден в $apkDir")
        val outDir = File(exportDirectory.get())
        outDir.mkdirs()
        val fileName = exportFileName.get()
        val dest = File(outDir, fileName)
        apk.copyTo(dest, overwrite = true)
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(dest.readBytes())
            .joinToString("") { "%02x".format(it.toInt() and 0xff) }
        File(outDir, sumsFileName.get()).writeText("$digest  $fileName\n", Charsets.US_ASCII)
        logger.lifecycle("APK выложен: ${dest.absolutePath}")
        logger.lifecycle("SHA-256: $digest")
    }
}

plugins {
    id("com.android.application")
}

val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) {
        FileInputStream(keystorePropertiesFile).use { load(it) }
    }
}

// Номер пересборки растёт вместе с versionCode (1174 — versionCode исходного
// APK, поэтому 1184 = rebuild10, а 1330 = rebuild156).
// Релизный versionName — короткий числовой из трёх разрядов номера пересборки:
//   156 -> 1.5.6, 196 -> 1.9.6, 200 -> 2.0.0.
// Старший разряд (major) меняется каждые 100 пересборок, средний (minor) —
// каждые 10, младший (patch) — каждую пересборку. Поэтому versionName растёт
// монотонно, а файл релиза называется bus-<versionName>.apk, например bus-1.5.6.apk.
// У беты versionName прежний: <дата>-a11y-rebuild<N>-beta — по нему build-beta.ps1
// определяет номер беты.
val appVersionCode = 1370
val rebuildNumber = appVersionCode - 1174
val isBetaBuild = project.hasProperty("wamBeta")
val releaseVersionName = "${rebuildNumber / 100}.${(rebuildNumber / 10) % 10}.${rebuildNumber % 10}"
val appVersionName = if (isBetaBuild) {
    SimpleDateFormat("dd.MM.yyyy", Locale.US).format(Date()) +
            "-a11y-rebuild" + rebuildNumber + "-beta"
} else {
    releaseVersionName
}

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
            isMinifyEnabled = true
            isShrinkResources = true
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

// Единый стандарт имён APK для всех приложений:
//   release: dist/bus-<versionName>.apk и dist/SHA256SUMS.txt;
//   beta:    betas/bus-beta-<номер пересборки>.apk и
//            betas/SHA256SUMS-beta-<номер пересборки>.txt.
// Номер пересборки — то же число, что входит в versionName (versionCode - 1174).
val apkExportName = if (isBetaBuild) {
    "bus-beta-$rebuildNumber.apk"
} else {
    "bus-${android.defaultConfig.versionName}.apk"
}
val apkExportFolder = if (isBetaBuild) "betas" else "dist"

val exportReleaseApk = tasks.register<ExportApkTask>("exportReleaseApk") {
    group = "build"
    description = "Копирует APK в betas или dist под стандартным именем и пишет SHA-256"
    apkDirectory.set(layout.buildDirectory.dir("outputs/apk/release"))
    exportDirectory.set(rootProject.projectDir.parentFile.resolve(apkExportFolder).absolutePath)
    exportFileName.set(apkExportName)
    sumsFileName.set(if (isBetaBuild) "SHA256SUMS-beta-$rebuildNumber.txt" else "SHA256SUMS.txt")
    dependsOn("assembleRelease")
}

afterEvaluate {
    tasks.named("assembleRelease") {
        finalizedBy(exportReleaseApk)
    }
}
