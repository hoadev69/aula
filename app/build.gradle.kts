plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "io.github.hoadev69.aulaandroid"
    compileSdk = 34

    defaultConfig {
        applicationId = "io.github.hoadev69.aulaandroid"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "1.0.0"
    }

    signingConfigs {
        val keystorePath = System.getenv("ANDROID_KEYSTORE_PATH")
            ?: (project.findProperty("ANDROID_KEYSTORE_PATH") as String?)
        val keystorePassword = System.getenv("ANDROID_KEYSTORE_PASSWORD")
            ?: (project.findProperty("ANDROID_KEYSTORE_PASSWORD") as String?)
        val keyAliasVal = System.getenv("ANDROID_KEY_ALIAS")
            ?: (project.findProperty("ANDROID_KEY_ALIAS") as String?)
        val keyPasswordVal = System.getenv("ANDROID_KEY_PASSWORD")
            ?: (project.findProperty("ANDROID_KEY_PASSWORD") as String?)

        if (!keystorePath.isNullOrBlank() &&
            !keystorePassword.isNullOrBlank() &&
            !keyAliasVal.isNullOrBlank() &&
            !keyPasswordVal.isNullOrBlank()
        ) {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = keystorePassword
                keyAlias = keyAliasVal
                keyPassword = keyPasswordVal
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("release")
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

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

gradle.taskGraph.whenReady {
    val buildingRelease = allTasks.any {
        it.project == project && (it.name.contains("Release") && !it.name.contains("Test"))
    }
    if (buildingRelease) {
        val releaseSigning = android.signingConfigs.findByName("release")
        if (releaseSigning == null || releaseSigning.storeFile?.exists() != true) {
            throw GradleException(
                "Release signing is not configured. Provide ANDROID_KEYSTORE_PATH (existing file), " +
                    "ANDROID_KEYSTORE_PASSWORD, ANDROID_KEY_ALIAS, and ANDROID_KEY_PASSWORD."
            )
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    debugImplementation(libs.androidx.ui.tooling)
}
