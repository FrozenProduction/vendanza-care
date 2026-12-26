package pt.upca.vendanzacare.ui.navigation

sealed class Screen(val route: String) {
    data object Account : Screen("account")
    data object Home : Screen("home")
    data object Guides : Screen("guides")
    data object Medications : Screen("medications")
    data object Settings : Screen("settings")
    data object Questions : Screen("questions")
    data object Contacts : Screen("contacts")

    data object GuideModule : Screen("guide/{id}") {
        fun path(id: String) = "guide/$id"
    }

    data object Medication : Screen("medication/{id}") {
        const val NEW_ID = "new"
        fun path(id: String) = "medication/$id"
    }

    companion object {
        val base: List<String> by lazy {
            listOf(Home.route, Guides.route, Medications.route, Settings.route)
        }
    }
}
