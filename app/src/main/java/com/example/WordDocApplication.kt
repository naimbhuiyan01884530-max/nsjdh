package com.example

import android.app.Application
import com.example.data.local.AppDatabase
import com.example.data.local.DocumentRepository
import com.example.data.local.PreferencesManager

class WordDocApplication : Application() {
    lateinit var database: AppDatabase
        private set
    lateinit var repository: DocumentRepository
        private set
    lateinit var preferences: PreferencesManager
        private set

    override fun onCreate() {
        super.onCreate()
        database = AppDatabase.getInstance(this)
        repository = DocumentRepository(this, database)
        preferences = PreferencesManager(this)
    }
}
