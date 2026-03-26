package xyz.neruxov.abtest.data.decision.repository

import org.springframework.jdbc.core.BatchPreparedStatementSetter
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.sql.Timestamp
import java.sql.Types
import java.time.Instant
import java.util.UUID

@Repository
class DecisionWriteRepository(
    private val jdbcTemplate: JdbcTemplate,
) {
    fun insertBatch(
        rows: List<DecisionWriteRow>,
    ) {
        if (rows.isEmpty()) {
            return
        }

        jdbcTemplate.batchUpdate(
            """
            insert into decisions (
                id,
                subject_id,
                flag_key,
                value,
                experiment_id,
                variant_name,
                attributes,
                created_at
            )
            values (?, ?, ?, ?, ?, ?, CAST(? AS jsonb), ?)
            """.trimIndent(),
            object : BatchPreparedStatementSetter {
                override fun setValues(
                    ps: java.sql.PreparedStatement,
                    i: Int,
                ) {
                    val row = rows[i]
                    ps.setObject(1, row.decisionId)
                    ps.setString(2, row.subjectId)
                    ps.setString(3, row.flagKey)
                    ps.setString(4, row.value)
                    ps.setObject(5, row.experimentId)
                    ps.setString(6, row.variantName)
                    ps.setObject(7, row.attributesPayload, Types.OTHER)
                    ps.setTimestamp(8, Timestamp.from(row.createdAt))
                }

                override fun getBatchSize(): Int =
                    rows.size
            },
        )
    }
}

data class DecisionWriteRow(
    val decisionId: UUID,
    val subjectId: String,
    val flagKey: String,
    val value: String,
    val experimentId: UUID?,
    val variantName: String?,
    val attributesPayload: String?,
    val createdAt: Instant = Instant.now(),
)
