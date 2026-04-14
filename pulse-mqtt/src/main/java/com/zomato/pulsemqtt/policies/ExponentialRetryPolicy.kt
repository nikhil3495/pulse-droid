package com.zomato.pulsemqtt.policies

import com.zomato.pulsemqtt.data.MqttExceptionCode
import kotlin.math.pow

/**
 * Exponential backoff retry policy
 * Each retry waits exponentially longer than the previous one
 *
 * Example: With baseDelay=1000ms, maxRetries=3
 * - Attempt 1: Immediate
 * - Attempt 2: Wait 1000ms (1s)
 * - Attempt 3: Wait 2000ms (2s)
 * - Attempt 4: Wait 4000ms (4s)
 * - Total max time: 7000ms
 */
class ExponentialRetryPolicy(
    maxRetries: Int,
    baseDelayMillis: Long,
    private val maxDelayMillis: Long,
    excludedExceptionCodes: Set<MqttExceptionCode> = emptySet()
) : RetryPolicy(maxRetries, baseDelayMillis, excludedExceptionCodes) {

    override fun getDelayMillis(attempt: Int): Long {
        val exponentialDelay = baseDelayMillis * (2.0.pow(attempt.toDouble())).toLong()
        return if (exponentialDelay > maxDelayMillis) maxDelayMillis else exponentialDelay
    }

    override fun getDescription(): String {
        return "ExponentialRetryPolicy(maxRetries=$maxRetries, baseDelay=${baseDelayMillis}ms, maxDelay=${maxDelayMillis}ms)"
    }
}
