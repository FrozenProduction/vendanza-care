package pt.upca.vendanzacare.models

/** A personal contact stored locally for one user. The UI supplies the fixed national numbers. */
data class Contact(
    val id: String,
    val name: String,
    val number: String,
)
