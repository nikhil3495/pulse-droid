package com.zomato.pulsemqtt.policies

/**
 * No retry policy
 * Disables retries completely — the command is executed once and never retried.
 *
 * Example:
 *  maxRetries = 0
 *  - Attempt 1: Immediate
 *  - No further attempts regardless of failure.
 *
 * Useful when:
 * - The operation should only be tried once (fire-and-forget)
 * - You want strict control over retries from outside (manual re-submission)
 */
class NoRetryPolicy : RetryPolicy(maxRetries = 0) {

    override fun getDelayMillis(attempt: Int): Long = 0L

    override fun getDescription(): String = "NoRetryPolicy"
}
