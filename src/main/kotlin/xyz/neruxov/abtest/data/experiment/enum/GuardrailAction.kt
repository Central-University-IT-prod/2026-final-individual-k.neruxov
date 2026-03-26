package xyz.neruxov.abtest.data.experiment.enum

import xyz.neruxov.abtest.api.model.GuardrailAction as ApiGuardrailAction

enum class GuardrailAction {
    PAUSE,
    ROLLBACK_TO_CONTROL,
}

fun GuardrailAction.toApiAction(): ApiGuardrailAction =
    ApiGuardrailAction.valueOf(name)

fun ApiGuardrailAction.toInternalAction(): GuardrailAction =
    GuardrailAction.valueOf(value)
