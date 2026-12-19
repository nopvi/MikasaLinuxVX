package dev.nopvi.mikasa

import android.app.Application
import dev.nopvi.mikasa.data.AppRepository

class MikasaApplication : Application() {
    val repository by lazy { AppRepository(this) }
}
