plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "org.petero.droidfish"
    compileSdk = 36
    ndkVersion = "27.0.12077973"

    defaultConfig {
        minSdk = 26

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("int", "VERSION_CODE", "101")
        buildConfigField("String", "VERSION_NAME", "\"1.90.1\"")
        buildConfigField("String", "APPLICATION_ID", "\"com.josephlawyer.app\"")
    }

    // externalNativeBuild can be enabled when rebuilding C++ binaries from source
    // externalNativeBuild {
    //     ndkBuild {
    //         path(file("src/main/cpp/Android.mk"))
    //     }
    // }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        dataBinding = true
        buildConfig = true
    }

    lint {
        abortOnError = false
    }

    sourceSets {
        getByName("main") {
            jniLibs.srcDirs("src/main/jniLibs")
        }
    }
}

dependencies {
    implementation(fileTree(mapOf("dir" to "libs", "include" to listOf("*.jar"))))
    implementation("androidx.appcompat:appcompat:1.6.1")
    implementation("androidx.constraintlayout:constraintlayout:2.1.4")
    implementation("com.google.android.material:material:1.10.0")
    implementation("androidx.viewpager2:viewpager2:1.0.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel:2.6.2")
    implementation("com.caverock:androidsvg-aar:1.4")
    implementation("com.journeyapps:zxing-android-embedded:4.3.0")
    implementation("net.i2p.android.ext:floatingactionbutton:1.10.1") {
        exclude(group = "com.android.support")
    }
    implementation("androidx.databinding:databinding-runtime:8.10.1")
    implementation("androidx.databinding:databinding-adapters:8.10.1")
    implementation(libs.androidx.core.ktx)
}
