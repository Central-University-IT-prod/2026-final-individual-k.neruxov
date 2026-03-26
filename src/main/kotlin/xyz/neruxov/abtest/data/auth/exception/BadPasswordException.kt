// Файл взят из темплейта команды Хорошо.

package xyz.neruxov.abtest.data.auth.exception

import xyz.neruxov.abtest.web.response.WebErrorException

class BadPasswordException(
    message: String = "Bad password",
) : WebErrorException(message, 400)
