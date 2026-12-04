package pt.upca.vendanzacare.dominio

/**
 * The three states every screen that loads something can be in.
 *
 * `Carregando` and `Erro` carry no payload on the way in and a message on the way out, so a failure is always
 * something the person can read rather than an empty screen that looks like "no data".
 */
sealed interface EstadoUi<out T> {
    data object Carregando : EstadoUi<Nothing>

    data class Sucesso<T>(val dados: T) : EstadoUi<T>

    data class Erro(val mensagem: String) : EstadoUi<Nothing>
}

/** The payload, or null while loading or after a failure. */
val <T> EstadoUi<T>.dados: T?
    get() = (this as? EstadoUi.Sucesso)?.dados

/** The message to show, or null when there is nothing to say. */
val <T> EstadoUi<T>.mensagem: String?
    get() = (this as? EstadoUi.Erro)?.mensagem

inline fun <T, R> EstadoUi<T>.mapear(transformar: (T) -> R): EstadoUi<R> = when (this) {
    is EstadoUi.Carregando -> EstadoUi.Carregando
    is EstadoUi.Sucesso -> EstadoUi.Sucesso(transformar(dados))
    is EstadoUi.Erro -> this
}
