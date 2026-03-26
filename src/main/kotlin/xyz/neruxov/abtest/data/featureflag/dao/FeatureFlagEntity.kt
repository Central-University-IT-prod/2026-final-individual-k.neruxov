package xyz.neruxov.abtest.data.featureflag.dao

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.Id
import jakarta.persistence.PrePersist
import jakarta.persistence.PreUpdate
import jakarta.persistence.Table
import xyz.neruxov.abtest.api.model.FeatureFlagType
import xyz.neruxov.abtest.data.featureflag.enum.FeatureFlagValueType
import xyz.neruxov.abtest.data.featureflag.enum.toApiType
import xyz.neruxov.abtest.data.featureflag.model.FeatureFlagModel
import xyz.neruxov.abtest.data.featureflag.model.serializeFlagValue
import xyz.neruxov.abtest.util.model.EntityConverter
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "feature_flags")
data class FeatureFlagEntity(
    @Id
    @GeneratedValue
    val id: UUID? = null,
    @Column(unique = true, nullable = false)
    val key: String,
    @Column(nullable = true)
    val description: String?,
    @Enumerated(EnumType.STRING)
    @Column(name = "value_type", nullable = false)
    val valueType: FeatureFlagValueType,
    @Column(name = "default_value", nullable = false)
    val defaultValue: String,
    @Column(name = "created_at", nullable = false)
    var createdAt: Instant = Instant.now(),
    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant = Instant.now(),
) {
    @PrePersist
    fun prePersist() {
        val now = Instant.now()
        createdAt = now
        updatedAt = now
    }

    @PreUpdate
    fun preUpdate() {
        updatedAt = Instant.now()
    }

    companion object : EntityConverter<FeatureFlagModel, FeatureFlagEntity> {
        override fun FeatureFlagEntity.asModel() =
            FeatureFlagModel(
                id = id,
                key = key,
                description = description,
                valueType = valueType,
                defaultValue = parseDefaultValue(valueType.toApiType(), defaultValue),
                createdAt = createdAt,
                updatedAt = updatedAt,
            )

        override fun FeatureFlagModel.asEntity() =
            FeatureFlagEntity(
                id = id,
                key = key,
                description = description,
                valueType = valueType,
                defaultValue = serializeDefaultValue(defaultValue),
                createdAt = createdAt,
                updatedAt = updatedAt,
            )
    }
}

private fun parseDefaultValue(
    type: FeatureFlagType,
    value: String,
): Any =
    when (type) {
        FeatureFlagType.STRING -> value
        FeatureFlagType.NUMBER -> value.toBigDecimal()
        FeatureFlagType.BOOLEAN -> value.toBooleanStrict()
    }

private fun serializeDefaultValue(
    value: Any,
): String =
    when (value) {
        is String,
        is Number,
        is Boolean,
        -> serializeFlagValue(value)

        else -> error("Unsupported default value type: ${value::class.simpleName}")
    }
