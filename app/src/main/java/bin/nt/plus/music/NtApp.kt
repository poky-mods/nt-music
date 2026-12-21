package bin.nt.plus.music

import android.app.Application
import bin.nt.plus.music.theme.ThemeController
import bin.nt.plus.music.theme.ThemeManager

class NtApp : Application() {

    override fun onCreate() {
        super.onCreate()
        ThemeManager.init(this)
        ThemeController.boot()
    }
}
