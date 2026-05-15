package com.zomato.pulsemqttapp

import com.google.gson.Gson
import com.zomato.pulsemqtt.Logger
import com.zomato.pulsemqtt.PulseMqttKitBridge
import kotlinx.coroutines.MainScope

class PulseMqttKitBridgeImpl : PulseMqttKitBridge {

    override fun getLogger(): Logger? {
        return null
    }

    override fun getAppGson() = Gson()

    override fun getCustomCoroutineScope() = MainScope()

    override fun getHealthMonitoringConfig() = null
}
