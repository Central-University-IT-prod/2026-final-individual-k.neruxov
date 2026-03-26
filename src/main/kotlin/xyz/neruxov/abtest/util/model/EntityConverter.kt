// Файл взят из темплейта команды Хорошо.

package xyz.neruxov.abtest.util.model

interface EntityConverter<K, V> {
    fun V.asModel(): K

    fun K.asEntity(): V
}
