// Файл взят из темплейта команды Хорошо.

package xyz.neruxov.abtest.web.exception

import jakarta.servlet.ServletException
import jakarta.validation.ConstraintViolationException
import org.apache.tomcat.util.http.fileupload.FileUploadException
import org.slf4j.LoggerFactory
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.http.ResponseEntity
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.security.authentication.BadCredentialsException
import org.springframework.security.authentication.CredentialsExpiredException
import org.springframework.security.authentication.InsufficientAuthenticationException
import org.springframework.security.authorization.AuthorizationDeniedException
import org.springframework.web.HttpMediaTypeNotSupportedException
import org.springframework.web.HttpRequestMethodNotSupportedException
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.MissingServletRequestParameterException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.method.annotation.HandlerMethodValidationException
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException
import org.springframework.web.multipart.MaxUploadSizeExceededException
import org.springframework.web.multipart.support.MissingServletRequestPartException
import org.springframework.web.server.ResponseStatusException
import org.springframework.web.servlet.NoHandlerFoundException
import org.springframework.web.servlet.resource.NoResourceFoundException
import xyz.neruxov.abtest.web.response.StatusResponse
import xyz.neruxov.abtest.web.response.WebErrorException
import xyz.neruxov.abtest.web.response.asResponseEntity
import org.springframework.security.access.AccessDeniedException as SpringAccessDeniedException

@RestControllerAdvice
class ExceptionHandler {
    private val logger = LoggerFactory.getLogger(javaClass)

    @ExceptionHandler(WebErrorException::class)
    fun handleWebError(
        e: WebErrorException,
    ): ResponseEntity<StatusResponse> =
        e.error.asResponseEntity()

    @ExceptionHandler(ConstraintViolationException::class)
    fun handleConstraintViolationException(
        e: ConstraintViolationException,
    ): ResponseEntity<StatusResponse> =
        StatusResponse
            .Error(e.constraintViolations.joinToString(", ") { it.message }, 400)
            .asResponseEntity()

    @ExceptionHandler(CredentialsExpiredException::class)
    fun handleCredentialsExpiredException(
        e: CredentialsExpiredException,
    ): ResponseEntity<StatusResponse> =
        StatusResponse.Error("Credentials expired", 401).asResponseEntity()

    @ExceptionHandler(BadCredentialsException::class)
    fun handleBadCredentialsException(
        e: BadCredentialsException,
    ): ResponseEntity<StatusResponse> =
        StatusResponse.Error("Bad credentials", 401).asResponseEntity()

    @ExceptionHandler(AuthorizationDeniedException::class)
    fun handleAccessDeniedException(
        e: AuthorizationDeniedException,
    ): ResponseEntity<StatusResponse> =
        StatusResponse.Error("Access denied", 403).asResponseEntity()

    @ExceptionHandler(SpringAccessDeniedException::class)
    fun handleAccessDeniedException(
        e: SpringAccessDeniedException,
    ): ResponseEntity<StatusResponse> =
        StatusResponse.Error("Forbidden", 403).asResponseEntity()

    @ExceptionHandler(DataIntegrityViolationException::class)
    fun handleDataIntegrityViolationException(
        e: DataIntegrityViolationException,
    ): ResponseEntity<StatusResponse> {
        if (e.message?.contains("value too long") == true) {
            return StatusResponse.Error("Value too long", 400).asResponseEntity()
        }

        return StatusResponse.Error("Conflict", 409).asResponseEntity()
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException::class)
    fun handleHttpRequestMethodNotSupportedException(
        e: HttpRequestMethodNotSupportedException,
    ): ResponseEntity<StatusResponse> =
        StatusResponse.Error("This endpoint only accepts ${e.supportedHttpMethods} methods", 405).asResponseEntity()

    @ExceptionHandler(HttpMessageNotReadableException::class)
    fun handleHttpMessageNotReadable(
        e: HttpMessageNotReadableException,
    ) =
        StatusResponse.Error("Message not readable: ${e.message}", 400).asResponseEntity()

