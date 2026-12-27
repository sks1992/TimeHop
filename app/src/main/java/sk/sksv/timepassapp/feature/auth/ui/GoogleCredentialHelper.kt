package sk.sksv.timepassapp.feature.auth.ui

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import sk.sksv.timepassapp.R

/** Outcome of launching the Android Credential Manager Google sign-in sheet. */
sealed interface GoogleCredentialOutcome {
    data class Success(val idToken: String) : GoogleCredentialOutcome
    data object Cancelled : GoogleCredentialOutcome
    data class Error(val message: String) : GoogleCredentialOutcome
}

/** Requests a Google ID token from Credential Manager using the project's Web Client ID. */
suspend fun requestGoogleIdToken(context: Context): GoogleCredentialOutcome {
    val webClientResId = context.resources.getIdentifier(
        "default_web_client_id",
        "string",
        context.packageName,
    )
    val serverClientId = if (webClientResId != 0) context.getString(webClientResId) else ""
    if (serverClientId.isBlank()) {
        return GoogleCredentialOutcome.Error(
            "Google Sign-In is not configured. Check google-services.json.",
        )
    }

    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(false)
        .setServerClientId(serverClientId)
        .setAutoSelectEnabled(false)
        .build()

    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    return try {
        val credentialManager = CredentialManager.create(context)
        val response = credentialManager.getCredential(
            context = context,
            request = request,
        )
        val credential = response.credential
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val googleCredential = GoogleIdTokenCredential.createFrom(credential.data)
            GoogleCredentialOutcome.Success(googleCredential.idToken)
        } else {
            GoogleCredentialOutcome.Error("Unexpected credential returned by Google Sign-In")
        }
    } catch (_: GetCredentialCancellationException) {
        GoogleCredentialOutcome.Cancelled
    } catch (_: NoCredentialException) {
        GoogleCredentialOutcome.Error(
            "No Google account available on this device. Add one in Settings or use email.",
        )
    } catch (exception: GoogleIdTokenParsingException) {
        GoogleCredentialOutcome.Error(
            exception.localizedMessage ?: "Failed to read Google ID token",
        )
    } catch (exception: GetCredentialException) {
        GoogleCredentialOutcome.Error(
            exception.localizedMessage ?: "Google Sign-In failed",
        )
    }
}
