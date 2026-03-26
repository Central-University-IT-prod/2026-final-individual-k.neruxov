package xyz.neruxov.abtest.data.subjectparticipation.repository

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.rest.core.annotation.RepositoryRestResource
import xyz.neruxov.abtest.data.subjectparticipation.dao.SubjectParticipationEntity
import xyz.neruxov.abtest.data.subjectparticipation.dao.SubjectParticipationId
import java.util.UUID

@RepositoryRestResource(exported = false)
interface SubjectParticipationRepository : JpaRepository<SubjectParticipationEntity, SubjectParticipationId> {
    fun countByExperimentIdAndEndedAtIsNull(
        experimentId: UUID,
    ): Long

    fun findAllByExperimentIdAndEndedAtIsNull(
        experimentId: UUID,
    ): List<SubjectParticipationEntity>

    fun findFirstBySubjectIdAndEndedAtIsNotNullOrderByEndedAtDesc(
        subjectId: String,
    ): SubjectParticipationEntity?

    fun findAllBySubjectIdAndEndedAtIsNull(
        subjectId: String,
    ): List<SubjectParticipationEntity>
}
