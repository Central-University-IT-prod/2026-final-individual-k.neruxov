package xyz.neruxov.abtest.data.experiment.repository

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.data.rest.core.annotation.RepositoryRestResource
import xyz.neruxov.abtest.data.experiment.dao.ExperimentReviewEntity
import xyz.neruxov.abtest.data.experiment.enum.ReviewDecision
import java.util.UUID

@RepositoryRestResource(exported = false)
interface ExperimentReviewRepository : JpaRepository<ExperimentReviewEntity, UUID> {
    fun findAllByExperimentIdOrderByCreatedAtAsc(
        experimentId: UUID,
    ): List<ExperimentReviewEntity>

    @Query(
        """
        select case when count(r) > 0 then true else false end
        from ExperimentReviewEntity r
        where r.experimentId = :experimentId
          and r.reviewerId = :reviewerId
          and r.reviewedVersion = :reviewedVersion
        """,
    )
    fun hasReviewFromReviewerForVersion(
        @Param("experimentId") experimentId: UUID,
        @Param("reviewerId") reviewerId: UUID,
        @Param("reviewedVersion") reviewedVersion: Int,
    ): Boolean

    @Query(
        """
        select count(distinct r.reviewerId)
        from ExperimentReviewEntity r
        where r.experimentId = :experimentId
          and r.decision = :decision
          and r.reviewedVersion = :reviewedVersion
        """,
    )
    fun countDistinctReviewersByDecisionForVersion(
        @Param("experimentId") experimentId: UUID,
        @Param("decision") decision: ReviewDecision,
        @Param("reviewedVersion") reviewedVersion: Int,
    ): Long
}
