package xyz.neruxov.abtest.data.learning.repository

import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.JpaSpecificationExecutor
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.data.rest.core.annotation.RepositoryRestResource
import xyz.neruxov.abtest.data.learning.dao.LearningEntity
import java.time.Instant
import java.util.UUID

@RepositoryRestResource(exported = false)
interface LearningRepository :
    JpaRepository<LearningEntity, UUID>,
    JpaSpecificationExecutor<LearningEntity> {
    fun findByExperimentId(
        experimentId: UUID,
    ): LearningEntity?

    fun existsByExperimentId(
        experimentId: UUID,
    ): Boolean

    @Query(
        value = """
            select l.*
            from learnings l
            join experiments e on e.id = l.experiment_id
            where (cast(:q as text) is null or (
                    lower(e.name) like concat('%', lower(:q), '%')
                    or lower(l.hypothesis) like concat('%', lower(:q), '%')
                    or lower(l.notes) like concat('%', lower(:q), '%')
                    or exists (
                        select 1
                        from jsonb_array_elements_text(l.tags) as tag_value
                        where lower(tag_value) like concat('%', lower(:q), '%')
                    )
                ))
              and (cast(:flagKey as text) is null or lower(e.flag_key) = lower(:flagKey))
              and (cast(:ownerUserId as uuid) is null or e.created_by_id = :ownerUserId)
              and (cast(:outcome as text) is null or e.outcome = :outcome)
              and (cast(:primaryMetricKey as text) is null or exists (
                    select 1
                    from experiment_metrics em
                    where em.experiment_id = e.id
                      and em.is_primary = true
                      and lower(em.metric_key) = lower(:primaryMetricKey)
                ))
              and (cast(:tag as text) is null or exists (
                    select 1
                    from jsonb_array_elements_text(l.tags) as tag_filter
                    where lower(tag_filter) = lower(:tag)
                ))
              and (cast(:fromDateTime as timestamp) is null or l.created_at >= :fromDateTime)
              and (cast(:toDateTime as timestamp) is null or l.created_at < :toDateTime)
            order by l.updated_at desc
        """,
        countQuery = """
            select count(*)
            from learnings l
            join experiments e on e.id = l.experiment_id
            where (cast(:q as text) is null or (
                    lower(e.name) like concat('%', lower(:q), '%')
                    or lower(l.hypothesis) like concat('%', lower(:q), '%')
                    or lower(l.notes) like concat('%', lower(:q), '%')
                    or exists (
                        select 1
                        from jsonb_array_elements_text(l.tags) as tag_value
                        where lower(tag_value) like concat('%', lower(:q), '%')
                    )
                ))
              and (cast(:flagKey as text) is null or lower(e.flag_key) = lower(:flagKey))
              and (cast(:ownerUserId as uuid) is null or e.created_by_id = :ownerUserId)
              and (cast(:outcome as text) is null or e.outcome = :outcome)
              and (cast(:primaryMetricKey as text) is null or exists (
                    select 1
                    from experiment_metrics em
                    where em.experiment_id = e.id
                      and em.is_primary = true
                      and lower(em.metric_key) = lower(:primaryMetricKey)
                ))
              and (cast(:tag as text) is null or exists (
                    select 1
                    from jsonb_array_elements_text(l.tags) as tag_filter
                    where lower(tag_filter) = lower(:tag)
                ))
              and (cast(:fromDateTime as timestamp) is null or l.created_at >= :fromDateTime)
              and (cast(:toDateTime as timestamp) is null or l.created_at < :toDateTime)
        """,
        nativeQuery = true,
    )
    fun search(
        @Param("q") q: String?,
        @Param("flagKey") flagKey: String?,
        @Param("ownerUserId") ownerUserId: UUID?,
        @Param("outcome") outcome: String?,
        @Param("primaryMetricKey") primaryMetricKey: String?,
        @Param("tag") tag: String?,
        @Param("fromDateTime") fromDateTime: Instant?,
        @Param("toDateTime") toDateTime: Instant?,
        pageable: Pageable,
    ): Page<LearningEntity>
}
