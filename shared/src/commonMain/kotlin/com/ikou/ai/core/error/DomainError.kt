package com.ikou.ai.core.error

sealed interface DomainError {
    data class Network(
        val cause: Throwable? = null,
        val statusCode: Int? = null
    ) : DomainError

    data class Auth(val message: String) : DomainError

    data class Validation(
        val field: String,
        val message: String
    ) : DomainError

    data class NotFound(
        val entity: String,
        val id: String
    ) : DomainError

    data class Conflict(
        val entity: String,
        val message: String
    ) : DomainError

    data class Unknown(
        val cause: Throwable? = null
    ) : DomainError

    data object Offline : DomainError

    data object SessionExpired : DomainError

    data class PermissionDenied(
        val feature: String
    ) : DomainError

    data class Serialization(
        val message: String,
        val cause: Throwable? = null
    ) : DomainError
}