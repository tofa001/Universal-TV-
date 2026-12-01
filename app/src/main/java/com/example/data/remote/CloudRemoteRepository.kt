package com.example.data.remote

import android.content.Context
import androidx.annotation.Keep
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

object RemoteSourceType {
    const val XTREAM = "XTREAM"
    const val M3U = "M3U"
}

object RemoteSyncStatus {
    const val PENDING = "PENDING"
    const val IMPORTED = "IMPORTED"
    const val FAILED = "FAILED"
}

@Keep
@IgnoreExtraProperties
data class RemoteSource(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val sourceType: String = RemoteSourceType.M3U,
    val m3uUrl: String = "",
    val epgUrl: String = "",
    val serverUrl: String = "",
    val username: String = "",
    val password: String = "",
    val deviceLabel: String = "",
    val syncStatus: String = RemoteSyncStatus.PENDING,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

class CloudRemoteRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        check(!uid.isNullOrBlank()) { "User must be signed in with Google before accessing Firestore." }
        return uid
    }

    fun observeRemoteSources(userId: String): Flow<List<RemoteSource>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch; refusing cross-user query." }
        val path = "users/$uid/remote_sources"
        emitAll(
            db.collection("users")
                .document(uid)
                .collection("remote_sources")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        RemoteSource::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw (firestoreError ?: error)
                }
        )
    }

    suspend fun pushRemoteM3u(
        userId: String,
        name: String,
        m3uUrl: String,
        epgUrl: String? = null,
        deviceLabel: String? = null
    ): Result<Unit> {
        var docPath = "users/$userId/remote_sources"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            val trimmedName = name.trim().ifBlank { "Remote M3U" }.take(80)
            val trimmedM3u = m3uUrl.trim()
            require(trimmedM3u.isNotBlank() && trimmedM3u.length <= 2000) {
                "M3U URL must be 1..2000 characters."
            }
            val trimmedEpg = epgUrl?.trim()?.takeIf { it.isNotEmpty() }?.take(2000)
            val trimmedDevice = deviceLabel?.trim()?.takeIf { it.isNotEmpty() }?.take(80)

            val docRef = db.collection("users").document(uid).collection("remote_sources").document()
            docPath = docRef.path

            val payload = buildMap<String, Any?> {
                put("userId", uid)
                put("name", trimmedName)
                put("sourceType", RemoteSourceType.M3U)
                put("m3uUrl", trimmedM3u)
                put("epgUrl", trimmedEpg)
                put("deviceLabel", trimmedDevice)
                put("syncStatus", RemoteSyncStatus.PENDING)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }.filterValues { it != null } as Map<String, Any>

            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun pushRemoteXtream(
        userId: String,
        name: String,
        serverUrl: String,
        username: String,
        password: String,
        deviceLabel: String? = null
    ): Result<Unit> {
        var docPath = "users/$userId/remote_sources"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            val trimmedName = name.trim().ifBlank { "Remote Xtream" }.take(80)
            val trimmedServer = serverUrl.trim()
            val trimmedUser = username.trim()
            val trimmedPass = password.trim()
            require(trimmedServer.isNotBlank() && trimmedServer.length <= 500) {
                "Server URL must be 1..500 characters."
            }
            require(trimmedUser.isNotBlank() && trimmedUser.length <= 128) {
                "Username must be 1..128 characters."
            }
            require(trimmedPass.isNotBlank() && trimmedPass.length <= 128) {
                "Password must be 1..128 characters."
            }
            val trimmedDevice = deviceLabel?.trim()?.takeIf { it.isNotEmpty() }?.take(80)

            val docRef = db.collection("users").document(uid).collection("remote_sources").document()
            docPath = docRef.path

            val payload = buildMap<String, Any?> {
                put("userId", uid)
                put("name", trimmedName)
                put("sourceType", RemoteSourceType.XTREAM)
                put("serverUrl", trimmedServer)
                put("username", trimmedUser)
                put("password", trimmedPass)
                put("deviceLabel", trimmedDevice)
                put("syncStatus", RemoteSyncStatus.PENDING)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }.filterValues { it != null } as Map<String, Any>

            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateSyncStatus(
        userId: String,
        sourceId: String,
        status: String
    ): Result<Unit> {
        var docPath = "users/$userId/remote_sources/$sourceId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user update." }
            require(sourceId.isNotBlank()) { "Source ID must not be blank." }
            require(
                status == RemoteSyncStatus.PENDING ||
                    status == RemoteSyncStatus.IMPORTED ||
                    status == RemoteSyncStatus.FAILED
            ) { "Invalid syncStatus: $status" }

            val docRef = db.collection("users")
                .document(uid)
                .collection("remote_sources")
                .document(sourceId)
            docPath = docRef.path

            docRef.update(
                mapOf(
                    "syncStatus" to status,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteRemoteSource(
        userId: String,
        sourceId: String
    ): Result<Unit> {
        var docPath = "users/$userId/remote_sources/$sourceId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user delete." }
            require(sourceId.isNotBlank()) { "Source ID must not be blank." }
            val docRef = db.collection("users")
                .document(uid)
                .collection("remote_sources")
                .document(sourceId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
