package com.example

import android.app.Application
import com.example.data.AppRepository
import com.example.data.FirebaseManager

class BeverageApplication : Application() {
    
    // Global service locator singleton for the app repository
    lateinit var repository: AppRepository
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        
        // Safely try initializing Firebase
        FirebaseManager.initialize(this)
        
        // Single unified repository instance
        repository = AppRepository()
    }

    companion object {
        lateinit var instance: BeverageApplication
            private set
    }
}
