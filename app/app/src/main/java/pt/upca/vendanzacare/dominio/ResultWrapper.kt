package pt.upca.vendanzacare.dominio

/**
 * Uniform state wrapper across all repositories and ViewModels (Clean Architecture pattern).
 *
 * Pure Kotlin: no Android or framework imports. Every async load emits [Loading], then [Success] or [Error].
 */
sealed class ResultWrapper<out T>(
    val data: T? = null,
    val message: String? = null,
) {
    class Loading<T>(data: T? = null) : ResultWrapper<T>(data)
    class Success<T>(data: T) : ResultWrapper<T>(data)
    class Error<T>(message: String, data: T? = null) : ResultWrapper<T>(data, message)
}
