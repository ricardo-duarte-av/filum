package pt.aguiarvieira.filum

import android.app.Application
import pt.aguiarvieira.filum.di.AppContainer

class FilumApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
