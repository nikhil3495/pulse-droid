package com.zomato.pulsemqtt.data

import com.google.gson.annotations.Expose

data class MqttLimits(
    @Expose val maxMessageSize: Int = 256 * 1024, // 256 KB
)
