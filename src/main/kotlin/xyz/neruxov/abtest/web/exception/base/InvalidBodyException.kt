// Файл взят из темплейта команды Хорошо.

package xyz.neruxov.abtest.web.exception.base

import xyz.neruxov.abtest.web.response.WebErrorException

class InvalidBodyException(
    message: String = "Invalid body",
) : WebErrorException(message, 400)
