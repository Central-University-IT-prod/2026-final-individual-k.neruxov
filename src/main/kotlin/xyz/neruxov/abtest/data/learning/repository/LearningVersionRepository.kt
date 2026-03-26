package xyz.neruxov.abtest.data.learning.repository

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.rest.core.annotation.RepositoryRestResource
import xyz.neruxov.abtest.data.learning.dao.LearningVersionEntity
import java.util.UUID

@RepositoryRestResource(exported = false)
interface LearningVersionRepository : JpaRepository<LearningVersionEntity, UUID> {
    fun findAllByLearningIdOrderByVersionDesc(
        learningId: UUID,
    ): List<LearningVersionEntity>
}
