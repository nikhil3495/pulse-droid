package com.zomato.pulsemqtt.data

import com.google.gson.annotations.Expose
import com.zomato.pulsemqtt.policies.RetryPolicy
import java.io.Serializable

/**
 * Configuration for automatic topic resubscription after connection loss and recovery.
 *
 * Auto-subscription eliminates the need to manually resubscribe to topics after
 * network disruptions, reconnections, or broker restarts. When enabled, the library
 * automatically tracks active subscriptions and restores them after reconnection.
 *
 * ## How It Works:
 * 1. Library maintains a subscription store of all active topic subscriptions
 * 2. On connection loss, subscriptions are preserved in memory
 * 3. On successful reconnection, library automatically resubscribes to all tracked topics
 *
 * ## Usage Example:
 * ```kotlin
 * val autoSubConfig = AutoSubscriptionConfig(
 *     enabled = true,
 *     subscribeCommandRetryPolicy = RetryPolicy.exponential(
 *         maxRetries = 3,
 *         baseDelayMillis = 1000,
 *         maxDelayMillis = 30000
 *     ),
 *     subscribeCommandTimeout = 30_000L
 * )
 *
 *
 * ## Custom Subscription Store:
 * Optionally provide a custom subscription store to:
 * - Pre-populate subscriptions on first connection
 * - Persist subscriptions across app restarts
 * - Synchronize subscriptions with external state
 *
 * ```kotlin
 * // Pre-populate subscriptions
 * val customStore = hashMapOf(
 *     "orders/updates" to TopicTypeConfig(
 *         messageType = OrderUpdate::class.java,
 *         qosLevel = QOSLevel.QOS_1
 *     ),
 *     "rider/location" to TopicTypeConfig(
 *         messageType = RiderLocation::class.java,
 *         qosLevel = QOSLevel.QOS_0
 *     )
 * )
 *
 * val config = AutoSubscriptionConfig(
 *     enabled = true,
 *     subscriptionStore = customStore
 * )
 * ```
 *
 * @property enabled Whether auto-subscription is enabled (default: false)
 * @property subscribeCommandRetryPolicy Retry policy for failed resubscription attempts
 * @property subscribeCommandTimeout Timeout for each resubscription attempt in milliseconds
 * @property subscriptionStore Optional custom subscription store for pre-populating or persisting subscriptions
 */
data class AutoSubscriptionConfig(
    @Expose val enabled: Boolean = false,
    @Expose val subscribeCommandRetryPolicy: RetryPolicy = RetryPolicy.none(),
    @Expose val subscribeCommandTimeout: Long = 60_000L,
    @Expose val subscriptionStore: HashMap<String, TopicTypeConfig<*>>? = null
) : Serializable
