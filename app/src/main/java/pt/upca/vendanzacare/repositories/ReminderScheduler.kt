package pt.upca.vendanzacare.repositories

import pt.upca.vendanzacare.models.Medication

interface ReminderScheduler {
    fun reschedule(userId: String, medications: List<Medication>)
    fun dismissNotification(medicationId: String, time: Int)
    fun cancelAll(userId: String) = Unit
}
