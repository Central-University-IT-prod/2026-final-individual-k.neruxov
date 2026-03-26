// Файл взят из темплейта команды Хорошо.

package xyz.neruxov.abtest.web.exception.base

import xyz.neruxov.abtest.web.response.WebErrorException

class UnsupportedMediaTypeException(
    message: String = "Unsupported media type",
) : WebErrorException(message, 409)
