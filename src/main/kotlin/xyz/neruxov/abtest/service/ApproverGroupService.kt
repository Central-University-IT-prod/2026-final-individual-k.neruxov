package xyz.neruxov.abtest.service

import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import xyz.neruxov.abtest.api.model.ApproverGroup
import xyz.neruxov.abtest.api.model.SetApproverGroupRequest
import xyz.neruxov.abtest.data.approvergroup.dao.ApproverGroupEntity.Companion.asEntity
import xyz.neruxov.abtest.data.approvergroup.dao.ApproverGroupMemberEntity.Companion.asEntity
import xyz.neruxov.abtest.data.approvergroup.dao.ApproverGroupMemberEntity.Companion.asModel
import xyz.neruxov.abtest.data.approvergroup.model.ApproverGroupMemberModel
import xyz.neruxov.abtest.data.approvergroup.model.ApproverGroupModel
import xyz.neruxov.abtest.data.approvergroup.repository.ApproverGroupMemberRepository
import xyz.neruxov.abtest.data.approvergroup.repository.ApproverGroupRepository
import xyz.neruxov.abtest.data.user.enum.UserRole
import xyz.neruxov.abtest.data.user.repository.UserRepository
import xyz.neruxov.abtest.web.exception.base.InvalidBodyException
import xyz.neruxov.abtest.web.exception.base.NotFoundException
import java.util.UUID

@Service
class ApproverGroupService(
    private val approverGroupRepository: ApproverGroupRepository,
    private val approverGroupMemberRepository: ApproverGroupMemberRepository,
    private val userRepository: UserRepository,
) {
    private val logger = LoggerFactory.getLogger(javaClass)

    fun get(
        experimenterId: UUID,
    ): ApproverGroup {
        ensureExperimenterExists(experimenterId)
        val policy = resolvePolicy(experimenterId)

        return ApproverGroup(
            experimenterId = experimenterId,
            approverIds = policy.approverIds.toList(),
            minApprovals = policy.minApprovals,
        )
    }

    @Transactional
    fun upsert(
        experimenterId: UUID,
        request: SetApproverGroupRequest,
    ): ApproverGroup {
        ensureExperimenterExists(experimenterId)

        val approverIds = request.approverIds
        if (approverIds.isEmpty()) {
            throw InvalidBodyException("approverIds must not be empty")
        }

        if (approverIds.distinct().size != approverIds.size) {
            throw InvalidBodyException("approverIds must be unique")
        }

        if (request.minApprovals < 1) {
            throw InvalidBodyException("minApprovals must be at least 1")
        }

        val users = userRepository.findAllById(approverIds)
        if (users.size != approverIds.size) {
            throw InvalidBodyException("Some approvers do not exist")
        }

        if (users.any { it.role != UserRole.APPROVER }) {
            throw InvalidBodyException("All approvers must have APPROVER role")
        }

        if (request.minApprovals > approverIds.size) {
            throw InvalidBodyException("minApprovals must be less than or equal to approverIds size")
        }

        val existingGroup = approverGroupRepository.findByExperimenterId(experimenterId)
        val group =
            approverGroupRepository.save(
                ApproverGroupModel(
                    id = existingGroup?.id,
                    experimenterId = experimenterId,
                    minApprovals = request.minApprovals,
                ).asEntity(),
            )
        val groupId = group.id!!

        approverGroupMemberRepository.deleteAllByGroupId(groupId)
        approverGroupMemberRepository.flush()

        approverGroupMemberRepository.saveAll(
            approverIds.map { approverId ->
                ApproverGroupMemberModel(
                    groupId = groupId,
                    approverId = approverId,
                ).asEntity()
            },
        )
        logger
            .atInfo()
            .setMessage("approver_group_upserted")
            .addKeyValue("experimenter_id", experimenterId)
            .addKeyValue("group_id", groupId)
            .addKeyValue("approver_count", approverIds.size)
            .addKeyValue("min_approvals", request.minApprovals)
            .addKeyValue("updated_existing", existingGroup != null)
            .log()

        return ApproverGroup(
            experimenterId = experimenterId,
            approverIds = approverIds,
            minApprovals = request.minApprovals,
        )
    }

    fun resolvePolicy(
        experimenterId: UUID,
    ): ApproverPolicy {
        val group =
            approverGroupRepository.findByExperimenterId(experimenterId)
                ?: return FALLBACK_POLICY

        val members =
            approverGroupMemberRepository
                .findAllByGroupId(group.id!!)
                .map { it.asModel().approverId }
                .toSet()

        return ApproverPolicy(
            minApprovals = group.minApprovals,
            approverIds = members,
            fallback = false,
        )
    }

    private fun ensureExperimenterExists(
        experimenterId: UUID,
    ) {
        val user = userRepository.findById(experimenterId).orElseThrow { NotFoundException("Experimenter not found") }

        if (user.role != UserRole.EXPERIMENTER) {
            throw InvalidBodyException("Provided user is not an EXPERIMENTER")
        }
    }

    companion object {
        private val FALLBACK_POLICY =
            ApproverPolicy(
                minApprovals = 2,
                approverIds = emptySet(),
                fallback = true,
            )
    }
}

data class ApproverPolicy(
    val minApprovals: Int,
    val approverIds: Set<UUID>,
    val fallback: Boolean,
)
