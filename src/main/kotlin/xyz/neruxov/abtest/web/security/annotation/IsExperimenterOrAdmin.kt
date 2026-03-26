package xyz.neruxov.abtest.web.security.annotation

import org.springframework.security.access.prepost.PreAuthorize

@Target(AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.RUNTIME)
@PreAuthorize("hasRole('ADMIN') || hasRole('EXPERIMENTER')")
annotation class IsExperimenterOrAdmin
