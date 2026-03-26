// Файл взят из темплейта команды Хорошо.

package xyz.neruxov.abtest.web.exception.base

import xyz.neruxov.abtest.web.response.WebErrorException

class NotFoundException(
    message: String = "Not found",
) : WebErrorException(message, 404)
