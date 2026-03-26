package xyz.neruxov.abtest.web.controller

import org.springframework.http.ResponseEntity
import org.springframework.stereotype.Component
import xyz.neruxov.abtest.api.FeatureFlagsApi
import xyz.neruxov.abtest.api.model.CreateFeatureFlagRequest
import xyz.neruxov.abtest.api.model.FeatureFlag
import xyz.neruxov.abtest.api.model.FeatureFlagPage
import xyz.neruxov.abtest.api.model.UpdateFeatureFlagRequest
import xyz.neruxov.abtest.service.FeatureFlagService
import xyz.neruxov.abtest.util.created
import xyz.neruxov.abtest.util.ok
import xyz.neruxov.abtest.web.security.annotation.Authorized
import xyz.neruxov.abtest.web.security.annotation.IsExperimenterOrAdmin

@Component
class FeatureFlagController(
    private val featureFlagService: FeatureFlagService,
) : FeatureFlagsApi {
    @Authorized
    override fun listFeatureFlags(
        page: Int,
        size: Int,
        keyPrefix: String?,
    ): ResponseEntity<FeatureFlagPage> =
        featureFlagService.list(page = page, size = size, keyPrefix = keyPrefix).ok()

    @IsExperimenterOrAdmin
    override fun createFeatureFlag(
        createFeatureFlagRequest: CreateFeatureFlagRequest,
    ): ResponseEntity<FeatureFlag> =
        featureFlagService
            .create(
                key = createFeatureFlagRequest.key,
                description = createFeatureFlagRequest.description,
                valueType = createFeatureFlagRequest.valueType,
                defaultValue = createFeatureFlagRequest.defaultValue,
            ).created()

    @Authorized
    override fun getFeatureFlagByKey(
        flagKey: String,
    ): ResponseEntity<FeatureFlag> =
        featureFlagService.getByKey(flagKey).ok()

    @IsExperimenterOrAdmin
    override fun patchFeatureFlag(
        flagKey: String,
        updateFeatureFlagRequest: UpdateFeatureFlagRequest,
    ): ResponseEntity<FeatureFlag> =
        featureFlagService
            .patch(
                flagKey = flagKey,
                defaultValue = updateFeatureFlagRequest.defaultValue,
            ).ok()
}
