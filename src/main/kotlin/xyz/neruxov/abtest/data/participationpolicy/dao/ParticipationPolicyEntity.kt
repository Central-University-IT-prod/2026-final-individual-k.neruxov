package xyz.neruxov.abtest.data.participationpolicy.dao

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Id
import jakarta.persistence.Table
import xyz.neruxov.abtest.data.participationpolicy.enum.ParticipationPrioritizationStrategy
import xyz.neruxov.abtest.data.participationpolicy.model.ParticipationPolicyModel
import xyz.neruxov.abtest.util.model.EntityConverter

@Entity
@Table(name = "participation_policy")
data class ParticipationPolicyEntity(
    @Id
    val id: Int = 1,
    @Column(name = "max_concurrent_experiments", nullable = false)
    val maxConcurrentExperiments: Int,
    @Column(name = "cooldown_seconds", nullable = false)
    val cooldownSeconds: Long,
    @Enumerated(EnumType.STRING)
    @Column(name = "prioritization_strategy", nullable = false)
    val prioritizationStrategy: ParticipationPrioritizationStrategy,
) {
    companion object : EntityConverter<ParticipationPolicyModel, ParticipationPolicyEntity> {
        override fun ParticipationPolicyEntity.asModel() =
            ParticipationPolicyModel(
                id = id,
                maxConcurrentExperiments = maxConcurrentExperiments,
                cooldownSeconds = cooldownSeconds,
                prioritizationStrategy = prioritizationStrategy,
            )

        override fun ParticipationPolicyModel.asEntity() =
            ParticipationPolicyEntity(
                id = id,
                maxConcurrentExperiments = maxConcurrentExperiments,
                cooldownSeconds = cooldownSeconds,
                prioritizationStrategy = prioritizationStrategy,
            )
    }
}
