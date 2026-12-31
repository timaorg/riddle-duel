package ru.tima.duelzagadok.core

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings

/**
 * Инициализация Firebase без google-services.json — по тем же параметрам,
 * что в v5_4_13.html (проект zagadki-2b560). applicationId совпадает с прежним
 * пакетом, поэтому Android-ключ уже принимается сервером.
 */
object FirebaseInit {
    private var initialized = false

    fun ensure(context: Context) {
        if (initialized) return
        initialized = true
        if (FirebaseApp.getApps(context).isEmpty()) {
            val options = FirebaseOptions.Builder()
                .setApiKey("AIzaSyBw7TK3lqxdJEhFRLjStJ5-oTICJ08EyzU")
                .setApplicationId("1:958636682038:android:duoversus")
                .setProjectId("zagadki-2b560")
                .setStorageBucket("zagadki-2b560.firebasestorage.app")
                .setGcmSenderId("958636682038")
                .build()
            FirebaseApp.initializeApp(context, options)
        }
    }

    fun auth(context: Context): FirebaseAuth {
        ensure(context)
        return FirebaseAuth.getInstance()
    }

    fun db(context: Context): FirebaseFirestore {
        ensure(context)
        val db = FirebaseFirestore.getInstance()
        try {
            db.firestoreSettings = FirebaseFirestoreSettings.Builder()
                .setPersistenceEnabled(true)
                .build()
        } catch (_: Exception) {}
        return db
    }

    /** Web OAuth client ID проекта — нужен Credential Manager для входа через Google. */
    const val GOOGLE_WEB_CLIENT_ID =
        "958636682038-obil6amki8gp7rvk0c7j2mqfm3dtcet8.apps.googleusercontent.com"

    const val AUTH_DOMAIN = "zagadki-2b560.firebaseapp.com"
    const val PROJECT_ID = "zagadki-2b560"
    const val APP_ID = "1:958636682038:web:5e5bb790ead4a2c1da6197"
    const val API_KEY = "AIzaSyBw7TK3lqxdJEhFRLjStJ5-oTICJ08EyzU"
}
