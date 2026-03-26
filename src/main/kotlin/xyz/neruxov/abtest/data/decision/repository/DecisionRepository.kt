package xyz.neruxov.abtest.data.decision.repository

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.data.rest.core.annotation.RepositoryRestResource
import xyz.neruxov.abtest.data.decision.dao.DecisionEntity
import java.time.Instant
import java.util.UUID

@RepositoryRestResource(exported = false)
interface DecisionRepository : JpaRepository<DecisionEntity, UUID> {
    @Query(
        value = """
            select
                e.event_type_key as eventTypeKey,
                e.attributed as attributed,
                cast(e.properties as text) as propertiesJson
            from events e
            join decisions d on d.id = e.decision_id
            where d.experiment_id = :experimentId
              and d.variant_name is not null
              and e.timestamp >= :from
              and e.timestamp < :to
        """,
        nativeQuery = true,
    )
    fun findExperimentEvents(
        @Param("experimentId") experimentId: UUID,
        @Param("from") from: Instant,
        @Param("to") to: Instant,
    ): List<ExperimentEventRow>

    @Query(
        value = """
            select
                d.id as decisionId,
                d.variant_name as variantName,
                d.subject_id as subjectId,
                e.timestamp as eventTimestamp,
                e.event_type_key as eventTypeKey,
                e.attributed as attributed,
                cast(e.properties as text) as propertiesJson
            from events e
            join decisions d on d.id = e.decision_id
            where d.experiment_id = :experimentId
              and d.variant_name is not null
              and e.timestamp >= :from
              and e.timestamp < :to
        """,
        nativeQuery = true,
    )
    fun findVariantEvents(
        @Param("experimentId") experimentId: UUID,
        @Param("from") from: Instant,
        @Param("to") to: Instant,
    ): List<VariantEventRow>

    @Query(
        value = """
            select
                d.variant_name as variantName,
                extract(
                    epoch from date_trunc(
                        case
                            when :interval = 'HOUR' then 'hour'
                            else 'day'
                        end,
                        e.timestamp
                    )
                )::bigint as bucketEpochSeconds,
                e.event_type_key as eventTypeKey,
                case when e.attributed then 1 else 0 end as attributedInt,
                cast(e.properties as text) as propertiesJson
            from events e
            join decisions d on d.id = e.decision_id
            where d.experiment_id = :experimentId
              and d.variant_name is not null
              and e.timestamp >= :from
              and e.timestamp < :to
            order by d.variant_name asc, bucketEpochSeconds asc
        """,
        nativeQuery = true,
    )
    fun findVariantBucketEvents(
        @Param("experimentId") experimentId: UUID,
        @Param("from") from: Instant,
        @Param("to") to: Instant,
        @Param("interval") interval: String,
    ): List<VariantBucketEventRow>

    @Query(
        value = """
            select
                d.variant_name as variantName,
                count(distinct d.subject_id) as subjectCount
            from events e
            join decisions d on d.id = e.decision_id
            where d.experiment_id = :experimentId
              and d.variant_name is not null
              and e.timestamp >= :from
              and e.timestamp < :to
            group by d.variant_name
        """,
        nativeQuery = true,
    )
    fun countDistinctSubjectsByVariant(
        @Param("experimentId") experimentId: UUID,
        @Param("from") from: Instant,
        @Param("to") to: Instant,
    ): List<VariantSubjectCountRow>

    @Query(
        value = """
            select count(distinct d.subject_id)
            from events e
            join decisions d on d.id = e.decision_id
            where d.experiment_id = :experimentId
              and d.variant_name is not null
              and e.timestamp >= :from
              and e.timestamp < :to
        """,
        nativeQuery = true,
    )
    fun countDistinctSubjects(
        @Param("experimentId") experimentId: UUID,
        @Param("from") from: Instant,
        @Param("to") to: Instant,
    ): Long

    @Query(
        value = """
            select distinct
                d.id as decisionId,
                cast(d.attributes as text) as attributesJson
            from events e
            join decisions d on d.id = e.decision_id
            where d.experiment_id = :experimentId
              and d.variant_name is not null
              and e.timestamp >= :from
              and e.timestamp < :to
        """,
        nativeQuery = true,
    )
    fun findSegmentCandidates(
        @Param("experimentId") experimentId: UUID,
        @Param("from") from: Instant,
        @Param("to") to: Instant,
    ): List<DecisionSegmentCandidateRow>

