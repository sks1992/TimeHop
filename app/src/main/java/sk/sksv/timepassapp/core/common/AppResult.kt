package sk.sksv.timepassapp.core.common

import kotlinx.coroutines.CancellationException

/** Represents the outcome of a domain or data operation across Clean Architecture boundaries. */
sealed interface AppResult<out T> {
    data class Success<T>(val data: T) : AppResult<T>
    data class Error(
        val message: String,
        val cause: Throwable? = null,
    ) : AppResult<Nothing>
}

/** Executes [block] and wraps non-cancellation failures into [AppResult.Error]. */
suspend inline fun <T> runCatchingResult(crossinline block: suspend () -> T): AppResult<T> {
    return try {
        AppResult.Success(block())
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (throwable: Throwable) {
        AppResult.Error(
            message = throwable.message ?: "Unexpected error occurred",
            cause = throwable,
        )
    }
}
