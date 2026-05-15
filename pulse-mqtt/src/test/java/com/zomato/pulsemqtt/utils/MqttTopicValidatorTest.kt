package com.zomato.pulsemqtt.utils

import com.zomato.pulsemqtt.data.ValidationResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MqttTopicValidatorTest {

    // ══════════════════════════════════════════════
    // validatePublishTopics
    // ══════════════════════════════════════════════

    // ── Valid publish topics ──────────────────────

    @Test
    fun `validatePublishTopics returns Valid for single valid topic`() {
        val result = MqttTopicValidator.validatePublishTopics(listOf("home/temperature"))
        assertTrue(result is ValidationResult.Valid)
    }

    @Test
    fun `validatePublishTopics returns Valid for topic with multiple levels`() {
        val result = MqttTopicValidator.validatePublishTopics(listOf("home/livingroom/temperature"))
        assertTrue(result is ValidationResult.Valid)
    }

    @Test
    fun `validatePublishTopics returns Valid for single word topic`() {
        val result = MqttTopicValidator.validatePublishTopics(listOf("temperature"))
        assertTrue(result is ValidationResult.Valid)
    }

    // ── Empty list / empty topic ─────────────────

    @Test
    fun `validatePublishTopics returns Invalid for empty topic list`() {
        val result = MqttTopicValidator.validatePublishTopics(emptyList())
        assertTrue(result is ValidationResult.Invalid)
        val reason = (result as ValidationResult.Invalid).reason
        assertEquals("Topic list cannot be empty", reason)
    }

    @Test
    fun `validatePublishTopics returns Invalid for empty topic string`() {
        val result = MqttTopicValidator.validatePublishTopics(listOf(""))
        assertTrue(result is ValidationResult.Invalid)
        val reason = (result as ValidationResult.Invalid).reason
        assertEquals("Topic cannot be empty", reason)
    }

    // ── Max length ───────────────────────────────

    @Test
    fun `validatePublishTopics returns Invalid when topic exceeds max length`() {
        val longTopic = "a".repeat(65536)
        val result = MqttTopicValidator.validatePublishTopics(listOf(longTopic))
        assertTrue(result is ValidationResult.Invalid)
        val reason = (result as ValidationResult.Invalid).reason
        assertTrue(reason.contains("exceeds maximum length"))
    }

    @Test
    fun `validatePublishTopics returns Valid when topic is exactly at max length`() {
        val maxTopic = "a".repeat(65535)
        val result = MqttTopicValidator.validatePublishTopics(listOf(maxTopic))
        assertTrue(result is ValidationResult.Valid)
    }

    // ── Invalid characters for publish ───────────

    @Test
    fun `validatePublishTopics returns Invalid for topic containing hash wildcard`() {
        val result = MqttTopicValidator.validatePublishTopics(listOf("home/#"))
        assertTrue(result is ValidationResult.Invalid)
        val reason = (result as ValidationResult.Invalid).reason
        assertTrue(reason.contains("invalid characters for publish"))
    }

    @Test
    fun `validatePublishTopics returns Invalid for topic containing plus wildcard`() {
        val result = MqttTopicValidator.validatePublishTopics(listOf("home/+/temperature"))
        assertTrue(result is ValidationResult.Invalid)
        val reason = (result as ValidationResult.Invalid).reason
        assertTrue(reason.contains("invalid characters for publish"))
    }

    @Test
    fun `validatePublishTopics returns Invalid for topic containing null character`() {
        val result = MqttTopicValidator.validatePublishTopics(listOf("home/\u0000/temp"))
        assertTrue(result is ValidationResult.Invalid)
        val reason = (result as ValidationResult.Invalid).reason
        assertTrue(reason.contains("invalid characters for publish"))
    }

    // ── System topics ────────────────────────────

    @Test
    fun `validatePublishTopics returns Invalid for system topic starting with dollar sign`() {
        val result = MqttTopicValidator.validatePublishTopics(listOf("\$SYS/broker/uptime"))
        assertTrue(result is ValidationResult.Invalid)
        val reason = (result as ValidationResult.Invalid).reason
        assertTrue(reason.contains("System topics not allowed"))
    }

    // ── Empty levels ─────────────────────────────

    @Test
    fun `validatePublishTopics returns Invalid for topic with empty levels (double slash)`() {
        val result = MqttTopicValidator.validatePublishTopics(listOf("home//temperature"))
        assertTrue(result is ValidationResult.Invalid)
        val reason = (result as ValidationResult.Invalid).reason
        assertTrue(reason.contains("contains empty levels"))
    }

    // ══════════════════════════════════════════════
    // validateSubscribeTopics
    // ══════════════════════════════════════════════

    // ── Valid subscribe topics ────────────────────

    @Test
    fun `validateSubscribeTopics returns Valid for single valid topic`() {
        val result = MqttTopicValidator.validateSubscribeTopics(listOf("home/temperature"))
        assertTrue(result is ValidationResult.Valid)
    }

    @Test
    fun `validateSubscribeTopics returns Valid for topic with multi-level wildcard at end`() {
        val result = MqttTopicValidator.validateSubscribeTopics(listOf("home/#"))
        assertTrue(result is ValidationResult.Valid)
    }

    @Test
    fun `validateSubscribeTopics returns Valid for topic with single-level wildcard`() {
        val result = MqttTopicValidator.validateSubscribeTopics(listOf("home/+/temperature"))
        assertTrue(result is ValidationResult.Valid)
    }

    @Test
    fun `validateSubscribeTopics returns Valid for standalone hash wildcard`() {
        val result = MqttTopicValidator.validateSubscribeTopics(listOf("#"))
        assertTrue(result is ValidationResult.Valid)
    }

    @Test
    fun `validateSubscribeTopics returns Valid for multiple valid topics`() {
        val result = MqttTopicValidator.validateSubscribeTopics(
            listOf("home/temperature", "office/humidity")
        )
        assertTrue(result is ValidationResult.Valid)
    }

    // ── Empty list / empty topic ─────────────────

    @Test
    fun `validateSubscribeTopics returns Invalid for empty topic list`() {
        val result = MqttTopicValidator.validateSubscribeTopics(emptyList())
        assertTrue(result is ValidationResult.Invalid)
        val reason = (result as ValidationResult.Invalid).reason
        assertEquals("Topic list cannot be empty", reason)
    }

    @Test
    fun `validateSubscribeTopics returns Invalid for empty topic string`() {
        val result = MqttTopicValidator.validateSubscribeTopics(listOf(""))
        assertTrue(result is ValidationResult.Invalid)
        val reason = (result as ValidationResult.Invalid).reason
        assertEquals("Topic cannot be empty", reason)
    }

    // ── Max length ───────────────────────────────

    @Test
    fun `validateSubscribeTopics returns Invalid when topic exceeds max length`() {
        val longTopic = "a".repeat(65536)
        val result = MqttTopicValidator.validateSubscribeTopics(listOf(longTopic))
        assertTrue(result is ValidationResult.Invalid)
        val reason = (result as ValidationResult.Invalid).reason
        assertTrue(reason.contains("exceeds maximum length"))
    }

    @Test
    fun `validateSubscribeTopics returns Valid when topic is exactly at max length`() {
        val maxTopic = "a".repeat(65535)
        val result = MqttTopicValidator.validateSubscribeTopics(listOf(maxTopic))
        assertTrue(result is ValidationResult.Valid)
    }

    // ── Invalid characters for subscribe ─────────

    @Test
    fun `validateSubscribeTopics returns Invalid for topic containing null character`() {
        val result = MqttTopicValidator.validateSubscribeTopics(listOf("home/\u0000/temp"))
        assertTrue(result is ValidationResult.Invalid)
        val reason = (result as ValidationResult.Invalid).reason
        assertTrue(reason.contains("invalid characters"))
    }

    // ── Multi-level wildcard placement ───────────

    @Test
    fun `validateSubscribeTopics returns Invalid when hash is not last character`() {
        val result = MqttTopicValidator.validateSubscribeTopics(listOf("home/#/temperature"))
        assertTrue(result is ValidationResult.Invalid)
        val reason = (result as ValidationResult.Invalid).reason
        assertTrue(reason.contains("Multi-level wildcard '#' must be last character"))
    }

    @Test
    fun `validateSubscribeTopics returns Invalid when multiple hash wildcards present`() {
        val result = MqttTopicValidator.validateSubscribeTopics(listOf("home/#/#"))
        assertTrue(result is ValidationResult.Invalid)
        val reason = (result as ValidationResult.Invalid).reason
        assertTrue(reason.contains("Only one multi-level wildcard"))
    }

    // ── System topics ────────────────────────────

    @Test
    fun `validateSubscribeTopics returns Invalid for system topic starting with dollar sign`() {
        val result = MqttTopicValidator.validateSubscribeTopics(listOf("\$SYS/broker/uptime"))
        assertTrue(result is ValidationResult.Invalid)
        val reason = (result as ValidationResult.Invalid).reason
        assertTrue(reason.contains("System topics not allowed"))
    }

    // ── Validation order (first invalid topic reported) ──

    @Test
    fun `validateSubscribeTopics returns Invalid for first invalid topic in list`() {
        val result = MqttTopicValidator.validateSubscribeTopics(listOf("", "valid/topic"))
        assertTrue(result is ValidationResult.Invalid)
        val reason = (result as ValidationResult.Invalid).reason
        assertEquals("Topic cannot be empty", reason)
    }
}
