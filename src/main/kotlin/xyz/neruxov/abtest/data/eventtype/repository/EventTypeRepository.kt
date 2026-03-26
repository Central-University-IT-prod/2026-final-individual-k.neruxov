package xyz.neruxov.abtest.data.eventtype.repository

import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.JpaSpecificationExecutor
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.data.rest.core.annotation.RepositoryRestResource
import xyz.neruxov.abtest.data.eventtype.dao.EventTypeEntity
import xyz.neruxov.abtest.data.eventtype.enum.EventTypeStatus
import java.util.UUID

@RepositoryRestResource(exported = false)
interface EventTypeRepository :
    JpaRepository<EventTypeEntity, UUID>,
    JpaSpecificationExecutor<EventTypeEntity> {
    fun findByKeyIgnoreCase(
        key: String,
    ): EventTypeEntity?

    fun existsByKeyIgnoreCase(
        key: String,
    ): Boolean

    fun findAllByStatus(
        status: EventTypeStatus,
        pageable: Pageable,
    ): Page<EventTypeEntity>

    @Query(
        """
        select et
        from EventTypeEntity et
        where lower(et.key) in :normalizedKeys
        """,
    )
    fun findAllByNormalizedKeys(
        @Param("normalizedKeys") normalizedKeys: Collection<String>,
    ): List<EventTypeEntity>
}
