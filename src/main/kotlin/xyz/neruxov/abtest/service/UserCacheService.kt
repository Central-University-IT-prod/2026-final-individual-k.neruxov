package xyz.neruxov.abtest.service

import org.springframework.cache.annotation.CacheEvict
import org.springframework.cache.annotation.Cacheable
import org.springframework.stereotype.Service
import xyz.neruxov.abtest.config.CacheNames
import xyz.neruxov.abtest.data.user.dao.UserEntity.Companion.asModel
import xyz.neruxov.abtest.data.user.model.User
import xyz.neruxov.abtest.data.user.repository.UserRepository
import xyz.neruxov.abtest.web.exception.base.NotFoundException
import java.util.UUID

@Service
class UserCacheService(
    private val userRepository: UserRepository,
) {
    fun getById(
        id: UUID,
    ): User =
        findById(id) ?: throw NotFoundException("User not found")

    @Cacheable(cacheNames = [CacheNames.AUTH_USER_BY_ID], key = "#id")
    fun findById(
        id: UUID,
    ): User? =
        userRepository.findById(id).orElse(null)?.asModel()

    @CacheEvict(cacheNames = [CacheNames.AUTH_USER_BY_ID], key = "#id")
    fun evictById(
        id: UUID,
    ) =
        Unit

    @CacheEvict(cacheNames = [CacheNames.AUTH_USER_BY_ID], allEntries = true)
    fun evictAll() =
        Unit
}