    @Query(
        value = """
            select
                d.id as decisionId,
                d.variant_name as variantName,
                d.subject_id as subjectId,
                e.timestamp as eventTimestamp,
                e.event_type_key as eventTypeKey,
                e.attributed as attributed,
                cast(e.properties as text) as propertiesJson
            from events e
            join decisions d on d.id = e.decision_id
            where d.experiment_id = :experimentId
              and d.variant_name is not null
              and d.id in (:decisionIds)
              and e.timestamp >= :from
              and e.timestamp < :to
        """,
        nativeQuery = true,
    )
    fun findVariantEventsByDecisionIds(
        @Param("experimentId") experimentId: UUID,
        @Param("decisionIds") decisionIds: Collection<UUID>,
        @Param("from") from: Instant,
        @Param("to") to: Instant,
    ): List<VariantEventRow>

    @Query(
        value = """
            select
                d.variant_name as variantName,
                extract(
                    epoch from date_trunc(
                        case
                            when :interval = 'HOUR' then 'hour'
                            else 'day'
                        end,
                        e.timestamp
                    )
                )::bigint as bucketEpochSeconds,
                e.event_type_key as eventTypeKey,
                case when e.attributed then 1 else 0 end as attributedInt,
                cast(e.properties as text) as propertiesJson
            from events e
            join decisions d on d.id = e.decision_id
            where d.experiment_id = :experimentId
              and d.variant_name is not null
              and d.id in (:decisionIds)
              and e.timestamp >= :from
              and e.timestamp < :to
            order by d.variant_name asc, bucketEpochSeconds asc
        """,
        nativeQuery = true,
    )
    fun findVariantBucketEventsByDecisionIds(
        @Param("experimentId") experimentId: UUID,
        @Param("decisionIds") decisionIds: Collection<UUID>,
        @Param("from") from: Instant,
        @Param("to") to: Instant,
        @Param("interval") interval: String,
    ): List<VariantBucketEventRow>

    @Query(
        value = """
            select
                d.variant_name as variantName,
                count(distinct d.subject_id) as subjectCount
            from events e
            join decisions d on d.id = e.decision_id
            where d.experiment_id = :experimentId
              and d.variant_name is not null
              and d.id in (:decisionIds)
              and e.timestamp >= :from
              and e.timestamp < :to
            group by d.variant_name
        """,
        nativeQuery = true,
    )
    fun countDistinctSubjectsByVariantByDecisionIds(
        @Param("experimentId") experimentId: UUID,
        @Param("decisionIds") decisionIds: Collection<UUID>,
        @Param("from") from: Instant,
        @Param("to") to: Instant,
    ): List<VariantSubjectCountRow>

    @Query(
        value = """
            select count(distinct d.subject_id)
            from events e
            join decisions d on d.id = e.decision_id
            where d.experiment_id = :experimentId
              and d.variant_name is not null
              and d.id in (:decisionIds)
              and e.timestamp >= :from
              and e.timestamp < :to
        """,
        nativeQuery = true,
    )
    fun countDistinctSubjectsByDecisionIds(
        @Param("experimentId") experimentId: UUID,
        @Param("decisionIds") decisionIds: Collection<UUID>,
        @Param("from") from: Instant,
        @Param("to") to: Instant,
    ): Long
}

interface VariantEventRow {
    fun getDecisionId(): UUID

    fun getVariantName(): String

    fun getSubjectId(): String

    fun getEventTimestamp(): Instant

    fun getEventTypeKey(): String

    fun getAttributed(): Boolean

    fun getPropertiesJson(): String?
}

interface ExperimentEventRow {
    fun getEventTypeKey(): String

    fun getAttributed(): Boolean

    fun getPropertiesJson(): String?
}

interface VariantSubjectCountRow {
    fun getVariantName(): String

    fun getSubjectCount(): Long
}

interface VariantBucketEventRow {
    fun getVariantName(): String

    fun getBucketEpochSeconds(): Long

    fun getEventTypeKey(): String

    fun getAttributedInt(): Int

    fun getPropertiesJson(): String?
}

interface DecisionSegmentCandidateRow {
    fun getDecisionId(): UUID

    fun getAttributesJson(): String?
}
