package app.parforall.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.parforall.data.db.ParForAllDatabase

fun inMemoryDb(): ParForAllDatabase =
    Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), ParForAllDatabase::class.java)
        .allowMainThreadQueries()
        .setQueryExecutor { it.run() }
        .setTransactionExecutor { it.run() }
        .build()
