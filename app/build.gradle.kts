import java.util.Properties

plugins {
    id("com.android.application")
}

val appVersionName = "2.2.0"

/** X.Y.Z -> X*10000 + Y*100 + Z, so versionCode always grows with versionName. */
fun versionCodeOf(versionName: String): Int {
    val (major, minor, patch) = versionName.split(".").map(String::toInt)
    return major * 10000 + minor * 100 + patch
}

// Shared release key for all apps; lives outside the project on purpose.
val userAndroidDir = File(System.getProperty("user.home"), ".android")
val releaseKeystore = File(userAndroidDir, "release.keystore")
val releaseSigning = Properties().apply {
    File(userAndroidDir, "release-signing.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}

android {
    namespace = "org.caveeagle.impossiblecolors"
    compileSdk = 36

    defaultConfig {
        applicationId = "org.caveeagle.impossiblecolors"
        minSdk = 27
        targetSdk = 36
        versionCode = versionCodeOf(appVersionName)
        versionName = appVersionName
    }

    signingConfigs {
        create("release") {
            storeFile = releaseKeystore
            storePassword = releaseSigning.getProperty("storePassword")
            keyAlias = "release"
            keyPassword = releaseSigning.getProperty("storePassword")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.getByName("release")
        }
    }

    buildFeatures {
        buildConfig = true
    }
}
