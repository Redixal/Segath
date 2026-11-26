package com.example.segath.data

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.example.segath.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlin.coroutines.cancellation.CancellationException

object GoogleSignInHelper {

    /**
     * Pide a Credential Manager una cuenta de Google y devuelve su ID token.
     * `default_web_client_id` lo genera el plugin google-services desde google-services.json.
     */
    suspend fun getIdToken(activityContext: Context): Result<String> = try {
        val option = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(activityContext.getString(R.string.default_web_client_id))
            .build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        val result = CredentialManager.create(activityContext).getCredential(activityContext, request)
        val credential = result.credential
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            Result.success(GoogleIdTokenCredential.createFrom(credential.data).idToken)
        } else {
            Result.failure(UserFacingException("No se pudo iniciar sesión con Google"))
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: GetCredentialCancellationException) {
        Result.failure(UserFacingException("Inicio de sesión cancelado"))
    } catch (e: NoCredentialException) {
        Result.failure(UserFacingException("No hay cuentas de Google disponibles en este teléfono"))
    } catch (e: Exception) {
        Result.failure(UserFacingException("No se pudo iniciar sesión con Google"))
    }
}
