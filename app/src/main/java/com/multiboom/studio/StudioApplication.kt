package com.multiboom.studio

import android.app.Application
import androidx.room.Room
import com.multiboom.studio.data.StudioDatabase

class StudioApplication : Application() {
    val database by lazy {
        Room.databaseBuilder(this, StudioDatabase::class.java, "multi-boom.db")
            .fallbackToDestructiveMigrationOnDowngrade()
            .build()
    }
}
