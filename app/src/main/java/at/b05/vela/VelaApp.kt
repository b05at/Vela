package at.b05.vela

import android.app.Application
import at.b05.vela.data.Store

class VelaApp : Application() {
    lateinit var store: Store
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        store = Store(this)
        runCatching { at.b05.vela.update.AutoUpdate.schedule(this) }
    }

    companion object {
        lateinit var instance: VelaApp
            private set
        val store: Store get() = instance.store
    }
}
