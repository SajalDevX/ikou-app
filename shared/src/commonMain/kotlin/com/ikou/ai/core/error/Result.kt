package com.ikou.ai.core.error

import com.github.michaelbull.result.Result
import com.github.michaelbull.result.Err
import com.github.michaelbull.result.Ok
import com.github.michaelbull.result.runCatching
import com.github.michaelbull.result.mapError

/**
 * Safe execution wrapper for suspending functions
 */
inline fun <R> safeResult(crossinline block: () -> R): Result<R, DomainError> =
    runCatching {
        block()
    }.mapError { e ->
        if (e is Exception) mapToDomainError(e)
        else DomainError.Unknown(e as? Exception ?: Exception(e.message))
    }

fun mapToDomainError(e: Exception): DomainError = when (e) {
    is io.ktor.client.plugins.ResponseException -> DomainError.Network(e, e.response.status.value)
    is kotlinx.serialization.SerializationException -> DomainError.Serialization(e.message ?: "Serialization failed", e)
    else -> DomainError.Unknown(e)
}
