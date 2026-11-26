package com.example.segath.data

import com.example.segath.domain.SensorReading
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseException
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout

class FirebaseDeviceRepository(
    private val db: FirebaseDatabase = FirebaseDatabase.getInstance()
) : DeviceRepository {

    override fun observeLink(uid: String): Flow<String?> = callbackFlow {
        val ref = db.getReference("users/$uid/link/deviceId")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                trySend(snapshot.getValue(String::class.java))
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(null)
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    /**
     * La escritura necesita confirmación del servidor, porque las reglas validan el código.
     * Si las reglas la rechazan es "Permission denied".
     */
    override suspend fun link(uid: String, deviceId: String, code: String): Result<Unit> = try {
        withTimeout(LINK_TIMEOUT_MS) {
            db.getReference("users/$uid/link")
                .setValue(mapOf("deviceId" to deviceId, "code" to code))
                .await()
        }
        Result.success(Unit)
    } catch (e: TimeoutCancellationException) {
        Result.failure(UserFacingException("Sin conexión. Revisa tu internet e intenta de nuevo"))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        val denied = e is DatabaseException && e.message.orEmpty().contains("Permission denied", ignoreCase = true)
        Result.failure(
            UserFacingException(
                if (denied) {
                    "ID o código incorrectos. Verifica que el módulo esté encendido y haya enviado datos al menos una vez"
                } else {
                    "No se pudo vincular el módulo. Intenta de nuevo"
                }
            )
        )
    }

    override suspend fun unlink(uid: String): Result<Unit> = try {
        // Sin await: el cambio local se refleja de inmediato y se sincroniza cuando haya red.
        db.getReference("users/$uid/link").removeValue()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(UserFacingException("No se pudo desvincular el módulo"))
    }

    override fun observeLatest(deviceId: String): Flow<SensorReading?> = callbackFlow {
        val ref = db.getReference("devices/$deviceId/latest")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                @Suppress("UNCHECKED_CAST")
                trySend(parseReading(snapshot.value as? Map<String, Any?>))
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(null)
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    override fun observeRecent(deviceId: String, limit: Int): Flow<List<SensorReading>> = callbackFlow {
        // Las claves de push() ya están en orden cronológico; no hace falta índice.
        val query = db.getReference("devices/$deviceId/readings").limitToLast(limit)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                @Suppress("UNCHECKED_CAST")
                val readings = snapshot.children
                    .mapNotNull { parseReading(it.value as? Map<String, Any?>) }
                    .sortedBy { it.tsMillis }
                trySend(readings)
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(emptyList())
            }
        }
        query.addValueEventListener(listener)
        awaitClose { query.removeEventListener(listener) }
    }

    private companion object {
        const val LINK_TIMEOUT_MS = 10_000L
    }
}
