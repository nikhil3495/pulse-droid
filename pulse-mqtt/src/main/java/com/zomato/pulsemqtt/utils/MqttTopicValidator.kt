package com.zomato.pulsemqtt.utils

import com.zomato.pulsemqtt.data.ValidationResult

object MqttTopicValidator {
    private val INVALID_PUBLISH_CHARS = listOf('#', '+', '\u0000')
    private val INVALID_SUBSCRIBE_SINGLE_LEVEL = listOf('\u0000')
    private const val MAX_TOPIC_LENGTH = 65535

    fun validatePublishTopics(topics: List<String>): ValidationResult {
        if (topics.isEmpty()) {
            return ValidationResult.Invalid("Topic list cannot be empty")
        }
        for (topic in topics) {
            when {
                topic.isEmpty() ->
                    return ValidationResult.Invalid("Topic cannot be empty")

                topic.length > MAX_TOPIC_LENGTH ->
                    return ValidationResult.Invalid("Topic '$topic' exceeds maximum length")

                topic.any { it in INVALID_PUBLISH_CHARS } ->
                    return ValidationResult.Invalid("Topic '$topic' contains invalid characters for publish")

                topic.startsWith("\$") ->
                    return ValidationResult.Invalid("Topic '$topic': System topics not allowed")

                topic.contains("//") ->
                    return ValidationResult.Invalid("Topic '$topic':  contains empty levels")

                else -> return ValidationResult.Valid
            }
        }
        return ValidationResult.Valid
    }

    fun validateSubscribeTopics(topics: List<String>): ValidationResult {
        if (topics.isEmpty()) {
            return ValidationResult.Invalid("Topic list cannot be empty")
        }
        for (topic in topics) {
            when {
                topic.isEmpty() ->
                    return ValidationResult.Invalid("Topic cannot be empty")
                topic.length > MAX_TOPIC_LENGTH ->
                    return ValidationResult.Invalid("Topic '$topic' exceeds maximum length")
                topic.any { it in INVALID_SUBSCRIBE_SINGLE_LEVEL } ->
                    return ValidationResult.Invalid("Topic '$topic' contains invalid characters")
                topic.contains("#") && !topic.endsWith("#") ->
                    return ValidationResult.Invalid("Topic '$topic': Multi-level wildcard '#' must be last character")
                topic.contains("#") && topic.indexOf("#") != topic.lastIndexOf("#") ->
                    return ValidationResult.Invalid("Topic '$topic': Only one multi-level wildcard '#' allowed")
                topic.startsWith("\$") ->
                    return ValidationResult.Invalid("Topic '$topic': System topics not allowed")
            }
        }
        return ValidationResult.Valid
    }
}