    @ExceptionHandler(MaxUploadSizeExceededException::class)
    fun handleMaxUploadSizeExceededException(
        e: MaxUploadSizeExceededException,
    ): ResponseEntity<StatusResponse> =
        StatusResponse.Error("Request is too large", 413).asResponseEntity()

    @ExceptionHandler(MethodArgumentNotValidException::class)
    fun handleMethodArgumentNotValid(
        e: MethodArgumentNotValidException,
    ) =
        StatusResponse
            .Error(e.fieldErrors.joinToString(", ") { it.field + " " + it.defaultMessage!! }, 400)
            .asResponseEntity()

    @ExceptionHandler(HandlerMethodValidationException::class)
    fun handleHandlerMethodValidationException(
        e: HandlerMethodValidationException,
    ): ResponseEntity<StatusResponse> {
        val messages =
            e.parameterValidationResults
                .flatMap { result ->
                    val parameterName = result.methodParameter.parameterName ?: "parameter"
                    result.resolvableErrors.map { error ->
                        "$parameterName ${error.defaultMessage ?: "is invalid"}"
                    }
                }.distinct()
        val message = messages.joinToString(", ").ifBlank { "Validation failed" }
        return StatusResponse.Error(message, 400).asResponseEntity()
    }

    @ExceptionHandler(ResponseStatusException::class)
    fun handleResponseStatusException(
        e: ResponseStatusException,
    ): ResponseEntity<StatusResponse> {
        val message =
            e.reason
                ?.takeIf { it.isNotBlank() }
                ?: e.body.detail?.takeIf { it.isNotBlank() }
                ?: "Request failed"
        return StatusResponse.Error(message, e.statusCode.value()).asResponseEntity()
    }

    @ExceptionHandler(MissingServletRequestParameterException::class)
    fun handleMissingServletRequestParameterException(
        e: MissingServletRequestParameterException,
    ): ResponseEntity<StatusResponse> =
        StatusResponse.Error("Missing ${e.parameterName} parameter of type ${e.parameterType}", 400).asResponseEntity()

    @ExceptionHandler(MissingServletRequestPartException::class)
    fun handleMissingServletRequestPartException(
        e: MissingServletRequestPartException,
    ): ResponseEntity<StatusResponse> =
        StatusResponse.Error("Missing ${e.requestPartName} part", 400).asResponseEntity()

    @ExceptionHandler(MethodArgumentTypeMismatchException::class)
    fun handleMethodArgumentTypeMismatchException(
        e: MethodArgumentTypeMismatchException,
    ): ResponseEntity<StatusResponse> =
        StatusResponse
            .Error(
                "${e.name} must be of type ${e.requiredType}",
                400,
            ).asResponseEntity()

    @ExceptionHandler(HttpMediaTypeNotSupportedException::class)
    fun handleUnsupportedMediaTypeStatusException(
        e: HttpMediaTypeNotSupportedException,
    ): ResponseEntity<StatusResponse> =
        StatusResponse.Error("This method supports only ${e.supportedMediaTypes} media types", 415).asResponseEntity()

    @ExceptionHandler(NoResourceFoundException::class, NoHandlerFoundException::class)
    fun handleNoHandlerFoundException(
        e: ServletException,
    ): ResponseEntity<StatusResponse> =
        StatusResponse.Error("Endpoint not found", 404).asResponseEntity()

    @ExceptionHandler(Exception::class)
    fun handleUnknownException(
        e: Exception,
    ): ResponseEntity<StatusResponse> {
        logger
            .atError()
            .setCause(e)
            .setMessage("unhandled_exception")
            .addKeyValue("status", 500)
            .log()
        return StatusResponse.Error("Internal server error", 500).asResponseEntity()
    }

    @ExceptionHandler(InsufficientAuthenticationException::class)
    fun handleInsufficientAuthentication(
        e: InsufficientAuthenticationException,
    ): ResponseEntity<StatusResponse> =
        StatusResponse.Error("Unauthorized", 401).asResponseEntity()

    @ExceptionHandler(FileUploadException::class)
    fun handleFileUploadException(
        e: FileUploadException,
    ): ResponseEntity<StatusResponse> =
        StatusResponse.Error("The uploaded file is bad", 400).asResponseEntity()
}
