package pt.upca.vendanzacare.models

/** A question the person can take to an appointment. */
data class Question(
    val id: String,
    val text: String,
    val topic: String,
    val approvedByULSBE: Boolean = false,
    val answer: String? = null,
)
