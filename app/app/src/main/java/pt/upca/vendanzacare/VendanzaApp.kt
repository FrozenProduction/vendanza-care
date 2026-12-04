package pt.upca.vendanzacare

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

/**
 * The application object. Its only job is to be the root of the Hilt graph: `@HiltAndroidApp` makes the
 * generated component live as long as the process, so a `@Singleton` in `di/` really is one instance.
 *
 * `google-services.json` is optional. When it is missing, the Google Services plugin is not applied and
 * `di/AuthModulo` provides [pt.upca.vendanzacare.dados.auth.OfflineGuestAuthRepository] instead of the Firebase
 * one, so the app still builds and runs with no configuration at all.
 */
@HiltAndroidApp
class VendanzaApp : Application()
