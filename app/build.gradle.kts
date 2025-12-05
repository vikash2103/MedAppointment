plugins {
    id("com.android.application")
    id("com.google.gms.google-services") // Firebase plugin
}

android {
    namespace = "com.app1.makemedicalappointment"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.app1.makemedicalappointment"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    // Java only
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        viewBinding = true
    }
}

/**
 * Belt-and-suspenders: never allow the desktop Lifecycle artifact into this app.
 * (This is what caused the duplicate-class mess.)
 */
configurations.all {
    exclude(group = "androidx.lifecycle", module = "lifecycle-runtime-desktop")
}

dependencies {
    // ---------------- Firebase BoM (keeps Firebase versions aligned)
    implementation(platform("com.google.firebase:firebase-bom:33.4.0"))

    // Firebase services
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-firestore")
    implementation("com.google.firebase:firebase-database")
    implementation("com.google.firebase:firebase-storage")
    
    // Google Sign-In
    implementation("com.google.android.gms:play-services-auth:20.7.0")

    // ---------------- AndroidX / Material
    implementation("androidx.appcompat:appcompat:1.6.1")
    implementation("com.google.android.material:material:1.10.0")
    implementation("androidx.constraintlayout:constraintlayout:2.1.4")
    implementation("androidx.recyclerview:recyclerview:1.3.2")

    // ---------------- Room (Java)
    implementation("androidx.room:room-runtime:2.6.1")
    annotationProcessor("androidx.room:room-compiler:2.6.1")

    // Image loading
    implementation("com.github.bumptech.glide:glide:4.16.0")
    annotationProcessor("com.github.bumptech.glide:compiler:4.16.0")

    // OkHttp for Cloudinary upload
    implementation("com.squareup.okhttp3:okhttp:4.12.0")

    // Image cropping
    implementation("com.github.yalantis:ucrop:2.2.8")

    // ---------------- Lifecycle **ANDROID ONLY**  (this fixes your crash)
    implementation("androidx.lifecycle:lifecycle-runtime-android:2.8.6")
    implementation("androidx.lifecycle:lifecycle-process:2.8.6")
    implementation("androidx.lifecycle:lifecycle-livedata:2.8.6")

    // Fragments (safe/common – needed by many AndroidX bits)
    implementation("androidx.fragment:fragment:1.8.5")

    // App Startup (ProcessLifecycleOwner is initialized through this)
    implementation("androidx.startup:startup-runtime:1.1.1")

    // ---------------- Tests
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.1.5")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.5.1")
}
