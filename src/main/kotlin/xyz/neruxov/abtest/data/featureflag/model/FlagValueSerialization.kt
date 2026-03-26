package xyz.neruxov.abtest.data.featureflag.model

import xyz.neruxov.abtest.data.featureflag.enum.FeatureFlagValueType

fun serializeFlagValue(
    value: Any,
): String =
    value.toString()

fun deserializeFlagValue(
    payload: String,
    valueType: FeatureFlagValueType,
): Any =
    when (valueType) {
        FeatureFlagValueType.STRING -> payload
        FeatureFlagValueType.NUMBER -> payload.toBigDecimal()
        FeatureFlagValueType.BOOLEAN -> payload.toBooleanStrict()
    }
