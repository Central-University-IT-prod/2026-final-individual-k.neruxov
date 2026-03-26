package xyz.neruxov.abtest.data.featureflag.repository

import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.JpaSpecificationExecutor
import org.springframework.data.rest.core.annotation.RepositoryRestResource
import xyz.neruxov.abtest.data.featureflag.dao.FeatureFlagEntity
import java.util.UUID

@RepositoryRestResource(exported = false)
interface FeatureFlagRepository :
    JpaRepository<FeatureFlagEntity, UUID>,
    JpaSpecificationExecutor<FeatureFlagEntity> {
    fun findByKey(
        key: String,
    ): FeatureFlagEntity?

    fun findByKeyIgnoreCase(
        key: String,
    ): FeatureFlagEntity?

    fun findAllByKeyIn(
        keys: Collection<String>,
    ): List<FeatureFlagEntity>

    fun existsByKey(
        key: String,
    ): Boolean

    fun findAllByKeyStartingWithIgnoreCase(
        keyPrefix: String,
        pageable: Pageable,
    ): Page<FeatureFlagEntity>
}
