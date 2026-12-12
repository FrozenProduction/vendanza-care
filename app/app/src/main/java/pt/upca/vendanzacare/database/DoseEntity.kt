package pt.upca.vendanzacare.database

import androidx.room.ColumnInfo
import androidx.room.Entity

/** The primary key combines the user, day and [key]. The dose key encodes the medication ID and time. */
@Entity(tableName = "tomas", primaryKeys = ["userId", "dia", "chave"])
data class DoseEntity(
    val userId: String,

    @ColumnInfo(name = "dia") val day: String,
    @ColumnInfo(name = "chave") val key: String,
    @ColumnInfo(name = "idMedicamento") val medicationId: String,
    /** Minutes since midnight. */
    @ColumnInfo(name = "hora") val time: Int,
    @ColumnInfo(name = "tomada") val taken: Boolean = true,
)
