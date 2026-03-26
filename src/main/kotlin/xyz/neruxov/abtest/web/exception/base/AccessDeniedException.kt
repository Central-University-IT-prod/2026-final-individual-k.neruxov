// Файл взят из темплейта команды Хорошо.

package xyz.neruxov.abtest.web.exception.base

import xyz.neruxov.abtest.web.response.WebErrorException

class AccessDeniedException(
    message: String = "Forbidden",
) : WebErrorException(message, 403)
