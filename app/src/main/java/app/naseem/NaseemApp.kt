package app.naseem

import android.app.Application
import app.naseem.data.Reciters
import app.naseem.notify.Adhan

class NaseemApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Adhan.createChannel(this)
        Reciters.init(this)
    }
}
