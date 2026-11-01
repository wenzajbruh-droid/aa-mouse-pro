package aa.projek.browser

import android.app.Application

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        Core.app = this
        Store.init(this)
    }
}
