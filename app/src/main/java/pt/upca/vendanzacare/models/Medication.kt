package pt.upca.vendanzacare.models

data class Medication(
    val id: String,
    val name: String,
    val dose: String = "",
    val times: List<Int> = emptyList(),
    val note: String = "",
    val photo: String? = null,
    val activeIngredient: String = "",
    val strength: String = "",
    val form: String = "",
    /** Optional inclusive treatment end date in ISO format (`YYYY-MM-DD`); empty means continuous. */
    val endDate: String = "",
)

/** A shared ingredient with its normalized key and display spelling. */
data class MedicationOverlap(
    val a: Medication,
    val b: Medication,
    val ingredient: String,
    val displayIngredient: String,
)

/** The next dose to take, with `tomorrow` telling the caller which day it belongs to. */
data class ScheduledDose(
    val medication: Medication,
    val time: Int,
    val tomorrow: Boolean = false,
)
