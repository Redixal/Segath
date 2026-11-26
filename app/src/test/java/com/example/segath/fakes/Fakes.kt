package com.example.segath.fakes

import com.example.segath.data.AlertNotifier
import com.example.segath.data.AlertRepository
import com.example.segath.data.AuthRepository
import com.example.segath.data.DeviceRepository
import com.example.segath.data.SettingsRepository
import com.example.segath.domain.AlertItem
import com.example.segath.domain.AuthUser
import com.example.segath.domain.NewAlert
import com.example.segath.domain.SensorReading
import com.example.segath.domain.UserSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

class FakeAuthRepository : AuthRepository {
    val state = MutableStateFlow<AuthUser?>(null)
    override val authState: Flow<AuthUser?> = state

    override suspend fun signIn(email: String, password: String): Result<Unit> = Result.success(Unit)
    override suspend fun register(name: String, email: String, password: String): Result<Unit> = Result.success(Unit)
    override suspend fun signInWithGoogleIdToken(idToken: String): Result<Unit> = Result.success(Unit)
    override suspend fun sendPasswordReset(email: String): Result<Unit> = Result.success(Unit)
    override fun signOut() {
        state.value = null
    }
}

class FakeDeviceRepository : DeviceRepository {
    /** uid -> deviceId */
    val links = MutableStateFlow<Map<String, String>>(emptyMap())

    /** deviceId -> última lectura */
    val latest = MutableStateFlow<Map<String, SensorReading>>(emptyMap())

    /** deviceId -> historial */
    val recent = MutableStateFlow<Map<String, List<SensorReading>>>(emptyMap())

    val linkCalls = mutableListOf<Triple<String, String, String>>()

    override fun observeLink(uid: String): Flow<String?> = links.map { it[uid] }

    override suspend fun link(uid: String, deviceId: String, code: String): Result<Unit> {
        linkCalls += Triple(uid, deviceId, code)
        links.value = links.value + (uid to deviceId)
        return Result.success(Unit)
    }

    override suspend fun unlink(uid: String): Result<Unit> {
        links.value = links.value - uid
        return Result.success(Unit)
    }

    override fun observeLatest(deviceId: String): Flow<SensorReading?> = latest.map { it[deviceId] }

    override fun observeRecent(deviceId: String, limit: Int): Flow<List<SensorReading>> =
        recent.map { it[deviceId].orEmpty() }
}

class FakeSettingsRepository : SettingsRepository {
    val settings = MutableStateFlow<Map<String, UserSettings>>(emptyMap())

    override fun observe(uid: String): Flow<UserSettings> = settings.map { it[uid] ?: UserSettings() }

    override suspend fun update(uid: String, settings: UserSettings): Result<Unit> {
        this.settings.value = this.settings.value + (uid to settings)
        return Result.success(Unit)
    }
}

class FakeAlertRepository : AlertRepository {
    val items = MutableStateFlow<List<AlertItem>>(emptyList())
    val added = mutableListOf<Pair<String, NewAlert>>()

    override fun observe(uid: String): Flow<List<AlertItem>> = items

    override suspend fun add(uid: String, alert: NewAlert, tsMillis: Long): Result<Unit> {
        added += uid to alert
        items.value = listOf(
            AlertItem(
                id = "a${added.size}",
                title = alert.title,
                description = alert.description,
                tsMillis = tsMillis,
                severity = alert.severity,
                type = alert.type,
                read = false
            )
        ) + items.value
        return Result.success(Unit)
    }

    override suspend fun markRead(uid: String, ids: List<String>): Result<Unit> {
        items.value = items.value.map { if (it.id in ids) it.copy(read = true) else it }
        return Result.success(Unit)
    }

    override suspend fun clear(uid: String): Result<Unit> {
        items.value = emptyList()
        return Result.success(Unit)
    }
}

class FakeNotifier : AlertNotifier {
    val messages = mutableListOf<Pair<String, String>>()

    override fun notify(title: String, message: String) {
        messages += title to message
    }
}
