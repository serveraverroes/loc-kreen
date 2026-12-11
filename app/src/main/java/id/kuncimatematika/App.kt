package id.kuncimatematika

import android.app.Application

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        Diag.installCrashHandler(this)
    }
}
