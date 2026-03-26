package xyz.neruxov.abtest.data.featureflag.model

import xyz.neruxov.abtest.api.model.FeatureFlag
import xyz.neruxov.abtest.data.featureflag.enum.FeatureFlagValueType
import xyz.neruxov.abtest.data.featureflag.enum.toApiType
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.UUID

data class FeatureFlagModel(
    val id: UUID? = null,
    val key: String,
    val description: String?,
    val valueType: FeatureFlagValueType,
    val defaultValue: Any,
    val createdAt: Instant = Instant.now(),
    val updatedAt: Instant = Instant.now(),
)

fun FeatureFlagModel.toDto() =
    FeatureFlag(
        id = this.id!!,
        key = this.key,
        description = this.description,
        valueType = this.valueType.toApiType(),
        defaultValue = this.defaultValue,
        createdAt = OffsetDateTime.ofInstant(this.createdAt, ZoneOffset.UTC),
        updatedAt = OffsetDateTime.ofInstant(this.updatedAt, ZoneOffset.UTC),
    )
