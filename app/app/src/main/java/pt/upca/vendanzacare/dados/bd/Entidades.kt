package pt.upca.vendanzacare.dados.bd

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * One medicine in the local list, as a Room row.
 *
 * `userId` is part of the identity and of every query: two people on the same phone (the guest and a signed-in
 * account) must never see each other's list. `horas` is stored as the same comma-joined minutes-of-day string
 * the app already used in SharedPreferences, so the migration is a straight copy and no screen has to learn a
 * new representation.
 */
@Entity(tableName = "medicamentos", primaryKeys = ["userId", "id"])
data class MedicamentoEntity(
    val userId: String,
    val id: String,
    val nome: String,
    val dose: String = "",
    /** Minutes of the day, sorted and comma-joined (`480,1200`). Empty when no reminder is set. */
    val horas: String = "",
    val nota: String = "",
    val foto: String? = null,
    val principioAtivo: String = "",
    val dosagem: String = "",
    val forma: String = "",
)

/**
 * One dose of one medicine on one day. [chave] is `Regras.chaveToma(id, hora)`, so a row is unique per person,
 * per dose and per day without a composite index on three columns.
 */
@Entity(tableName = "tomas", primaryKeys = ["userId", "dia", "chave"])
data class TomaEntity(
    val userId: String,
    /** ISO `yyyy-MM-dd`, the same keys `RegistoTomas.dia` already produced. */
    val dia: String,
    val chave: String,
    val idMedicamento: String,
    /** Minutes of the day. */
    val hora: Int,
    val tomada: Boolean = true,
)

/** One emergency number the person added themselves. National numbers stay fixed in the UI. */
@Entity(tableName = "contactos", primaryKeys = ["userId", "id"])
data class ContactoEntity(
    val userId: String,
    val id: String,
    val nome: String,
    val numero: String,
    /** Insertion order, so the list does not reshuffle when a contact is edited. */
    val ordem: Long = 0,
)
