package com.zomato.pulsemqtt.policies

import com.zomato.pulsemqtt.data.MqttExceptionCode
import kotlin.random.Random

/**
 * Jitter retry policy
 * Wraps another retry policy (like ExponentialRetryPolicy) and adds randomness (jitter)
 * to avoid "thundering herd" effect where many clients retry at exactly the same time.
 *
 * Example:
 *  Base policy: ExponentialRetryPolicy(baseDelay=1000ms)
 *  JitterFactor: 0.1 (10%)
 *
 *  Attempt 1: Immediate (0ms)
 *  Attempt 2: Wait ~1000ms ± 10% (i.e., between 900ms and 1100ms)
 *  Attempt 3: Wait ~2000ms ± 10% (i.e., between 1800ms and 2200ms)
 *  Attempt 4: Wait ~4000ms ± 10% (i.e., between 3600ms and 4400ms)
 *
 * This randomization helps distribute load when many devices reconnect simultaneously.
 */
class JitterRetryPolicy(
    private val basePolicy: RetryPolicy,
    private val jitterFactor: Double = 0.1,
    excludedExceptionCodes: Set<MqttExceptionCode> = emptySet()

) : RetryPolicy(basePolicy.maxRetries, basePolicy.baseDelayMillis, excludedExceptionCodes) {

    init {
        require(jitterFactor in 0.0..1.0) {
            "Jitter factor must be between 0.0 and 1.0, got $jitterFactor"
        }
    }

    override fun getDelayMillis(attempt: Int): Long {
        val baseDelay = basePolicy.getDelayMillis(attempt)
        val jitter = calculateJitter(baseDelay)
        return baseDelay + jitter
    }

    private fun calculateJitter(baseDelay: Long): Long {
        val jitterRange = (baseDelay * jitterFactor).toLong()
        return Random.nextLong(-jitterRange, jitterRange + 1)
    }

    override fun getDescription(): String {
        return "JitterRetryPolicy(base=${basePolicy.getDescription()}, jitter=${jitterFactor * 100}%)"
    }
}
