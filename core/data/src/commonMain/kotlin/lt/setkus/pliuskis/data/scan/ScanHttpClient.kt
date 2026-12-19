package lt.setkus.pliuskis.data.scan

import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.HttpClientEngineConfig
import io.ktor.client.engine.HttpClientEngineFactory
import io.ktor.client.plugins.HttpTimeout

private const val REQUEST_TIMEOUT_MILLIS = 40_000L
private const val CONNECT_TIMEOUT_MILLIS = 10_000L

internal fun <T : HttpClientEngineConfig> scanHttpClient(
    engine: HttpClientEngineFactory<T>,
    requestTimeoutMillis: Long = REQUEST_TIMEOUT_MILLIS,
): HttpClient =
    HttpClient(engine) {
        expectSuccess = false
        install(HttpTimeout) {
            this.requestTimeoutMillis = requestTimeoutMillis
            connectTimeoutMillis = CONNECT_TIMEOUT_MILLIS
        }
    }

internal fun scanHttpClient(
    engine: HttpClientEngine,
    requestTimeoutMillis: Long = REQUEST_TIMEOUT_MILLIS,
): HttpClient =
    HttpClient(engine) {
        expectSuccess = false
        install(HttpTimeout) {
            this.requestTimeoutMillis = requestTimeoutMillis
            connectTimeoutMillis = CONNECT_TIMEOUT_MILLIS
        }
    }
