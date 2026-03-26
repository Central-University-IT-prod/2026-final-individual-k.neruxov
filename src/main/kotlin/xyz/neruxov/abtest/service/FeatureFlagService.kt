package xyz.neruxov.abtest.service

import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Service
import xyz.neruxov.abtest.api.model.FeatureFlag
import xyz.neruxov.abtest.api.model.FeatureFlagPage
import xyz.neruxov.abtest.api.model.FeatureFlagType
import xyz.neruxov.abtest.data.featureflag.dao.FeatureFlagEntity.Companion.asEntity
import xyz.neruxov.abtest.data.featureflag.dao.FeatureFlagEntity.Companion.asModel
import xyz.neruxov.abtest.data.featureflag.enum.toApiType
import xyz.neruxov.abtest.data.featureflag.enum.toInternalType
import xyz.neruxov.abtest.data.featureflag.model.FeatureFlagModel
import xyz.neruxov.abtest.data.featureflag.model.toDto
import xyz.neruxov.abtest.data.featureflag.repository.FeatureFlagRepository
import xyz.neruxov.abtest.web.exception.base.ConflictException
import xyz.neruxov.abtest.web.exception.base.InvalidBodyException
import xyz.neruxov.abtest.web.exception.base.NotFoundException
import java.math.BigDecimal

@Service
class FeatureFlagService(
    private val featureFlagRepository: FeatureFlagRepository,
    private val decisionCacheService: DecisionCacheService,
) {
    fun list(
        page: Int,
        size: Int,
        keyPrefix: String?,
    ): FeatureFlagPage {
        val pageable = PageRequest.of(page, size)
        val normalizedPrefix = keyPrefix?.trim().orEmpty()
        val flagsPage =
            featureFlagRepository
                .findAllByKeyStartingWithIgnoreCase(normalizedPrefix, pageable)
                .map { it.asModel().toDto() }

        return FeatureFlagPage(
            content = flagsPage.content,
            page = page,
            propertySize = size,
            totalElements = flagsPage.totalElements,
            totalPages = flagsPage.totalPages,
            hasNext = flagsPage.hasNext(),
        )
    }

    fun create(
        key: String,
        description: String?,
        valueType: FeatureFlagType,
        defaultValue: Any?,
    ): FeatureFlag {
        if (featureFlagRepository.existsByKey(key)) {
            throw ConflictException("Feature flag with key '$key' already exists")
        }

        val typedValue = coerceDefaultValue(defaultValue, valueType)
        val entity =
            FeatureFlagModel(
                key = key,
                description = description,
                valueType = valueType.toInternalType(),
                defaultValue = typedValue,
            ).asEntity()

        val saved = featureFlagRepository.save(entity).asModel().toDto()
        decisionCacheService.evictAll()
        return saved
    }

    fun getByKey(
        key: String,
    ): FeatureFlag {
        val flag =
            featureFlagRepository.findByKeyIgnoreCase(key.trim())
                ?: throw NotFoundException("Feature flag not found")
        return flag.asModel().toDto()
    }

    fun patch(
        flagKey: String,
        defaultValue: Any?,
    ): FeatureFlag {
        val existing =
            featureFlagRepository.findByKeyIgnoreCase(flagKey.trim())
                ?: throw NotFoundException("Feature flag not found")
        val existingModel = existing.asModel()

        val typedValue =
            try {
                coerceDefaultValue(defaultValue, existingModel.valueType.toApiType())
            } catch (_: InvalidBodyException) {
                throw ConflictException("Default value type does not match existing feature flag type")
            }

        val updated = existingModel.copy(defaultValue = typedValue)
        val saved = featureFlagRepository.save(updated.asEntity()).asModel().toDto()
        decisionCacheService.evictAll()
        return saved
    }

    private fun coerceDefaultValue(
        rawValue: Any?,
        expectedType: FeatureFlagType,
    ): Any {
        val value = rawValue ?: throw InvalidBodyException("Default value must not be null")

        return when (expectedType) {
            FeatureFlagType.STRING -> coerceString(value, expectedType)
            FeatureFlagType.NUMBER -> coerceNumber(value, expectedType)
            FeatureFlagType.BOOLEAN -> coerceBoolean(value, expectedType)
        }
    }

    private fun coerceString(
        value: Any,
        expectedType: FeatureFlagType,
    ): String =
        value as? String ?: typeMismatch(expectedType)

    private fun coerceNumber(
        value: Any,
        expectedType: FeatureFlagType,
    ): BigDecimal {
        if (value is Number) {
            return value.toString().toBigDecimalOrNull() ?: typeMismatch(expectedType)
        }

        if (value is String) {
            return value.toBigDecimalOrNull() ?: typeMismatch(expectedType)
        }

        return typeMismatch(expectedType)
    }

    private fun coerceBoolean(
        value: Any,
        expectedType: FeatureFlagType,
    ): Boolean =
        value as? Boolean ?: typeMismatch(expectedType)

    private fun typeMismatch(
        expectedType: FeatureFlagType,
    ): Nothing =
        throw InvalidBodyException("Default value type does not match $expectedType")
}
