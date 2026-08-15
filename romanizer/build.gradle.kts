plugins {
    id("com.android.dynamic-feature")
}

android {
    namespace = "com.metrolist.romanizer"
    compileSdk = 37

    defaultConfig {
        minSdk = 23
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
}

dependencies {
    implementation(project(":androidApp"))
    implementation(project(":shared"))
    
    implementation(libs.kuromoji.ipadic)
    implementation(libs.pinyin)
}
