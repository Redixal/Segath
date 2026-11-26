package com.example.segath.data

import com.example.segath.domain.UserSettings
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

class FirebaseSettingsRepository(
    private val db: FirebaseDatabase = FirebaseDatabase.getInstance()
) : SettingsRepository {

    override fun observe(uid: String): Flow<UserSettings> = callbackFlow {
        val ref = db.getReference("users/$uid/settings")
        val defaults = UserSettings()
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                trySend(
                    UserSettings(
                        push = snapshot.child("push").getValue(Boolean::class.java) ?: defaults.push,
                        highTemp = snapshot.child("highTemp").getValue(Boolean::class.java) ?: defaults.highTemp,
                        celsius = snapshot.child("celsius").getValue(Boolean::class.java) ?: defaults.celsius
                    )
                )
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(defaults)
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    override suspend fun update(uid: String, settings: UserSettings): Result<Unit> = try {
        // Sin await: el listener local refleja el cambio al instante y se sincroniza con red.
        db.getReference("users/$uid/settings").setValue(
            mapOf(
                "push" to settings.push,
                "highTemp" to settings.highTemp,
                "celsius" to settings.celsius
            )
        )
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(UserFacingException("No se pudieron guardar los ajustes"))
    }
}
