package xyz.neruxov.abtest.data.user.enum

import xyz.neruxov.abtest.api.model.Role

enum class UserRole {
    ADMIN,
    EXPERIMENTER,
    APPROVER,
    VIEWER,
}

fun UserRole.toApiRole(): Role =
    when (this) {
        UserRole.ADMIN -> Role.ADMIN
        UserRole.EXPERIMENTER -> Role.EXPERIMENTER
        UserRole.APPROVER -> Role.APPROVER
        UserRole.VIEWER -> Role.VIEWER
    }

fun Role.toUserRole(): UserRole =
    when (this) {
        Role.ADMIN -> UserRole.ADMIN
        Role.EXPERIMENTER -> UserRole.EXPERIMENTER
        Role.APPROVER -> UserRole.APPROVER
        Role.VIEWER -> UserRole.VIEWER
    }
