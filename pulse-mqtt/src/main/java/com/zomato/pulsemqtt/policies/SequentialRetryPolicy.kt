package com.zomato.pulsemqtt.policies

import com.zomato.pulsemqtt.data.MqttExceptionCode

/**
 * Sequential retry policy with fixed delay between attempts
 * Each retry waits the same amount of time
 *
 * Example: With delay=1000ms, maxRetries=3
 * - Attempt 1: Immediate
 * - Attempt 2: Wait 1000ms
 * - Attempt 3: Wait 1000ms
 * - Attempt 4: Wait 1000ms
 * - Total max time: 3000ms
 */
class SequentialRetryPolicy(
    maxRetries: Int,
    private val delayMillis: Long,
    excludedExceptionCodes: Set<MqttExceptionCode> = emptySet()
) : RetryPolicy(maxRetries, delayMillis, excludedExceptionCodes) {

    override fun getDelayMillis(attempt: Int): Long = delayMillis

    override fun getDescription(): String {
        return "SequentialRetryPolicy(maxRetries=$maxRetries, delay=${delayMillis}ms)"
    }
}
