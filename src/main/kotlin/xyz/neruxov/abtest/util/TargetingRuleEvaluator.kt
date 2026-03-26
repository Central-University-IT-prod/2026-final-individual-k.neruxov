package xyz.neruxov.abtest.util

import org.apache.commons.jexl3.JexlBuilder
import org.apache.commons.jexl3.JexlExpression
import org.apache.commons.jexl3.MapContext
import xyz.neruxov.abtest.web.exception.base.InvalidBodyException

object TargetingRuleEvaluator {
    private val engine =
        JexlBuilder()
            .silent(false)
            .strict(false)
            .create()

    class CompiledTargetingRule internal constructor(
        private val expression: JexlExpression?,
        val hasRule: Boolean,
    ) {
        fun matches(
            attributes: Map<String, Any>?,
        ): Boolean {
            val jexlExpression = expression ?: return true
            return runCatching {
                jexlExpression.evaluate(MapContext(attributes ?: emptyMap())) as? Boolean ?: false
            }.getOrDefault(false)
        }

        companion object {
            fun noRule(): CompiledTargetingRule =
                CompiledTargetingRule(
                    expression = null,
                    hasRule = false,
                )
        }
    }

    fun matches(
        rule: String?,
        attributes: Map<String, Any>?,
    ): Boolean =
        runCatching {
            compile(rule).matches(attributes)
        }.getOrDefault(false)

    fun compile(
        rule: String?,
    ): CompiledTargetingRule {
        if (rule.isNullOrBlank()) {
            return CompiledTargetingRule.noRule()
        }

        val expression =
            runCatching {
                engine.createExpression(normalize(rule))
            }.getOrElse { error ->
                throw InvalidBodyException(error.message ?: "segment has invalid DSL syntax")
            }

        return CompiledTargetingRule(
            expression = expression,
            hasRule = true,
        )
    }

    private val NOT_IN = Regex("\\bNOT\\s+IN\\b", RegexOption.IGNORE_CASE)
    private val NOT_EXPR = Regex("(?i)\\bNOT\\b\\s+(?!\\()(.+?)(?=\\s+AND\\b|\\s+OR\\b|\\)|$)")
    private val AND = Regex("\\bAND\\b", RegexOption.IGNORE_CASE)
    private val OR = Regex("\\bOR\\b", RegexOption.IGNORE_CASE)
    private val IN = Regex("\\bIN\\b", RegexOption.IGNORE_CASE)

    internal fun normalize(
        dsl: String,
    ): String =
        dsl
            .replace(NOT_IN, "!~")
            .replace(NOT_EXPR) { "!(${it.groupValues[1].trim()})" }
            .replace(AND, "&&")
            .replace(OR, "||")
            .replace(IN, "=~")
}
