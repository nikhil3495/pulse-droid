import com.vanniktech.maven.publish.SonatypeHost

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.maven.publish)
}

android {
    namespace = "com.zomato.pulsemqtt"
    compileSdk = 36

    defaultConfig {
        minSdk = 24
        lint.targetSdk = 36
        targetSdk = 36
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        consumerProguardFiles("consumer-rules.pro")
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
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = JavaVersion.VERSION_17.toString()
    }
}

dependencies {

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    testImplementation(libs.junit)
    implementation(libs.gson)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    implementation(libs.work)
    implementation(libs.paho)
}

mavenPublishing {
    publishToMavenCentral(SonatypeHost.CENTRAL_PORTAL)
    signAllPublications()

    coordinates("com.eternal.kits", "pulse-mqtt", project.property("VERSION_NAME").toString())

    pom {
        name.set("Pulse MQTT")
        description.set("A robust, production-ready Android MQTT client library built on Eclipse Paho, providing advanced features like command-based architecture, retry policies, health monitoring, and automatic reconnection")
        inceptionYear.set("2026")
        url.set("https://github.com/Zomato/pulse-android")

        licenses {
            license {
                name.set("The Apache License, Version 2.0")
                url.set("http://www.apache.org/licenses/LICENSE-2.0.txt")
                distribution.set("http://www.apache.org/licenses/LICENSE-2.0.txt")
            }
        }

        developers {
            developer {
                id.set("zomato")
                name.set("Zomato")
                url.set("https://github.com/Zomato/")
            }
        }

        scm {
            url.set("https://github.com/Zomato/pulse-android")
            connection.set("scm:git:git://github.com/Zomato/pulse-android.git")
            developerConnection.set("scm:git:ssh://git@github.com/Zomato/pulse-android.git")
        }
    }
}
