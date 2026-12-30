import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest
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

// Единый стандарт версий: последние номера и следующий релиз хранятся в version.properties,
// а меняет их только общий помощник .tools/app-standard/Versioning.psm1.
// Канал передаётся параметром -PversionChannel=beta|release.
val versionFile = rootProject.layout.projectDirectory.file("version.properties")
val versionData = Properties().apply {
    providers.fileContents(versionFile).asText.get().byteInputStream().reader(Charsets.UTF_8).use { load(it) }
}
fun versionNumber(key: String): Int {
    val raw = versionData.getProperty(key) ?: error("В version.properties нет поля $key")
    return raw.toIntOrNull() ?: error("Поле $key должно быть целым числом: $raw")
}

val lastVersionCode = versionNumber("versionCode")
val lastBetaNumber = versionNumber("betaNumber")
val nextReleaseMajor = versionNumber("nextReleaseMajor")
val nextReleaseMinor = versionNumber("nextReleaseMinor")
require(lastVersionCode >= 0) { "versionCode не может быть отрицательным" }
require(lastBetaNumber >= 0) { "betaNumber не может быть отрицательным" }
require(nextReleaseMajor > 0 && nextReleaseMinor in 0..99) {
    "Недопустимая версия релиза: $nextReleaseMajor.$nextReleaseMinor"
}
val versionChannel = (project.findProperty("versionChannel") as String?) ?: "beta"
val appVersionCode = when (versionChannel) {
    "beta" -> lastVersionCode + 1
    "release" -> lastVersionCode
    else -> error("Неизвестный versionChannel: $versionChannel (ожидается beta или release)")
}
val nextBetaNumber = lastBetaNumber + 1
val appVersionName = when (versionChannel) {
    "beta" -> "бета-$nextBetaNumber"
    "release" -> "$nextReleaseMajor.$nextReleaseMinor"
    else -> error("Неизвестный versionChannel: $versionChannel")
}
val isBetaBuild = versionChannel == "beta"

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
//   beta:    betas/bus-beta-<номер беты>.apk и
//            betas/SHA256SUMS-beta-<номер беты>.txt.
val apkExportName = if (isBetaBuild) {
    "bus-beta-$nextBetaNumber.apk"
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
    sumsFileName.set(if (isBetaBuild) "SHA256SUMS-beta-$nextBetaNumber.txt" else "SHA256SUMS.txt")
    dependsOn("assembleRelease")
}

afterEvaluate {
    tasks.named("assembleRelease") {
        finalizedBy(exportReleaseApk)
    }
}
