import com.android.build.api.dsl.ApplicationExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinAndroidProjectExtension

apply(plugin = "com.android.application")
apply(plugin = "org.jetbrains.kotlin.plugin.compose")
apply(plugin = "org.jetbrains.kotlin.plugin.serialization")
apply(plugin = "com.google.devtools.ksp")

val releaseStoreFile = providers.gradleProperty("RELEASE_STORE_FILE").orNull
val releaseStorePassword = providers.gradleProperty("RELEASE_STORE_PASSWORD").orNull
val releaseKeyAlias = providers.gradleProperty("RELEASE_KEY_ALIAS").orNull
val releaseKeyPassword = providers.gradleProperty("RELEASE_KEY_PASSWORD").orNull
val hasReleaseSigning = listOf(
    releaseStoreFile,
    releaseStorePassword,
    releaseKeyAlias,
    releaseKeyPassword
).all { !it.isNullOrBlank() }

extensions.configure<ApplicationExtension>("android") {
    namespace = "com.tuneflow.music"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.tuneflow.music"
        minSdk = 24
        targetSdk = 35
        versionCode = 5
        versionName = "1.0.4"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        create("release") {
            if (hasReleaseSigning) {
                storeFile = file(checkNotNull(releaseStoreFile))
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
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
        jniLibs {
            useLegacyPackaging = true
        }
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "armeabi-v7a")
            isUniversalApk = true
        }
    }
}

extensions.configure<KotlinAndroidProjectExtension>("kotlin") {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    constraints {
        add("implementation", "com.fasterxml.jackson.core:jackson-core:2.23.1") {
            because("Override the vulnerable Jackson 2.11.1 pulled transitively by youtubedl-android.")
        }
        add("implementation", "com.fasterxml.jackson.core:jackson-databind:2.23.1") {
            because("Fix the vulnerable Jackson databind version bundled by youtubedl-android.")
        }
        add("implementation", "com.fasterxml.jackson.core:jackson-annotations:2.23") {
            because("Keep Jackson modules aligned on a patched release.")
        }
        add("implementation", "commons-io:commons-io:2.22.0") {
            because("Override the vulnerable Commons IO 2.5 dependency from youtubedl-android.")
        }
        add("implementation", "org.apache.commons:commons-compress:1.28.0") {
            because("Override the vulnerable Commons Compress 1.12 dependency from youtubedl-android.")
        }
        add("ksp", "com.google.guava:guava:33.8.0-jre") {
            because("Override vulnerable Guava versions pulled by the Room KSP compiler.")
        }
    }

    add("implementation", libs.androidx.core.ktx)
    add("implementation", libs.androidx.activity.compose)
    add("implementation", libs.androidx.lifecycle.runtime.ktx)
    add("implementation", libs.androidx.lifecycle.viewmodel.compose)
    add("implementation", libs.androidx.lifecycle.runtime.compose)

    add("implementation", platform(libs.androidx.compose.bom))
    add("implementation", libs.androidx.compose.ui)
    add("implementation", libs.androidx.compose.ui.graphics)
    add("implementation", libs.androidx.compose.ui.tooling.preview)
    add("implementation", libs.androidx.compose.material3)
    add("implementation", libs.androidx.compose.material.icons.extended)
    add("implementation", libs.androidx.navigation.compose)
    add("debugImplementation", libs.androidx.compose.ui.tooling)

    add("implementation", libs.androidx.media3.exoplayer)
    add("implementation", libs.androidx.media3.session)
    add("implementation", libs.androidx.media3.common)
    add("implementation", libs.androidx.media3.exoplayer.hls)
    add("implementation", libs.androidx.media3.datasource)
    // Pin Media3 transitive Guava to a release containing current security fixes.
    add("implementation", libs.google.guava)

    add("implementation", libs.androidx.room.runtime)
    add("implementation", libs.androidx.room.ktx)
    add("ksp", libs.androidx.room.compiler)

    add("implementation", libs.youtubedl.android.library)
    add("implementation", libs.youtubedl.android.ffmpeg)

    add("implementation", libs.coil.compose)
    add("implementation", libs.androidx.palette.ktx)
    add("implementation", libs.androidx.datastore.preferences)

    add("implementation", libs.kotlinx.coroutines.android)
    add("implementation", libs.kotlinx.serialization.json)

    add("testImplementation", libs.junit)
    add("testImplementation", libs.kotlinx.coroutines.test)
}
