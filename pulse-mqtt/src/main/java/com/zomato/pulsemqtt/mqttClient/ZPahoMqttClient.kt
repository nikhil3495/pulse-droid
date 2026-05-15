
package com.zomato.pulsemqtt.mqttClient

import org.eclipse.paho.client.mqttv3.MqttAsyncClient

/**
 * Wrapper around Paho's [MqttAsyncClient] that exposes connection state.
 *
 * Extends [MqttAsyncClient] to provide access to the internal connection
 * state flag indicating whether a connection attempt is in progress.
 */
internal class ZPahoMqttClient(
    serverUri: String,
    clientId: String
) : MqttAsyncClient(serverUri, clientId, null) {

    /**
     * Indicates whether a connection attempt is currently in progress.
     */
    val isConnecting: Boolean = comms.isConnecting
}
