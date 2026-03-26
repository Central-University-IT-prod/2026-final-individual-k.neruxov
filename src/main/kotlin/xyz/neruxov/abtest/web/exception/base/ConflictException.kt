// Файл взят из темплейта команды Хорошо.

package xyz.neruxov.abtest.web.exception.base

import xyz.neruxov.abtest.web.response.WebErrorException

class ConflictException(
    message: String = "Conflict",
) : WebErrorException(message, 409)
