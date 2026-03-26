package xyz.neruxov.abtest.data.featureflag.enum

import xyz.neruxov.abtest.api.model.FeatureFlagType

enum class FeatureFlagValueType {
    STRING,
    NUMBER,
    BOOLEAN,
}

fun FeatureFlagValueType.toApiType(): FeatureFlagType =
    when (this) {
        FeatureFlagValueType.STRING -> FeatureFlagType.STRING
        FeatureFlagValueType.NUMBER -> FeatureFlagType.NUMBER
        FeatureFlagValueType.BOOLEAN -> FeatureFlagType.BOOLEAN
    }

fun FeatureFlagType.toInternalType(): FeatureFlagValueType =
    when (this) {
        FeatureFlagType.STRING -> FeatureFlagValueType.STRING
        FeatureFlagType.NUMBER -> FeatureFlagValueType.NUMBER
        FeatureFlagType.BOOLEAN -> FeatureFlagValueType.BOOLEAN
    }
