// Файл взят из темплейта команды Хорошо.

package xyz.neruxov.abtest.web.exception.base

import xyz.neruxov.abtest.web.response.WebErrorException

class PayloadTooLargeException(
    message: String = "Payload is too large",
) : WebErrorException(message, 413)
