package xyz.neruxov.abtest.data.subjectparticipation.model

import java.time.Instant
import java.util.UUID

data class SubjectParticipationModel(
    val subjectId: String,
    val experimentId: UUID,
    val assignedAt: Instant = Instant.now(),
    val endedAt: Instant? = null,
)
