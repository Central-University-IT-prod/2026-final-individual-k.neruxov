// Файл взят из темплейта команды Хорошо.

package xyz.neruxov.abtest.util

import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import java.time.Instant
import java.time.temporal.ChronoField
import java.util.Date
import java.util.Random
import java.util.UUID
import kotlin.random.asKotlinRandom
import kotlin.time.Duration

val ZERO_UUID = UUID(0, 0)

fun Instant.zeroMillis(): Instant =
    minusMillis(getLong(ChronoField.MILLI_OF_SECOND))

operator fun Instant.plus(
    duration: Duration,
): Instant =
    plusMillis(duration.inWholeMilliseconds)

operator fun Date.compareTo(
    instant: Instant,
) =
    compareTo(Date.from(instant))

fun <T> Collection<T>.random(
    random: Random,
): T =
    this.random(random.asKotlinRandom())

fun <T> T.ok(): ResponseEntity<T> =
    ResponseEntity.ok(this)

fun <T> T.created(): ResponseEntity<T> =
    ResponseEntity(this, HttpStatus.CREATED)

fun Unit.noContent(): ResponseEntity<Unit> =
    ResponseEntity.noContent().build()
