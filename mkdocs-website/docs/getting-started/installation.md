
# Installation

This guide will help you add Pulse MQTT to your Android project.

## Prerequisites

- Android Studio Arctic Fox or later
- Minimum SDK: API 21 (Android 5.0)
- Target SDK: API 34 or later
- Kotlin 1.9.0 or later

## Gradle Setup

### Step 1: Add Repository

Add the Maven repository to your project's `settings.gradle` or `build.gradle`:

=== "settings.gradle.kts (Kotlin DSL)"

    ```kotlin
    dependencyResolutionManagement {
        repositories {
            google()
            mavenCentral()
            // Add Pulse MQTT repository
            maven { url = uri("https://jitpack.io") }
        }
    }
    ```

=== "settings.gradle (Groovy)"

    ```groovy
    dependencyResolutionManagement {
        repositories {
            google()
            mavenCentral()
            // Add Pulse MQTT repository
            maven { url 'https://jitpack.io' }
        }
    }
    ```

### Step 2: Add Dependencies

Add Pulse MQTT and required dependencies to your app's `build.gradle`:

=== "build.gradle.kts (Kotlin DSL)"

    ```kotlin
    dependencies {
        // Pulse MQTT Library
        implementation("com.zomato.pulsemqtt:pulse-mqtt:1.0.0")
        
        // Required: Eclipse Paho MQTT Client
        implementation("org.eclipse.paho:org.eclipse.paho.client.mqttv3:1.2.5")
        
        // Required: Kotlin Coroutines
        implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")
        
        // Required: Gson for JSON serialization
        implementation("com.google.code.gson:gson:2.10.1")
        
        // Required: AndroidX WorkManager (for health monitoring)
        implementation("androidx.work:work-runtime-ktx:2.9.0")
    }
    ```

=== "build.gradle (Groovy)"

    ```groovy
    dependencies {
        // Pulse MQTT Library
        implementation 'com.zomato.pulsemqtt:pulse-mqtt:1.0.0'
        
        // Required: Eclipse Paho MQTT Client
        implementation 'org.eclipse.paho:org.eclipse.paho.client.mqttv3:1.2.5'
        
        // Required: Kotlin Coroutines
        implementation 'org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3'
        
        // Required: Gson for JSON serialization
        implementation 'com.google.code.gson:gson:2.10.1'
        
        // Required: AndroidX WorkManager (for health monitoring)
        implementation 'androidx.work:work-runtime-ktx:2.9.0'
    }
    ```

### Step 3: Add Permissions

Add required permissions to your `AndroidManifest.xml`:

```xml
<manifest xmlns:android="http://schemas.android.com/apk/res/android">
    
    <!-- Required: Internet access for MQTT connection -->
    <uses-permission android:name="android.permission.INTERNET" />
    
    <!-- Required: Network state monitoring -->
    <uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />
    
    <!-- Optional: For AlarmManager health monitoring (API 31+) -->
    <uses-permission 
        android:name="android.permission.SCHEDULE_EXACT_ALARM"
        android:maxSdkVersion="32" />
    
    <!-- Optional: For AlarmManager health monitoring (API 33+) -->
    <uses-permission android:name="android.permission.USE_EXACT_ALARM" />
    
    <application>
        <!-- Your app content -->
    </application>
</manifest>
```

## Verify Installation

Create a simple test to verify the library is properly installed:

```kotlin
import com.zomato.pulsemqtt.PulseMqttKit
import com.zomato.pulsemqtt.PulseMqttKitBridge
import com.zomato.pulsemqtt.Logger
import com.google.gson.Gson
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.CoroutineScope

class TestInstallation {
    fun verifyInstallation() {
        val pulseMqttKit = PulseMqttKit()
        println("✅ Pulse MQTT imported successfully!")
        
        // Test bridge interface
        val bridge = object : PulseMqttKitBridge {
            override fun getLogger(): Logger? = null
            override fun getAppGson(): Gson = Gson()
            override fun getCustomCoroutineScope(): CoroutineScope = MainScope()
            override fun getHealthMonitoringConfig() = null
        }
        
        println("✅ Bridge implementation created successfully!")
    }
}
```

## Version Catalog (Optional)

If you're using Gradle Version Catalogs, add the following to your `libs.versions.toml`:

```toml
[versions]
pulseMqtt = "1.0.0"
pahoMqtt = "1.2.5"
coroutines = "1.7.3"
gson = "2.10.1"
workManager = "2.9.0"

[libraries]
pulse-mqtt = { module = "com.zomato.pulsemqtt:pulse-mqtt", version.ref = "pulseMqtt" }
paho-mqtt = { module = "org.eclipse.paho:org.eclipse.paho.client.mqttv3", version.ref = "pahoMqtt" }
kotlinx-coroutines-android = { module = "org.jetbrains.kotlinx:kotlinx-coroutines-android", version.ref = "coroutines" }
gson = { module = "com.google.code.gson:gson", version.ref = "gson" }
androidx-work-runtime = { module = "androidx.work:work-runtime-ktx", version.ref = "workManager" }
```

Then in your `build.gradle.kts`:

```kotlin
dependencies {
    implementation(libs.pulse.mqtt)
    implementation(libs.paho.mqtt)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.gson)
    implementation(libs.androidx.work.runtime)
}
```

## Troubleshooting

### Build Errors

!!! error "Could not find com.zomato.pulsemqtt:pulse-mqtt"
    
    Make sure you've added the repository (JitPack or your Maven repository) to `settings.gradle`.

!!! error "Duplicate class found"
    
    Check if you have conflicting MQTT libraries. Remove other MQTT dependencies if present.

### Runtime Errors

!!! error "ClassNotFoundException: org.eclipse.paho.client.mqttv3"
    
    Make sure Eclipse Paho dependency is added to your `build.gradle`.

!!! error "NoClassDefFoundError: kotlinx.coroutines"
    
    Add Kotlin Coroutines dependency to your `build.gradle`.

## Next Steps

Now that you have Pulse MQTT installed, continue to:

- [Quick Start Guide](quick-start.md) - Get started with your first MQTT connection
- [Configuration](configuration.md) - Learn about configuration options

## Need Help?

- Check the [FAQ](../faq.md) for common questions
- Report issues on [GitHub](https://github.com/Zomato/pulse-mqtt/issues)
- Join our [Discussions](https://github.com/Zomato/pulse-mqtt/discussions)
