package com.dawrak.app.data.firebase

import android.content.Context
import com.example.R
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOf

/**
 * Safe runtime Firebase configuration gate.
 * Allows the app and Demo Mode to launch cleanly without google-services.json
 * or real Firebase credentials, while automatically activating live Firebase
 * when valid configuration resources are provided.
 */
object FirebaseRuntimeGate {

    private const val WEB_CLIENT_ID_RESOURCE_NAME = "default_web_client_id"

    fun getDatabaseId(context: Context): String {
        return runCatching {
            context.applicationContext.getString(R.string.firestore_database_id).trim()
        }.getOrDefault("")
    }

    /**
     * Resolves default_web_client_id dynamically so the project compiles and runs
     * cleanly without google-services.json, and automatically picks up the generated
     * resource when google-services.json is added later without duplicate string errors.
     */
    fun getWebClientId(context: Context): String {
        return runCatching {
            val appCtx = context.applicationContext
            val resId = appCtx.resources.getIdentifier(
                WEB_CLIENT_ID_RESOURCE_NAME,
                "string",
                appCtx.packageName
            )
            if (resId != 0) appCtx.getString(resId).trim() else ""
        }.getOrDefault("")
    }

    fun isFirebaseAppInitialized(context: Context): Boolean {
        return runCatching {
            val appCtx = context.applicationContext
            if (FirebaseApp.getApps(appCtx).isNotEmpty()) {
                true
            } else {
                val options = FirebaseOptions.fromResource(appCtx)
                if (options != null && !options.applicationId.isNullOrBlank()) {
                    FirebaseApp.initializeApp(appCtx, options) != null
                } else {
                    false
                }
            }
        }.getOrDefault(false)
    }

    /**
     * Live Firebase mode requires:
     * 1. Initialized FirebaseApp (from google-services.json resources)
     * 2. Non-blank named Firestore database ID (firestore_config.xml)
     * 3. Non-blank Google OAuth web client ID (default_web_client_id)
     */
    fun isLiveFirebaseConfigured(context: Context): Boolean {
        return isFirebaseAppInitialized(context) &&
            getDatabaseId(context).isNotBlank() &&
            getWebClientId(context).isNotBlank()
    }

    fun currentUserOrNull(context: Context): FirebaseUser? {
        if (!isLiveFirebaseConfigured(context)) return null
        return runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()
    }

    fun authStateFlowOrNull(context: Context): Flow<FirebaseUser?> {
        if (!isLiveFirebaseConfigured(context)) return flowOf(null)
        val auth = runCatching { FirebaseAuth.getInstance() }.getOrNull() ?: return flowOf(null)
        return callbackFlow {
            val listener = FirebaseAuth.AuthStateListener { trySend(it.currentUser) }
            auth.addAuthStateListener(listener)
            awaitClose { auth.removeAuthStateListener(listener) }
        }
    }
}
