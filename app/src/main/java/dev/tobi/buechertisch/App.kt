package dev.tobi.buechertisch

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.room.Room
import androidx.room.RoomDatabase
import dev.tobi.buechertisch.data.AppDatabase
import dev.tobi.buechertisch.data.BookLookup
import dev.tobi.buechertisch.data.CoverStore
import dev.tobi.buechertisch.data.Repository
import dev.tobi.buechertisch.ui.AppRoot
import dev.tobi.buechertisch.ui.AppTheme

class App : Application() {
    val repository by lazy {
        val db = Room.databaseBuilder(this, AppDatabase::class.java, "buechertisch.db")
            // One single file, so that Android's own backup always sees a complete database
            .setJournalMode(RoomDatabase.JournalMode.TRUNCATE)
            .build()
        Repository(db, BookLookup(), CoverStore(filesDir))
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { AppTheme { AppRoot() } }
    }
}
