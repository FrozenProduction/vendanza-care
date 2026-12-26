package pt.upca.vendanzacare.database

import androidx.room.ColumnInfo
import androidx.room.Entity

@Entity(tableName = "medicamentos", primaryKeys = ["userId", "id"])
data class MedicationEntity(
    val userId: String,
    val id: String,
    @ColumnInfo(name = "nome") val name: String,
    val dose: String = "",
    /** Minutes of the day, sorted and comma-joined (`480,1200`). Empty when no reminder is set. */
    @ColumnInfo(name = "horas") val times: String = "",
    @ColumnInfo(name = "nota") val note: String = "",
    @ColumnInfo(name = "foto") val photo: String? = null,
    @ColumnInfo(name = "principioAtivo") val activeIngredient: String = "",
    @ColumnInfo(name = "dosagem") val strength: String = "",
    @ColumnInfo(name = "forma") val form: String = "",
    @ColumnInfo(name = "fimTratamento", defaultValue = "") val endDate: String = "",
)
