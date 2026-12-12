package pt.upca.vendanzacare.repositories

import pt.upca.vendanzacare.models.UiError

sealed interface ResultWrapper<out T> {
    data object Loading : ResultWrapper<Nothing>
    data class Success<T>(val data: T) : ResultWrapper<T>
    data class Error(val reason: UiError) : ResultWrapper<Nothing>
}
