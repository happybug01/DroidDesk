plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.droiddesk"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.droiddesk"
        minSdk = 26
        targetSdk = 35
        versionCode = 9
        versionName = "0.6.2"
    }

    signingConfigs {
        if (System.getenv("DROIDDESK_KEYSTORE") != null) {
            create("release") {
                storeFile = file(System.getenv("DROIDDESK_KEYSTORE"))
                storePassword = System.getenv("DROIDDESK_STORE_PASSWORD")
                keyAlias = System.getenv("DROIDDESK_KEY_ALIAS")
                keyPassword = System.getenv("DROIDDESK_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            if (System.getenv("DROIDDESK_KEYSTORE") != null) {
                signingConfig = signingConfigs.getByName("release")
            }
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
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.recyclerview:recyclerview:1.3.2")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-service:2.8.7")
    implementation("androidx.datastore:datastore-preferences:1.1.1")
}
