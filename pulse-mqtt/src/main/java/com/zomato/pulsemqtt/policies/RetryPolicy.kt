package com.zomato.pulsemqtt.policies

import com.zomato.pulsemqtt.data.MqttExceptionCode

/**
 * Abstract base class defining retry behavior for failed MQTT commands.
 *
 * Retry policies determine whether a failed command should be retried, how long
 * to wait between attempts, and which exceptions should bypass retry logic entirely.
 *
 * ## Available Policies:
 *
 * ### Sequential (Fixed Delay)
 * Waits a fixed delay between each retry attempt.
 * ```kotlin
 * RetryPolicy.sequential(
 *     maxRetries = 3,
 *     delayMillis = 2000 // 2 seconds between retries
 * )
 * ```
 *
 * ### Exponential Backoff
 * Progressively increases delay between retries (2^attempt * baseDelay).
 * ```kotlin
 * RetryPolicy.exponential(
 *     maxRetries = 5,
 *     baseDelayMillis = 1000, // Start with 1 second
 *     maxDelayMillis = 60000 // Cap at 60 seconds
 * )
 * ```
 *
 * ### Jitter
 * Adds randomness to prevent thundering herd problem.
 * ```kotlin
 * RetryPolicy.jitter(
 *     jitterFactor = 0.2, // ±20% randomness
 *     basePolicy = RetryPolicy.exponential(3, 1000)
 * )
 * ```
 *
 * ### None
 * Disables retries, commands fail on first attempt.
 * ```kotlin
 * RetryPolicy.none()
 * ```
 *
 * ## Exception Exclusion:
 * Certain errors should not be retried (e.g., authentication failures):
 * ```kotlin
 * val policy = RetryPolicy.exponential(
 *     maxRetries = 3,
 *     excludedExceptionCodes = hashSetOf(
 *         MqttExceptionCode.REASON_CODE_NOT_AUTHORIZED,
 *         MqttExceptionCode.REASON_CODE_CLIENT_ID_NOT_VALID
 *     )
 * )
 * ```
 *
 * ## Usage Example:
 * ```kotlin
 * val connectCommand = ConnectCommand(
 *     connectionOptions = connectionOptions,
 *     retryPolicy = RetryPolicy.exponential(
 *         maxRetries = 5,
 *         baseDelayMillis = 2000,
 *         excludedExceptionCodes = hashSetOf(
 *             MqttExceptionCode.REASON_CODE_NOT_AUTHORIZED
 *         )
 *     )
 * )
 * ```
 *
 * @property maxRetries Maximum number of retry attempts
 * @property baseDelayMillis Base delay in milliseconds (interpretation varies by policy)
 * @property excludedExceptionCodes MQTT exception codes that should bypass retry logic
 *
 * @see [SequentialRetryPolicy]
 * @see [ExponentialRetryPolicy]
 * @see [JitterRetryPolicy]
 * @see [NoRetryPolicy]
 * @see [MqttExceptionCode]
 */
abstract class RetryPolicy(
    val maxRetries: Int,
    val baseDelayMillis: Long = 1000L,
    private val excludedExceptionCodes: Set<MqttExceptionCode> = emptySet()
) {

    /**
     * Calculates the delay before the next retry attempt.
     *
     * @param attempt Current attempt number (0-based)
     * @return Delay in milliseconds before next retry
     */
    abstract fun getDelayMillis(attempt: Int): Long

    /**
     * Determines whether a command should be retried after a failure.
     *
     * Checks two conditions:
     * 1. Whether max retries have been exhausted
     * 2. Whether the exception code is in the exclusion list
     *
     * @param attempt Current attempt number (0-based)
     * @param exception The throwable that caused the failure
     * @return `true` if command should be retried, `false` otherwise
     */
    open fun shouldRetry(attempt: Int, exception: Throwable? = null): Boolean {
        // Check if exception should bypass retry logic
        if (exception != null) {
            val exceptionCode =
                MqttExceptionCode.fromPahoException(exception as? Exception ?: return true)

            if (excludedExceptionCodes.contains(exceptionCode)) {
                return false
            }
        }
        // Check if we haven't exceeded max retries
        return attempt < maxRetries
    }

    /**
     * Returns a human-readable description of this retry policy.
     *
     * @return Description string including policy type and parameters
     */
    open fun getDescription(): String {
        return "${this.javaClass.simpleName}(maxRetries=$maxRetries, baseDelay=${baseDelayMillis}ms)"
    }

    companion object {

        /**
         * Creates a sequential (fixed delay) retry policy.
         *
         * @param maxRetries Maximum number of retry attempts
         * @param delayMillis Fixed delay between retries
         * @param excludedExceptionCodes Exception codes that bypass retry
         * @return Sequential retry policy instance
         */
        fun sequential(
            maxRetries: Int = 3,
            delayMillis: Long = 1000L,
            excludedExceptionCodes: Set<MqttExceptionCode> = emptySet()
        ) = SequentialRetryPolicy(maxRetries, delayMillis, excludedExceptionCodes)

        /**
         * Creates an exponential backoff retry policy.
         *
         * @param maxRetries Maximum number of retry attempts
         * @param baseDelayMillis Initial delay, doubles each retry
         * @param maxDelayMillis Maximum delay cap
         * @param excludedExceptionCodes Exception codes that bypass retry
         * @return Exponential backoff retry policy instance
         */
        fun exponential(
            maxRetries: Int = 3,
            baseDelayMillis: Long = 1000L,
            maxDelayMillis: Long = 2 * 60 * 1000L,
            excludedExceptionCodes: Set<MqttExceptionCode> = emptySet()
        ) = ExponentialRetryPolicy(
            maxRetries,
            baseDelayMillis,
            maxDelayMillis,
            excludedExceptionCodes
        )

        /**
         * Creates a jitter retry policy wrapping another policy.
         *
         * @param jitterFactor Randomness factor (0.0 to 1.0)
         * @param basePolicy Underlying retry policy to add jitter to
         * @param excludedExceptionCodes Exception codes that bypass retry
         * @return Jitter retry policy instance
         */
        fun jitter(
            jitterFactor: Double = 0.1,
            basePolicy: RetryPolicy = exponential(3, 1000, 2 * 60 * 1000L),
            excludedExceptionCodes: Set<MqttExceptionCode> = emptySet()
        ) = JitterRetryPolicy(
            basePolicy = basePolicy,
            jitterFactor = jitterFactor,
            excludedExceptionCodes
        )

        /**
         * Creates a no-retry policy (fails on first attempt).
         *
         * @return No-retry policy instance
         */
        fun none() = NoRetryPolicy()
    }
}
