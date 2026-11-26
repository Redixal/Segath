package com.example.segath.data

import com.example.segath.domain.AuthUser
import com.example.segath.domain.authErrorMessage
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.userProfileChangeRequest
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class FirebaseAuthRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) : AuthRepository {

    override val authState: Flow<AuthUser?> = callbackFlow {
        val listener = FirebaseAuth.IdTokenListener { firebaseAuth ->
            trySend(firebaseAuth.currentUser?.toAuthUser())
        }
        auth.addIdTokenListener(listener)
        awaitClose { auth.removeIdTokenListener(listener) }
    }

    override suspend fun signIn(email: String, password: String): Result<Unit> = authCall {
        auth.signInWithEmailAndPassword(email.trim(), password).await()
    }

    override suspend fun register(name: String, email: String, password: String): Result<Unit> = authCall {
        val result = auth.createUserWithEmailAndPassword(email.trim(), password).await()
        val trimmedName = name.trim()
        if (trimmedName.isNotEmpty()) {
            result.user?.updateProfile(userProfileChangeRequest { displayName = trimmedName })?.await()
            // Fuerza una nueva emisión del estado para que el nombre llegue a la interfaz.
            result.user?.getIdToken(true)?.await()
        }
    }

    override suspend fun signInWithGoogleIdToken(idToken: String): Result<Unit> = authCall {
        auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
    }

    override suspend fun sendPasswordReset(email: String): Result<Unit> = authCall {
        auth.sendPasswordResetEmail(email.trim()).await()
    }

    override fun signOut() {
        auth.signOut()
    }

    private suspend fun authCall(block: suspend () -> Unit): Result<Unit> = try {
        block()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        val code = when (e) {
            is FirebaseAuthException -> e.errorCode
            is FirebaseNetworkException -> "ERROR_NETWORK_REQUEST_FAILED"
            else -> null
        }
        Result.failure(UserFacingException(authErrorMessage(code)))
    }
}

private fun FirebaseUser.toAuthUser() = AuthUser(
    uid = uid,
    email = email.orEmpty(),
    displayName = displayName?.takeIf { it.isNotBlank() }
)
