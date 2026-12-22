package com.rateflow.data.backup

import com.rateflow.data.repository.RateFlowRepository
import com.rateflow.domain.model.AutomationRuleDefinition
import com.rateflow.domain.model.CalculationInputField
import com.rateflow.domain.model.CalculationRuleDefinition
import com.rateflow.domain.model.ConversationType
import com.rateflow.domain.model.DestinationConversation
import com.rateflow.domain.model.FixedDecimal
import com.rateflow.domain.model.KeywordMatchMode
import com.rateflow.domain.model.MessageTemplate
import com.rateflow.domain.model.MonitoredConversation
import com.rateflow.domain.model.TransactionIdentificationMethod
import com.rateflow.domain.model.TransactionType
import java.nio.ByteBuffer
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

class RateFlowBackupManager(
    private val repository: RateFlowRepository,
) {
    suspend fun createEncryptedBackup(passphrase: String, createdAtEpochMillis: Long): String {
        validatePassphrase(passphrase)
        val backup = RateFlowBackup(
            createdAtEpochMillis = createdAtEpochMillis,
            settings = repository.getSettings().filterKeys { it !in DEVICE_BOUND_SETTINGS },
            conversations = repository.getConversations().map(ConversationBackup::from),
            destinations = repository.getDestinationConversations().map(DestinationBackup::from),
            calculationRules = repository.getCalculationRules().map(CalculationRuleBackup::from),
            templates = repository.getTemplates().map(TemplateBackup::from),
            automationRules = repository.getAutomationRules().map(AutomationRuleBackup::from),
        )
        return encrypt(json.encodeToString(RateFlowBackup.serializer(), backup), passphrase)
    }

    suspend fun restoreEncryptedBackup(payload: String, passphrase: String, restoredAtEpochMillis: Long) {
        validatePassphrase(passphrase)
        val backup = json.decodeFromString(RateFlowBackup.serializer(), decrypt(payload, passphrase))
        require(backup.schemaVersion == BACKUP_SCHEMA_VERSION) { "Unsupported backup schema version ${backup.schemaVersion}." }
        require(backup.calculationRules.none { it.isDemonstration } && backup.templates.none { it.isDemonstration }) {
            "Backup contains unsupported legacy configuration."
        }
        backup.settings.filterKeys { it !in DEVICE_BOUND_SETTINGS }.forEach { (key, value) ->
            repository.putSetting(key, value, restoredAtEpochMillis)
        }
        backup.conversations.forEach { repository.upsertConversation(it.toDomain().copy(isEnabled = false)) }
        backup.destinations.forEach { repository.upsertDestinationConversation(it.toDomain().copy(isActive = false)) }
        backup.calculationRules.forEach { repository.saveCalculationRule(it.toDomain(), restoredAtEpochMillis) }
        backup.templates.forEach { repository.saveTemplate(it.toDomain()) }
        backup.automationRules.forEach {
            repository.saveAutomationRule(it.toDomain().copy(isActive = false), restoredAtEpochMillis)
        }
    }

    private fun encrypt(plaintext: String, passphrase: String): String {
        val salt = ByteArray(SALT_BYTES).also(secureRandom::nextBytes)
        val iv = ByteArray(IV_BYTES).also(secureRandom::nextBytes)
        val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, deriveKey(passphrase, salt), GCMParameterSpec(128, iv))
        val ciphertext = cipher.doFinal(plaintext.encodeToByteArray())
        val packed = ByteBuffer.allocate(salt.size + iv.size + ciphertext.size)
            .put(salt)
            .put(iv)
            .put(ciphertext)
            .array()
        return BACKUP_PREFIX + Base64.getEncoder().encodeToString(packed)
    }

    private fun decrypt(payload: String, passphrase: String): String {
        require(payload.startsWith(BACKUP_PREFIX)) { "Not a RateFlow encrypted backup." }
        val packed = Base64.getDecoder().decode(payload.removePrefix(BACKUP_PREFIX))
        require(packed.size > SALT_BYTES + IV_BYTES) { "Backup payload is malformed." }
        val buffer = ByteBuffer.wrap(packed)
        val salt = ByteArray(SALT_BYTES).also(buffer::get)
        val iv = ByteArray(IV_BYTES).also(buffer::get)
        val ciphertext = ByteArray(buffer.remaining()).also(buffer::get)
        val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, deriveKey(passphrase, salt), GCMParameterSpec(128, iv))
        return cipher.doFinal(ciphertext).decodeToString()
    }

    private fun deriveKey(passphrase: String, salt: ByteArray): SecretKeySpec {
        val specification = PBEKeySpec(passphrase.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_BITS)
        return try {
            val encoded = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(specification).encoded
            SecretKeySpec(encoded, "AES")
        } finally {
            specification.clearPassword()
        }
    }

    private fun validatePassphrase(passphrase: String) {
        require(passphrase.length >= MINIMUM_PASSPHRASE_LENGTH) {
            "Backup passphrase must contain at least $MINIMUM_PASSPHRASE_LENGTH characters."
        }
    }

    private companion object {
        const val BACKUP_PREFIX = "RFBACKUP1:"
        const val BACKUP_SCHEMA_VERSION = 1
        const val SALT_BYTES = 16
        const val IV_BYTES = 12
        const val PBKDF2_ITERATIONS = 120_000
        const val KEY_BITS = 256
        const val MINIMUM_PASSPHRASE_LENGTH = 8
        const val CIPHER_TRANSFORMATION = "AES/GCM/NoPadding"
        val DEVICE_BOUND_SETTINGS = setOf("authorized_device_id", "authorized_whatsapp_package", "authorization_error")
        val secureRandom = SecureRandom()
        val json = Json { ignoreUnknownKeys = false; encodeDefaults = true }
    }
}

