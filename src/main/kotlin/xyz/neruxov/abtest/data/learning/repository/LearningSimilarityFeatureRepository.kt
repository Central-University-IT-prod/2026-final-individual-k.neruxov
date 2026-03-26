package xyz.neruxov.abtest.data.learning.repository

import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.Repository
import org.springframework.data.repository.query.Param
import org.springframework.data.rest.core.annotation.RepositoryRestResource
import xyz.neruxov.abtest.data.learning.dao.LearningEntity
import java.util.UUID

@RepositoryRestResource(exported = false)
interface LearningSimilarityFeatureRepository : Repository<LearningEntity, UUID> {
    @Query(
        value = """
            select
                scored.learning_id as learningId,
                scored.similarity_score as similarityScore,
                coalesce(scored.same_flag_key, false) as sameFlagKey,
                coalesce(scored.same_primary_metric_key, false) as samePrimaryMetricKey,
                coalesce(scored.has_metric_overlap, false) as hasMetricOverlap,
                coalesce(scored.has_conflict_domain_overlap, false) as hasConflictDomainOverlap,
                coalesce(scored.has_guardrail_overlap, false) as hasGuardrailOverlap,
                coalesce(scored.same_targeting_rule, false) as sameTargetingRule,
                coalesce(scored.similar_audience_percentage, false) as similarAudiencePercentage,
                coalesce(scored.same_variant_count, false) as sameVariantCount
            from (
                select
                    l.id as learning_id,
                    cand.id as experiment_id,
                    cand.name as experiment_name,
                    cand.flag_key,
                    l.hypothesis,
                    l.tags,
                    cand.outcome,
                    cand_metrics.primary_metric_key as primary_metric_key,
                    (
                        -- 1. Flag Key Match (+10)
                        case when cand.flag_key = ref.flag_key then 10 else 0 end +
                        -- 2. Primary Metric Match (+5)
                        case when cand_metrics.primary_metric_key = ref_metrics.primary_metric_key then 5 else 0 end +
                        -- 3. Secondary Metrics Overlap (+2 per common metric)
                        coalesce(
                            (
                                select count(*) * 2
                                from unnest(cand_metrics.secondary_metric_keys) as t1
                                join unnest(ref_metrics.secondary_metric_keys) as t2
                                    on t1 = t2
                            ),
                            0
                        ) +
                        -- 4. Guardrails Overlap (+2 per common guardrail metric)
                        coalesce(
                            (
                                select count(distinct g_cand.metric_key) * 2
                                from experiment_guardrails g_cand
                                join experiment_guardrails g_ref on g_cand.metric_key = g_ref.metric_key
                                where g_cand.experiment_id = cand.id and g_ref.experiment_id = ref.id
                            ),
                            0
                        ) +
                        -- 5. Conflict Domains Overlap (+4 per common domain)
                        coalesce(
                            (
                                select count(*) * 4
                                from unnest(string_to_array(coalesce(cand.conflict_domains, ''), ',')) as t1
                                join unnest(string_to_array(coalesce(ref.conflict_domains, ''), ',')) as t2
                                    on nullif(trim(t1), '') = nullif(trim(t2), '')
                            ),
                            0
                        ) +
                        -- 6. Targeting Rule Exact Match (+4) - similar audiences
                        case
                            when cand.targeting_rule = ref.targeting_rule and cand.targeting_rule is not null then 4
                            else 0
                        end +
                        -- 7. Audience Percentage proximity (+2 for close sizes like 5% vs 5%)
                        case
                            when abs(cand.audience_percentage - ref.audience_percentage) < 0.1 then 2
                            else 0
                        end +
                        -- 8. Variant Count Match (+2) - A/B vs A/B/n
                        case
                            when
                                (select count(*) from experiment_variants v where v.experiment_id = cand.id) =
                                (select count(*) from experiment_variants v2 where v2.experiment_id = ref.id)
                            then 2
                            else 0
                        end
                    ) as similarity_score,
                    (cand.flag_key = ref.flag_key) as same_flag_key,
                    (
                        cand_metrics.primary_metric_key is not null and
                            ref_metrics.primary_metric_key is not null and
                            cand_metrics.primary_metric_key = ref_metrics.primary_metric_key
                    ) as same_primary_metric_key,
                    exists (
                        select 1
                        from unnest(cand_metrics.secondary_metric_keys) as t1
                        join unnest(ref_metrics.secondary_metric_keys) as t2
                            on t1 = t2
                    ) as has_metric_overlap,
                    exists (
                        select 1
                        from unnest(string_to_array(coalesce(cand.conflict_domains, ''), ',')) as t1
                        join unnest(string_to_array(coalesce(ref.conflict_domains, ''), ',')) as t2
                            on nullif(trim(t1), '') = nullif(trim(t2), '')
                    ) as has_conflict_domain_overlap,
                    exists (
                        select 1
                        from experiment_guardrails g_cand
                        join experiment_guardrails g_ref on g_cand.metric_key = g_ref.metric_key
                        where g_cand.experiment_id = cand.id and g_ref.experiment_id = ref.id
                    ) as has_guardrail_overlap,
                    (
                        cand.targeting_rule is not null and
                            ref.targeting_rule is not null and
                            cand.targeting_rule = ref.targeting_rule
                    ) as same_targeting_rule,
                    (
                        abs(cand.audience_percentage - ref.audience_percentage) < 0.1
                    ) as similar_audience_percentage,
                    (
                        (select count(*) from experiment_variants v where v.experiment_id = cand.id) =
                            (select count(*) from experiment_variants v2 where v2.experiment_id = ref.id)
                    ) as same_variant_count
                from learnings l
                join experiments cand on l.experiment_id = cand.id
                cross join experiments ref
                left join lateral (
                    select
                        max(case when em.is_primary then lower(trim(em.metric_key)) end) as primary_metric_key,
                        coalesce(
                            array_agg(distinct lower(trim(em.metric_key))) filter (
                                where em.is_primary = false and trim(em.metric_key) <> ''
                            ),
                            '{}'::text[]
                        ) as secondary_metric_keys
                    from experiment_metrics em
                    where em.experiment_id = cand.id
                ) cand_metrics on true
                left join lateral (
                    select
                        max(case when em.is_primary then lower(trim(em.metric_key)) end) as primary_metric_key,
                        coalesce(
                            array_agg(distinct lower(trim(em.metric_key))) filter (
                                where em.is_primary = false and trim(em.metric_key) <> ''
                            ),
                            '{}'::text[]
                        ) as secondary_metric_keys
                    from experiment_metrics em
                    where em.experiment_id = ref.id
                ) ref_metrics on true
                where ref.id = :experimentId
                    and cand.id <> ref.id
            ) as scored
            where scored.similarity_score > 0
            order by scored.similarity_score desc
            limit :limit
        """,
        nativeQuery = true,
    )
    fun findSimilarCandidatesForExperiment(
        @Param("experimentId") experimentId: UUID,
        @Param("limit") limit: Int,
    ): List<SimilarLearningCandidateRow>
}

interface SimilarLearningCandidateRow {
    fun getLearningId(): UUID

    fun getSimilarityScore(): Double

    fun getSameFlagKey(): Boolean?

    fun getSamePrimaryMetricKey(): Boolean?

    fun getHasMetricOverlap(): Boolean?

    fun getHasConflictDomainOverlap(): Boolean?

    fun getHasGuardrailOverlap(): Boolean?

    fun getSameTargetingRule(): Boolean?

    fun getSimilarAudiencePercentage(): Boolean?

    fun getSameVariantCount(): Boolean?
}
