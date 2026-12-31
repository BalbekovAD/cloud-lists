package app.lists.probe

import android.content.Context
import androidx.room.Room

fun openAndroidProbe(context: Context): ProbeDatabase {
    val app = context.applicationContext
    return Room.databaseBuilder<ProbeDatabase>(app, app.getDatabasePath("room-probe.db").absolutePath)
        .openProbe()
}
