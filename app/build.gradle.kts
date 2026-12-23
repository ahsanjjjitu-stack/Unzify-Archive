plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.example.unzifyarchive"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.unzifyarchive"
        minSdk = 25
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(libs.activity.ktx)
    implementation(libs.appcompat)
    implementation(libs.constraintlayout)
    implementation(libs.material)
    testImplementation(libs.junit)
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation(libs.ext.junit)

    /*
    // Core Android & Material UI (XML)
    //noinspection UseTomlInstead,GradleDependency
    implementation("androidx.appcompat:appcompat:1.7.0")
    //noinspection UseTomlInstead,GradleDependency
    implementation("com.google.android.material:material:1.12.0")
    //noinspection UseTomlInstead,GradleDependency
    implementation("androidx.constraintlayout:constraintlayout:2.2.0")
    //noinspection UseTomlInstead,GradleDependency
    implementation("androidx.recyclerview:recyclerview:1.3.2")
    // MVVM (Java)
    //noinspection UseTomlInstead,GradleDependency
    implementation("androidx.lifecycle:lifecycle-viewmodel:2.8.7")
    //noinspection UseTomlInstead,GradleDependency
    implementation("androidx.lifecycle:lifecycle-livedata:2.8.7")
     */


    // Archive engines: ZIP + RAR + 7Z
    //noinspection UseTomlInstead,NewerVersionAvailable
    implementation("net.lingala.zip4j:zip4j:2.11.5")
    //noinspection UseTomlInstead,NewerVersionAvailable,NewerVersionAvailable
    implementation("com.github.junrar:junrar:7.5.5")
    //noinspection UseTomlInstead,NewerVersionAvailable
    implementation("org.apache.commons:commons-compress:1.27.1")
}