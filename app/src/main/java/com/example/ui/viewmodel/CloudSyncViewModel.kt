package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.remote.CloudRemoteRepository
import com.example.data.remote.RemoteSource
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface CloudUiState<out T> {
    data object Loading : CloudUiState<Nothing>
    data class Success<T>(val data: T) : CloudUiState<T>
    data class Error(val message: String) : CloudUiState<Nothing>
}

class CloudSyncViewModel(
    private val repository: CloudRemoteRepository,
    private val currentUserId: String
) : ViewModel() {

    val remoteSourcesState: StateFlow<CloudUiState<List<RemoteSource>>> =
        repository.observeRemoteSources(currentUserId)
            .map<List<RemoteSource>, CloudUiState<List<RemoteSource>>> { CloudUiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing remote sources", rootError)
                emit(CloudUiState.Error(rootError.message ?: "Failed to sync cloud sources"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = CloudUiState.Loading
            )

    private val _isWorking = MutableStateFlow(false)
    val isWorking: StateFlow<Boolean> = _isWorking.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages = _messages.asSharedFlow()

    fun pushM3uToCloud(
        name: String,
        m3uUrl: String,
        epgUrl: String? = null,
        deviceLabel: String? = null,
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isWorking.value = true
            val res = repository.pushRemoteM3u(currentUserId, name, m3uUrl, epgUrl, deviceLabel)
            _isWorking.value = false
            res.fold(
                onSuccess = {
                    _messages.tryEmit("Sent M3U link to Cloud Sync.")
                    onComplete(true)
                },
                onFailure = { err ->
                    _messages.tryEmit(err.message ?: "Cloud upload failed.")
                    onComplete(false)
                }
            )
        }
    }

    fun pushXtreamToCloud(
        name: String,
        serverUrl: String,
        username: String,
        password: String,
        deviceLabel: String? = null,
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isWorking.value = true
            val res = repository.pushRemoteXtream(
                currentUserId,
                name,
                serverUrl,
                username,
                password,
                deviceLabel
            )
            _isWorking.value = false
            res.fold(
                onSuccess = {
                    _messages.tryEmit("Sent Xtream account to Cloud Sync.")
                    onComplete(true)
                },
                onFailure = { err ->
                    _messages.tryEmit(err.message ?: "Cloud upload failed.")
                    onComplete(false)
                }
            )
        }
    }

    fun markSyncStatus(sourceId: String, status: String) {
        viewModelScope.launch {
            repository.updateSyncStatus(currentUserId, sourceId, status)
        }
    }

    fun deleteRemoteSource(sourceId: String) {
        viewModelScope.launch {
            repository.deleteRemoteSource(currentUserId, sourceId).fold(
                onSuccess = { _messages.tryEmit("Removed from Cloud Sync.") },
                onFailure = { err -> _messages.tryEmit(err.message ?: "Delete failed.") }
            )
        }
    }

    private companion object {
        const val TAG = "CloudSyncVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
