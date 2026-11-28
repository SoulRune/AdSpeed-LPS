import com.android.build.gradle.internal.api.BaseVariantOutputImpl

plugins {
    id("com.android.application")
}

// Release signing comes only from the environment (GitHub secrets). Without a keystore and
// its passwords the release APK is built unsigned; nothing secret lives in the repository.
fun env(name: String): String? = System.getenv(name)?.takeUnless { it.isBlank() }
val keystoreFile = env("SIGNING_KEYSTORE_FILE")?.let { file(it) }?.takeIf { it.isFile }
val keystorePass = env("SIGNING_STORE_PASSWORD")
val keyAliasName = env("SIGNING_KEY_ALIAS")
val keyPass = env("SIGNING_KEY_PASSWORD") ?: keystorePass
val canSign = keystoreFile != null && keystorePass != null && keyAliasName != null
if (env("SIGNING_KEYSTORE_FILE") != null && !canSign) {
    throw GradleException("Signing is half set up: need the keystore file, SIGNING_STORE_PASSWORD and SIGNING_KEY_ALIAS")
}

android {
    namespace = "com.soulrune.adspeed"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.soulrune.adspeed"
        minSdk = 27
        targetSdk = 36
        versionCode = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1
        versionName = "1.0.1"
    }

    flavorDimensions += "framework"
    productFlavors {
        // Classic Xposed API: LSPosed 1.x and forks, Vector 2.x, LSPatch.
        create("universal") {
            dimension = "framework"
            versionNameSuffix = "-universal"
        }
        // libxposed API 101+ only.
        create("modern") {
            dimension = "framework"
            versionNameSuffix = "-modern"
        }
    }

    signingConfigs {
        if (canSign) {
            create("release") {
                storeFile = keystoreFile
                storePassword = keystorePass
                keyAlias = keyAliasName
                keyPassword = keyPass
            }
        }
    }

    buildTypes {
        release {
            // Entry classes are loaded by name.
            isMinifyEnabled = false
            signingConfig = if (canSign) signingConfigs.getByName("release") else null
        }
    }

    buildFeatures {
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    packaging {
        resources {
            merges += "META-INF/xposed/*"
        }
    }

    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
}

android.applicationVariants.all {
    val variant = this
    outputs.all {
        (this as BaseVariantOutputImpl).outputFileName =
            "AdSpeed-${variant.flavorName}-${variant.versionName.removeSuffix("-" + variant.flavorName)}" +
                (if (variant.buildType.name == "release") "" else "-${variant.buildType.name}") +
                (if (variant.buildType.name == "release" && !canSign) "-unsigned" else "") + ".apk"
    }
}

dependencies {
    implementation("androidx.webkit:webkit:1.12.1")

    // Provided by the framework at runtime.
    "universalCompileOnly"("de.robv.android.xposed:api:82")
    "modernCompileOnly"("io.github.libxposed:api:101.0.1")
    "modernImplementation"("io.github.libxposed:service:101.0.0")
}
