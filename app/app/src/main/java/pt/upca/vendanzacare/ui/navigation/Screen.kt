package pt.upca.vendanzacare.ui.navigation

import androidx.compose.runtime.getValue
import pt.upca.vendanzacare.models.Account
import pt.upca.vendanzacare.models.GuideModule
import pt.upca.vendanzacare.models.Medication

sealed class Screen(val route: String) {
    data object Account : Screen("conta")
    data object Home : Screen("inicio")
    data object Guides : Screen("guias")
    data object Medications : Screen("medicacao")
    data object Settings : Screen("definicoes")
    data object Questions : Screen("perguntas")
    data object Contacts : Screen("contactos")

    data object GuideModule : Screen("modulo/{id}") {
        fun path(id: String) = "modulo/$id"
    }

    data object Medication : Screen("medicamento/{id}") {
        fun path(id: String) = "medicamento/$id"
    }

    companion object {
        val base: List<String> by lazy {
            listOf(Home.route, Guides.route, Medications.route, Settings.route)
        }
    }
}
