package com.example.data

import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

object FirebaseManager {
    private const val TAG = "FirebaseManager"
    var isAvailable: Boolean = false
        private set

    fun initialize(context: Context) {
        try {
            FirebaseApp.initializeApp(context)
            // Attempt to get instances to verify correctness
            val auth = FirebaseAuth.getInstance()
            val firestore = FirebaseFirestore.getInstance()
            val storage = com.google.firebase.storage.FirebaseStorage.getInstance()
            isAvailable = true
            Log.d(TAG, "Firebase initialized successfully. Auth, Firestore & Storage are active.")
        } catch (e: Exception) {
            Log.w(TAG, "Firebase is not available. Using high-fidelity offline mode. Error: ${e.message}")
            isAvailable = false
        }
    }

    val auth: FirebaseAuth?
        get() = if (isAvailable) FirebaseAuth.getInstance() else null

    val firestore: FirebaseFirestore?
        get() = if (isAvailable) FirebaseFirestore.getInstance() else null

    val storage: com.google.firebase.storage.FirebaseStorage?
        get() = if (isAvailable) com.google.firebase.storage.FirebaseStorage.getInstance() else null
}
