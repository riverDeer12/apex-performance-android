package software.rdd.apexperformance.core.network

import androidx.annotation.StringRes
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import software.rdd.apexperformance.ApexApp
import software.rdd.apexperformance.R
import software.rdd.apexperformance.core.util.ToastManager
import software.rdd.apexperformance.core.util.ToastType
import software.rdd.apexperformance.model.Training

// What creating trainings did to the clients' credits (API since 29.12.2026): a training the staff
// saves takes one credit of a client with individual trainings. Collected for a moment, so a session
// shows one message for all its clients.
object TrainingCreditNotices {

    data class Notice(val text: String, val isWarning: Boolean)

    private val scope = MainScope()
    private val pending = mutableListOf<Pair<String, Training.Credit>>()
    private var flush: Job? = null

    fun add(training: Training) {
        val credit = training.credit ?: return
        if (sentenceRes(credit) == null) return
        val client = listOfNotNull(training.client.firstName, training.client.lastName).joinToString(" ")
        scope.launch {
            pending += client to credit
            flush?.cancel()
            flush = launch {
                delay(1500)
                val notice = notice(pending.toList()) { sentence(it) }
                pending.clear()
                notice?.let {
                    ToastManager.show(it.text, if (it.isWarning) ToastType.WARNING else ToastType.INFO,
                        if (it.isWarning) 8 else 5)
                }
            }
        }
    }

    // The sentence's string, null when there is nothing to say (no credits used, or unknown).
    @StringRes
    fun sentenceRes(credit: Training.Credit): Int? = when (credit.outcome) {
        "Taken" -> R.string.credit_taken
        "AppointmentCharged" -> R.string.credit_appointment_charged
        "AlreadyTakenToday" -> R.string.credit_already_taken_today
        "NoCredits" -> R.string.credit_no_credits
        else -> null
    }

    private fun sentence(credit: Training.Credit): String? = sentenceRes(credit)?.let {
        if (credit.outcome == "Taken") ApexApp.appContext.getString(it, credit.creditsLeft ?: 0)
        else ApexApp.appContext.getString(it)
    }

    // One training: its sentence; a session: a line per client ("Ana Horvat: …").
    fun notice(items: List<Pair<String, Training.Credit>>, sentence: (Training.Credit) -> String?): Notice? {
        val lines = items.mapNotNull { (client, credit) -> sentence(credit)?.let { client to it } }
        if (lines.isEmpty()) return null
        val text = lines.singleOrNull()?.second ?: lines.joinToString("\n") { (client, line) -> "$client: $line" }
        return Notice(text, items.any { it.second.outcome == "NoCredits" })
    }
}
