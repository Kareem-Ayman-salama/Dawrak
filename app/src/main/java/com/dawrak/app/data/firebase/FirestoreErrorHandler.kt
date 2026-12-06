package com.dawrak.app.data.firebase

import android.util.Log
import com.google.firebase.auth.FirebaseAuth

enum class OperationType {
    CREATE,
    UPDATE,
    DELETE,
    LIST,
    GET,
    WRITE
}

/**
 * Structured Firestore diagnostic error handler.
 * Safe to invoke even when FirebaseApp / FirebaseAuth is not initialized.
 */
fun handleFirestoreError(
    error: Exception,
    operationType: OperationType,
    path: String?
) {
    val authUser = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()
    val uid = authUser?.uid ?: "unauthenticated"
    val email = authUser?.email.orEmpty()
    val emailVerified = authUser?.isEmailVerified ?: false
    val errorMessage = (error.message ?: error.javaClass.simpleName)
        .replace("\\", "\\\\")
        .replace("\"", "\\\"")
    val safePath = (path ?: "<unknown>")
        .replace("\\", "\\\\")
        .replace("\"", "\\\"")

    val diagnosticJson = buildString {
        append("{")
        append("\"error\":\"$errorMessage\",")
        append("\"operationType\":\"${operationType.name}\",")
        append("\"path\":\"$safePath\",")
        append("\"authInfo\":{")
        append("\"userId\":\"$uid\",")
        append("\"email\":\"$email\",")
        append("\"emailVerified\":$emailVerified")
        append("}")
        append("}")
    }

    runCatching {
        Log.e("FirestoreError", "Firestore Error: $diagnosticJson", error)
    }
}
