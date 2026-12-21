package bin.nt.plus

import android.app.Application
import bin.nt.plus.theme.ThemeController
import bin.nt.plus.theme.ThemeManager

class NtApp : Application() {

    override fun onCreate() {
        super.onCreate()
        ThemeManager.init(this)
        ThemeController.boot()
    }
}
