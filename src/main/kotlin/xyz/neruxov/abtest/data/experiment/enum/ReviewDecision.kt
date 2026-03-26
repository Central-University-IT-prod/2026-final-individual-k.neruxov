package xyz.neruxov.abtest.data.experiment.enum

import xyz.neruxov.abtest.api.model.ReviewDecision as ApiReviewDecision

enum class ReviewDecision {
    APPROVED,
    CHANGES_REQUESTED,
    REJECTED,
}

fun ReviewDecision.toApiDecision(): ApiReviewDecision =
    ApiReviewDecision.valueOf(name)

fun ApiReviewDecision.toInternalDecision(): ReviewDecision =
    ReviewDecision.valueOf(value)
