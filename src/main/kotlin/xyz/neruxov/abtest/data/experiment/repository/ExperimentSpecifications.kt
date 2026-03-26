package xyz.neruxov.abtest.data.experiment.repository

import org.springframework.data.jpa.domain.Specification
import xyz.neruxov.abtest.data.experiment.dao.ExperimentEntity
import xyz.neruxov.abtest.data.experiment.enum.ExperimentStatus

object ExperimentSpecifications {
    fun hasFlagKey(
        flagKey: String?,
    ): Specification<ExperimentEntity> =
        flagKey?.trim()?.takeIf { it.isNotEmpty() }?.let { value ->
            Specification { root, _, criteriaBuilder ->
                criteriaBuilder.equal(
                    criteriaBuilder.lower(root.get(ExperimentEntity::flagKey.name)),
                    value.lowercase(),
                )
            }
        } ?: Specification.unrestricted()

    fun hasStatus(
        status: ExperimentStatus?,
    ): Specification<ExperimentEntity> =
        status?.let { value ->
            Specification { root, _, criteriaBuilder ->
                criteriaBuilder.equal(root.get<ExperimentStatus>(ExperimentEntity::status.name), value)
            }
        } ?: Specification.unrestricted()
}
