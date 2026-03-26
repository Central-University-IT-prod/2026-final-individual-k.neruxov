package xyz.neruxov.abtest.data.experiment.dao

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.Id
import jakarta.persistence.Table
import xyz.neruxov.abtest.data.experiment.model.ExperimentVariantModel
import xyz.neruxov.abtest.util.model.EntityConverter
import java.util.UUID

@Entity
@Table(name = "experiment_variants")
data class ExperimentVariantEntity(
    @Id
    @GeneratedValue
    val id: UUID? = null,
    @Column(name = "experiment_id", nullable = false)
    val experimentId: UUID,
    @Column(nullable = false)
    val name: String,
    @Column(name = "value", nullable = false)
    val value: String,
    @Column(nullable = false)
    val weight: Double,
    @Column(name = "is_control", nullable = false)
    val isControl: Boolean,
) {
    companion object : EntityConverter<ExperimentVariantModel, ExperimentVariantEntity> {
        override fun ExperimentVariantEntity.asModel() =
            ExperimentVariantModel(
                id = id,
                experimentId = experimentId,
                name = name,
                value = value,
                weight = weight,
                isControl = isControl,
            )

        override fun ExperimentVariantModel.asEntity() =
            ExperimentVariantEntity(
                id = id,
                experimentId = experimentId,
                name = name,
                value = value,
                weight = weight,
                isControl = isControl,
            )
    }
}
