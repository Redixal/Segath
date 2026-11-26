package com.example.segath.data

import com.example.segath.domain.AlertItem
import com.example.segath.domain.AuthUser
import com.example.segath.domain.NewAlert
import com.example.segath.domain.SensorReading
import com.example.segath.domain.UserSettings
import kotlinx.coroutines.flow.Flow

/** Error cuyo mensaje se puede mostrar tal cual al usuario. */
class UserFacingException(message: String) : Exception(message)

interface AuthRepository {
    val authState: Flow<AuthUser?>
    suspend fun signIn(email: String, password: String): Result<Unit>
    suspend fun register(name: String, email: String, password: String): Result<Unit>
    suspend fun signInWithGoogleIdToken(idToken: String): Result<Unit>
    suspend fun sendPasswordReset(email: String): Result<Unit>
    fun signOut()
}

interface DeviceRepository {
    fun observeLink(uid: String): Flow<String?>
    suspend fun link(uid: String, deviceId: String, code: String): Result<Unit>
    suspend fun unlink(uid: String): Result<Unit>
    fun observeLatest(deviceId: String): Flow<SensorReading?>
    fun observeRecent(deviceId: String, limit: Int = 60): Flow<List<SensorReading>>
}

interface SettingsRepository {
    fun observe(uid: String): Flow<UserSettings>
    suspend fun update(uid: String, settings: UserSettings): Result<Unit>
}

interface AlertRepository {
    fun observe(uid: String): Flow<List<AlertItem>>
    suspend fun add(uid: String, alert: NewAlert, tsMillis: Long): Result<Unit>
    suspend fun markRead(uid: String, ids: List<String>): Result<Unit>
    suspend fun clear(uid: String): Result<Unit>
}

interface AlertNotifier {
    fun notify(title: String, message: String)
}
