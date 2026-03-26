package xyz.neruxov.abtest.data.metric.repository

import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.JpaSpecificationExecutor
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.data.rest.core.annotation.RepositoryRestResource
import xyz.neruxov.abtest.data.metric.dao.MetricEntity
import xyz.neruxov.abtest.data.metric.enum.MetricStatus
import java.util.UUID

@RepositoryRestResource(exported = false)
interface MetricRepository :
    JpaRepository<MetricEntity, UUID>,
    JpaSpecificationExecutor<MetricEntity> {
    fun findByKeyIgnoreCase(
        key: String,
    ): MetricEntity?

    fun existsByKeyIgnoreCase(
        key: String,
    ): Boolean

    fun findAllByKeyIn(
        keys: Collection<String>,
    ): List<MetricEntity>

    @Query("select m from MetricEntity m where lower(m.key) in :keys")
    fun findAllByKeyLowercaseIn(
        @Param("keys") keys: Collection<String>,
    ): List<MetricEntity>

    @Query(
        value = """
            select exists(
                select 1
                from metrics m
                where m.status = 'ACTIVE'
                  and (
                      lower(m.event_type_key) = lower(:eventTypeKey)
                      or lower(coalesce(m.aggregation_options ->> 'denominatorEventTypeKey', '')) = lower(:eventTypeKey)
                  )
            )
        """,
        nativeQuery = true,
    )
    fun existsActiveReferenceToEventTypeKey(
        @Param("eventTypeKey") eventTypeKey: String,
    ): Boolean

    fun findAllByStatus(
        status: MetricStatus,
        pageable: Pageable,
    ): Page<MetricEntity>
}
