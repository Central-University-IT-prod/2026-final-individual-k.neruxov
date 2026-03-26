package xyz.neruxov.abtest.data.readiness.repository

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository

@Repository
class ReadinessRepository(
    private val jdbcTemplate: JdbcTemplate,
) {
    fun findExistingTables(): Set<String> =
        jdbcTemplate
            .queryForList(
                """
                select table_name
                from information_schema.tables
                where table_schema = current_schema()
                  and table_type = 'BASE TABLE'
                """.trimIndent(),
                String::class.java,
            ).asSequence()
            .map { it.lowercase() }
            .toSet()
}
