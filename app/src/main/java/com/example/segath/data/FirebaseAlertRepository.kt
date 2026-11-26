package com.example.segath.data

import com.example.segath.domain.AlertItem
import com.example.segath.domain.AlertSeverity
import com.example.segath.domain.AlertType
import com.example.segath.domain.NewAlert
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

class FirebaseAlertRepository(
    private val db: FirebaseDatabase = FirebaseDatabase.getInstance()
) : AlertRepository {

    override fun observe(uid: String): Flow<List<AlertItem>> = callbackFlow {
        // Las claves de push() están en orden cronológico; se toman las últimas 100.
        val query = db.getReference("users/$uid/alerts").limitToLast(MAX_ALERTS)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val items = snapshot.children
                    .mapNotNull { it.toAlertItem() }
                    .sortedByDescending { it.tsMillis }
                trySend(items)
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(emptyList())
            }
        }
        query.addValueEventListener(listener)
        awaitClose { query.removeEventListener(listener) }
    }

    override suspend fun add(uid: String, alert: NewAlert, tsMillis: Long): Result<Unit> = try {
        val ref = db.getReference("users/$uid/alerts").push()
        ref.setValue(
            mapOf(
                "title" to alert.title,
                "description" to alert.description,
                "severity" to alert.severity.name,
                "type" to alert.type.name,
                "ts" to tsMillis,
                "read" to false
            )
        )
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(UserFacingException("No se pudo guardar la alerta"))
    }

    override suspend fun markRead(uid: String, ids: List<String>): Result<Unit> = try {
        if (ids.isNotEmpty()) {
            val updates = ids.associate { "$it/read" to (true as Any) }
            db.getReference("users/$uid/alerts").updateChildren(updates)
        }
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(UserFacingException("No se pudieron marcar las alertas como leídas"))
    }

    override suspend fun clear(uid: String): Result<Unit> = try {
        db.getReference("users/$uid/alerts").removeValue()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(UserFacingException("No se pudieron borrar las alertas"))
    }

    private fun DataSnapshot.toAlertItem(): AlertItem? {
        val id = key ?: return null
        val title = child("title").getValue(String::class.java) ?: return null
        val ts = child("ts").getValue(Long::class.java) ?: return null
        return AlertItem(
            id = id,
            title = title,
            description = child("description").getValue(String::class.java).orEmpty(),
            tsMillis = ts,
            severity = enumOrDefault(child("severity").getValue(String::class.java), AlertSeverity.WARNING),
            type = enumOrDefault(child("type").getValue(String::class.java), AlertType.GAS),
            read = child("read").getValue(Boolean::class.java) ?: false
        )
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(name: String?, default: T): T =
        runCatching { enumValueOf<T>(name.orEmpty()) }.getOrDefault(default)

    private companion object {
        const val MAX_ALERTS = 100
    }
}
