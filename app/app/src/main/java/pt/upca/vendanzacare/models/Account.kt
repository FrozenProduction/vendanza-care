package pt.upca.vendanzacare.models

const val GUEST_UID = "local_guest"

data class Account(
    val uid: String = GUEST_UID,
    val email: String = "",
    val displayName: String = "",
    val birthDate: String = "",
    val notice: UiError? = null,
)
