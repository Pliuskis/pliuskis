package lt.setkus.pliuskis.data.mqttclient

import com.hivemq.client.mqtt.MqttClient
import com.hivemq.client.mqtt.mqtt3.Mqtt3Client

/**
 * Builds the HiveMQ client for [settings] with [TlsMode.NONE] (plaintext TCP to the debug LAN broker).
 * [TlsMode.WEBSOCKET_SIGV4] has no single client: [AwsIotMqttClientManager] builds one per identity. Building the
 * client does not connect. The client reports its reconnects through a [ReconnectListener] in its configuration
 * ([HiveMqttClientManager.reconnects]).
 */
fun createMqttClient(settings: MqttSettings): Mqtt3Client {
    require(settings.tlsMode == TlsMode.NONE) { "TlsMode.WEBSOCKET_SIGV4 is connected by AwsIotMqttClientManager" }
    return MqttClient
        .builder()
        .identifier(settings.clientId)
        .serverHost(settings.host)
        .serverPort(settings.port)
        .automaticReconnectWithDefaultConfig()
        .addConnectedListener(ReconnectListener())
        .useMqttVersion3()
        .build()
}
