package pt.upca.vendanzacare.database

import androidx.room.ColumnInfo
import androidx.room.Entity

/** One emergency number the person added themselves. National numbers stay fixed in the UI. */
@Entity(tableName = "contactos", primaryKeys = ["userId", "id"])
data class ContactEntity(
    val userId: String,
    val id: String,
    @ColumnInfo(name = "nome") val name: String,
    @ColumnInfo(name = "numero") val number: String,
    /** Insertion order, so the list does not reshuffle when a contact is edited. */
    @ColumnInfo(name = "ordem") val position: Long = 0,
)
