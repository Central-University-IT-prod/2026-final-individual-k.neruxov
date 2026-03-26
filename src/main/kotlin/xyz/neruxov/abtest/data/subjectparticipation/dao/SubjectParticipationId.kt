package xyz.neruxov.abtest.data.subjectparticipation.dao

import java.io.Serializable
import java.util.UUID

data class SubjectParticipationId(
    val subjectId: String = "",
    val experimentId: UUID = UUID(0, 0),
) : Serializable
