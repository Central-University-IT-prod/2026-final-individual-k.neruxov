// Файл взят из темплейта команды Хорошо.

package xyz.neruxov.abtest.web.response

import com.fasterxml.jackson.annotation.JsonCreator
import com.fasterxml.jackson.databind.ObjectMapper
import io.swagger.v3.oas.annotations.media.Schema
import jakarta.servlet.http.HttpServletResponse
import org.springframework.http.ResponseEntity

sealed class StatusResponse(
    val message: String,
    val httpCode: Int,
) {
    @Schema(description = "Успешное выполнение запроса")
    class Ok(
        message: String = "ok",
    ) : StatusResponse(message, 200) {
        override fun toString(): String =
            "StatusResponse.Ok(message=$message)"
    }

    @Schema(description = "Ошибка запроса на бекенд")
    class Error(
        message: String,
        httpCode: Int,
    ) : StatusResponse(message, httpCode) {
        override fun toString(): String =
            "StatusResponse.Error(message='$message', httpCode=$httpCode)"
    }

    companion object {
        @JsonCreator
        @JvmStatic
        fun create(
            message: String,
            httpCode: Int,
        ) =
            if (httpCode == 0) {
                Ok(message)
            } else {
                Error(message, httpCode)
            }
    }
}

fun StatusResponse.asResponseEntity(): ResponseEntity<StatusResponse> =
    ResponseEntity.status(httpCode).body(this)

fun respondOk(
    message: String,
) =
    StatusResponse.Ok(message).asResponseEntity()

fun respondOk() =
    StatusResponse.Ok().asResponseEntity()

fun Any.respondOk() =
    StatusResponse.Ok().asResponseEntity()

fun HttpServletResponse.sendResponse(
    response: StatusResponse,
) {
    status = response.httpCode
    contentType = "application/json"
    writer.write(ObjectMapper().writeValueAsString(response))
}
