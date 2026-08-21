package tw.motu.app

import android.app.Application

class MoTuApplication : Application() {
    val container: AppContainer by lazy { AppContainer(this) }
}