@Serializable
private data class RateFlowBackup(
    val schemaVersion: Int = 1,
    val createdAtEpochMillis: Long,
    val settings: Map<String, String>,
    val conversations: List<ConversationBackup>,
    val destinations: List<DestinationBackup>,
    val calculationRules: List<CalculationRuleBackup>,
    val templates: List<TemplateBackup>,
    val automationRules: List<AutomationRuleBackup>,
)

@Serializable
private data class ConversationBackup(
    val id: String,
    val displayName: String,
    val type: String,
    val defaultTransactionType: String?,
) {
    fun toDomain() = MonitoredConversation(id, displayName, type.toConversationType(), false, defaultTransactionType.toTransactionTypeOrNull(), null)

    companion object {
        fun from(value: MonitoredConversation) = ConversationBackup(value.id, value.displayName, value.type.name, value.defaultTransactionType?.name)
    }
}

@Serializable
private data class DestinationBackup(val id: String, val label: String, val displayName: String, val type: String) {
    fun toDomain() = DestinationConversation(id, label, displayName, type.toConversationType(), false, null)

    companion object {
        fun from(value: DestinationConversation) = DestinationBackup(value.id, value.label, value.displayName, value.type.name)
    }
}

@Serializable
private data class CalculationRuleBackup(
    val id: String,
    val name: String,
    val transactionType: String,
    val factor: String,
    val decimalPrecision: Int,
    val roundingMode: String,
    val version: Int,
    val isActive: Boolean,
    val isDemonstration: Boolean,
) {
    fun toDomain() = CalculationRuleDefinition(
        id, name, transactionType.toTransactionType(), FixedDecimal.parse(factor), decimalPrecision,
        roundingMode, version, isActive, isDemonstration,
    )

    companion object {
        fun from(value: CalculationRuleDefinition) = CalculationRuleBackup(
            value.id, value.name, value.transactionType.name, value.adjustment.toPlainString(),
            value.decimalPrecision, value.roundingMode, value.version, value.isActive, value.isDemonstration,
        )
    }
}

@Serializable
private data class TemplateBackup(
    val id: String,
    val name: String,
    val transactionType: String,
    val content: String,
    val isActive: Boolean,
    val version: Int,
    val isDemonstration: Boolean,
) {
    fun toDomain() = MessageTemplate(id, name, transactionType.toTransactionType(), content, isActive, version, isDemonstration)

    companion object {
        fun from(value: MessageTemplate) = TemplateBackup(
            value.id, value.name, value.transactionType.name, value.content, value.isActive, value.version, value.isDemonstration,
        )
    }
}

@Serializable
private data class AutomationRuleBackup(
    val id: String,
    val name: String,
    val sourceConversationId: String?,
    val includeKeywords: List<String>,
    val excludeKeywords: List<String>,
    val keywordMatchMode: String,
    val contentRegex: String?,
    val ftsLabels: List<String>,
    val gsRateLabels: List<String>,
    val calculationInputField: String,
    val transactionIdentificationMethod: String,
    val calculationRuleId: String,
    val templateId: String,
    val destinationConversationId: String?,
    val priority: Int,
    val version: Int,
    val stripTokens: List<String> = emptyList(),
    val minimumInputValue: String? = null,
    val maximumInputValue: String? = null,
) {
    fun toDomain() = AutomationRuleDefinition(
        id, name, false, sourceConversationId, includeKeywords, excludeKeywords,
        keywordMatchMode.toKeywordMatchMode(), contentRegex, ftsLabels, gsRateLabels,
        calculationInputField.toCalculationInputField(), transactionIdentificationMethod.toIdentificationMethod(),
        calculationRuleId, templateId, destinationConversationId, priority, version,
        stripTokens, minimumInputValue?.let(FixedDecimal::parse), maximumInputValue?.let(FixedDecimal::parse),
    )

    companion object {
        fun from(value: AutomationRuleDefinition) = AutomationRuleBackup(
            value.id, value.name, value.sourceConversationId, value.includeKeywords, value.excludeKeywords,
            value.keywordMatchMode.name, value.contentRegex, value.ftsLabels, value.gsRateLabels,
            value.calculationInputField.name, value.transactionIdentificationMethod.name,
            value.calculationRuleId, value.templateId, value.destinationConversationId, value.priority, value.version,
            value.stripTokens, value.minimumInputValue?.toPlainString(), value.maximumInputValue?.toPlainString(),
        )
    }
}

private fun String.toConversationType(): ConversationType =
    ConversationType.entries.firstOrNull { it.name == this } ?: ConversationType.UNKNOWN

private fun String.toTransactionType(): TransactionType =
    TransactionType.entries.firstOrNull { it.name == this } ?: TransactionType.UNKNOWN

private fun String?.toTransactionTypeOrNull(): TransactionType? =
    this?.let { value -> TransactionType.entries.firstOrNull { it.name == value } }

private fun String.toKeywordMatchMode(): KeywordMatchMode =
    KeywordMatchMode.entries.firstOrNull { it.name == this } ?: KeywordMatchMode.ANY

private fun String.toCalculationInputField(): CalculationInputField =
    CalculationInputField.entries.firstOrNull { it.name == this } ?: CalculationInputField.FTS

private fun String.toIdentificationMethod(): TransactionIdentificationMethod =
    TransactionIdentificationMethod.entries.firstOrNull { it.name == this }
        ?: TransactionIdentificationMethod.KEYWORD_THEN_SOURCE_DEFAULT