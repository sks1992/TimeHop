package sk.sksv.timepassapp.core.firebase

import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageException

data class FirebaseServiceStatus(
    val name: String,
    val state: String,
    val detail: String,
)

/**
 * Verifies google-services config (including Google Sign-In client ID),
 * probes Email/Password Auth, queries Firestore from the server, and probes Storage.
 */
fun checkFirebaseConnection(onResult: (List<FirebaseServiceStatus>) -> Unit) {
    val statuses = linkedMapOf<String, FirebaseServiceStatus>()

    fun publish() {
        onResult(statuses.values.toList())
    }

    val auth: FirebaseAuth
    try {
        val app = FirebaseApp.getInstance()
        val projectId = app.options.projectId ?: "missing project id"
        val context = app.applicationContext
        val webClientResId = context.resources.getIdentifier(
            "default_web_client_id",
            "string",
            context.packageName,
        )
        val hasWebClient = webClientResId != 0 &&
            context.getString(webClientResId).isNotBlank()
        statuses["App"] = FirebaseServiceStatus(
            "App",
            "Connected",
            "Project $projectId",
        )
        statuses["Google Sign-In Config"] = if (hasWebClient) {
            FirebaseServiceStatus(
                "Google Sign-In Config",
                "Ready",
                "default_web_client_id is present",
            )
        } else {
            FirebaseServiceStatus(
                "Google Sign-In Config",
                "Missing",
                "oauth_client is empty in google-services.json",
            )
        }
        auth = FirebaseAuth.getInstance()
    } catch (error: Exception) {
        statuses["App"] = FirebaseServiceStatus(
            "App",
            "Failed",
            error.message ?: "Firebase did not initialize",
        )
        onResult(statuses.values.toList())
        return
    }
    statuses["Email/Password Auth"] = FirebaseServiceStatus(
        "Email/Password Auth",
        "Checking",
        "Checking Email/Password provider",
    )
    statuses["Firestore"] = FirebaseServiceStatus(
        "Firestore",
        "Checking",
        "Waiting for server response",
    )
    statuses["Storage"] = FirebaseServiceStatus(
        "Storage",
        "Checking",
        "Waiting for the bucket",
    )
    publish()

    auth.signInWithEmailAndPassword(
        "connection-check@timehop.invalid",
        "connection-check-pass",
    ).addOnSuccessListener {
        statuses["Email/Password Auth"] = FirebaseServiceStatus(
            "Email/Password Auth",
            "Connected",
            "Email/Password sign-in is enabled",
        )
        publish()
    }.addOnFailureListener { error ->
        val code = (error as? FirebaseAuthException)?.errorCode
        val enabled = error is FirebaseAuthInvalidUserException ||
            error is FirebaseAuthInvalidCredentialsException ||
            code == "ERROR_USER_NOT_FOUND" ||
            code == "ERROR_INVALID_CREDENTIAL" ||
            code == "ERROR_WRONG_PASSWORD"
        statuses["Email/Password Auth"] = if (enabled) {
            FirebaseServiceStatus(
                "Email/Password Auth",
                "Connected",
                "Email/Password sign-in is enabled",
            )
        } else if (code == "ERROR_OPERATION_NOT_ALLOWED") {
            FirebaseServiceStatus(
                "Email/Password Auth",
                "Failed",
                "Email/Password sign-in is disabled in Firebase Console",
            )
        } else {
            FirebaseServiceStatus(
                "Email/Password Auth",
                "Failed",
                error.message ?: "Email/Password check failed",
            )
        }
        publish()
    }

    FirebaseFirestore.getInstance()
        .collection("_timehop_connection")
        .limit(1)
        .get(Source.SERVER)
        .addOnSuccessListener {
            statuses["Firestore"] = FirebaseServiceStatus(
                "Firestore",
                "Connected",
                "Server database responded",
            )
            publish()
        }
        .addOnFailureListener { error ->
            val firestoreError = error as? FirebaseFirestoreException
            val message = error.message ?: "Firestore did not respond"
            val rulesDenied = firestoreError?.code ==
                FirebaseFirestoreException.Code.PERMISSION_DENIED &&
                message.contains("insufficient permissions", ignoreCase = true)
            statuses["Firestore"] = if (rulesDenied) {
                FirebaseServiceStatus(
                    "Firestore",
                    "Connected",
                    "Server responded. Security rules blocked the test read.",
                )
            } else {
                FirebaseServiceStatus(
                    "Firestore",
                    "Failed",
                    message,
                )
            }
            publish()
        }

    FirebaseStorage.getInstance()
        .reference
        .child("_timehop_connection")
        .metadata
        .addOnSuccessListener {
            statuses["Storage"] = FirebaseServiceStatus(
                "Storage",
                "Connected",
                "Bucket responded",
            )
            publish()
        }
        .addOnFailureListener { error ->
            val code = (error as? StorageException)?.errorCode
            val reachedBucket = code == StorageException.ERROR_OBJECT_NOT_FOUND ||
                code == StorageException.ERROR_NOT_AUTHORIZED
            statuses["Storage"] = if (reachedBucket) {
                FirebaseServiceStatus("Storage", "Connected", "Bucket responded")
            } else {
                FirebaseServiceStatus(
                    "Storage",
                    "Failed",
                    error.message ?: "Storage did not respond",
                )
            }
            publish()
        }
}
