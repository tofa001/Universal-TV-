package com.example.recording

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.IBinder
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.util.DisplayMetrics
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class RecordedClip(
    val id: String,
    val title: String,
    val uri: String,
    val sizeBytes: Long,
    val createdAtMs: Long
)

data class ScreenRecordingState(
    val isRecording: Boolean = false,
    val elapsedSec: Long = 0L,
    val lastMessage: String? = null,
    val errorMessage: String? = null,
    val clips: List<RecordedClip> = emptyList()
)

object ScreenRecorderController {
    private val _state = MutableStateFlow(ScreenRecordingState())
    val state: StateFlow<ScreenRecordingState> = _state.asStateFlow()

    internal fun setRecording(recording: Boolean, elapsed: Long = 0L) {
        _state.update {
            it.copy(
                isRecording = recording,
                elapsedSec = if (recording) elapsed else 0L,
                errorMessage = if (recording) null else it.errorMessage
            )
        }
    }

    internal fun updateElapsed(elapsed: Long) {
        _state.update { it.copy(elapsedSec = elapsed) }
    }

    internal fun setMessage(msg: String?) {
        _state.update { it.copy(lastMessage = msg) }
    }

    internal fun setError(err: String?) {
        _state.update { it.copy(errorMessage = err, isRecording = false, elapsedSec = 0L) }
    }

    internal fun setClips(clips: List<RecordedClip>) {
        _state.update { it.copy(clips = clips) }
    }

    fun clearFeedback() {
        _state.update { it.copy(lastMessage = null, errorMessage = null) }
    }

    fun startService(context: Context, resultCode: Int, data: Intent) {
        val intent = Intent(context, ScreenRecordService::class.java).apply {
            action = ScreenRecordService.ACTION_START
            putExtra(ScreenRecordService.EXTRA_RESULT_CODE, resultCode)
            putExtra(ScreenRecordService.EXTRA_RESULT_DATA, data)
        }
        ContextCompat.startForegroundService(context, intent)
    }

    fun stopService(context: Context) {
        val intent = Intent(context, ScreenRecordService::class.java).apply {
            action = ScreenRecordService.ACTION_STOP
        }
        context.startService(intent)
    }

    suspend fun refreshClips(context: Context) {
        val loaded = withContext(Dispatchers.IO) { loadSavedClips(context) }
        setClips(loaded)
    }

    suspend fun deleteClip(context: Context, clip: RecordedClip): Boolean {
        val ok = withContext(Dispatchers.IO) {
            runCatching {
                val uri = Uri.parse(clip.uri)
                if (uri.scheme == "content") {
                    context.contentResolver.delete(uri, null, null) > 0
                } else {
                    val file = File(uri.path ?: clip.uri)
                    file.exists() && file.delete()
                }
            }.getOrDefault(false)
        }
        refreshClips(context)
        return ok
    }

    private fun loadSavedClips(context: Context): List<RecordedClip> {
        val list = mutableListOf<RecordedClip>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val projection = arrayOf(
                MediaStore.Video.Media._ID,
                MediaStore.Video.Media.DISPLAY_NAME,
                MediaStore.Video.Media.SIZE,
                MediaStore.Video.Media.DATE_ADDED,
                MediaStore.Video.Media.RELATIVE_PATH
            )
            val selection = "${MediaStore.Video.Media.DISPLAY_NAME} LIKE ?"
            val args = arrayOf("UniversalPlayer_%")
            val sort = "${MediaStore.Video.Media.DATE_ADDED} DESC"
            runCatching {
                context.contentResolver.query(
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                    projection,
                    selection,
                    args,
                    sort
                )?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                    val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                    val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                    val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(idCol)
                        val name = cursor.getString(nameCol) ?: context.getString(R.string.rec_default_filename)
                        val size = cursor.getLong(sizeCol)
                        val dateSec = cursor.getLong(dateCol)
                        val contentUri = Uri.withAppendedPath(
                            MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                            id.toString()
                        )
                        list.add(
                            RecordedClip(
                                id = id.toString(),
                                title = name,
                                uri = contentUri.toString(),
                                sizeBytes = size,
                                createdAtMs = dateSec * 1000L
                            )
                        )
                    }
                }
            }
        }
        val legacyDir = File(context.getExternalFilesDir(Environment.DIRECTORY_MOVIES), "UniversalPlayer")
        if (legacyDir.exists()) {
            legacyDir.listFiles()
                ?.filter { it.isFile && it.name.endsWith(".mp4", ignoreCase = true) }
                ?.sortedByDescending { it.lastModified() }
                ?.forEach { f ->
                    list.add(
                        RecordedClip(
                            id = f.absolutePath,
                            title = f.name,
                            uri = Uri.fromFile(f).toString(),
                            sizeBytes = f.length(),
                            createdAtMs = f.lastModified()
                        )
                    )
                }
        }
        return list.sortedByDescending { it.createdAtMs }
    }
}

class ScreenRecordService : Service() {

    companion object {
        const val ACTION_START = "com.example.recording.ACTION_START"
        const val ACTION_STOP = "com.example.recording.ACTION_STOP"
        const val EXTRA_RESULT_CODE = "extra_result_code"
        const val EXTRA_RESULT_DATA = "extra_result_data"
        private const val CHANNEL_ID = "universal_player_screen_record"
        private const val NOTIF_ID = 4102
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var timerJob: Job? = null

    private var mediaProjection: MediaProjection? = null
    private var mediaRecorder: MediaRecorder? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var outputPfd: ParcelFileDescriptor? = null
    private var pendingMediaUri: Uri? = null
    private var currentFileName: String = ""

    private val projectionCallback = object : MediaProjection.Callback() {
        override fun onStop() {
            stopRecordingAndCleanup(userCancelled = true)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                ensureNotificationChannel()
                startCompatForeground()

                val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
                @Suppress("DEPRECATION")
                val resultData = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
                } else {
                    intent.getParcelableExtra(EXTRA_RESULT_DATA)
                }

                if (resultCode != Activity.RESULT_OK || resultData == null) {
                    ScreenRecorderController.setError(getString(R.string.rec_permission_denied))
                    stopSelf()
                    return START_NOT_STICKY
                }
                startCapture(resultCode, resultData)
            }
            ACTION_STOP -> {
                stopRecordingAndCleanup(userCancelled = false)
            }
        }
        return START_NOT_STICKY
    }

    private fun startCompatForeground() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIF_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            )
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    private fun startCapture(resultCode: Int, data: Intent) {
        if (mediaProjection != null) return
        try {
            val mgr = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            val projection = mgr.getMediaProjection(resultCode, data)
            if (projection == null) {
                ScreenRecorderController.setError(getString(R.string.rec_projection_failed))
                stopSelf()
                return
            }
            mediaProjection = projection
            projection.registerCallback(projectionCallback, null)

            val (rawW, rawH, densityDpi) = resolveMetrics()
            // Cap at 1080p max and align to multiple of 16 for broad hardware encoder compatibility
            val scale = minOf(1f, 1920f / maxOf(rawW, rawH).toFloat())
            val width = ((rawW * scale).toInt() / 16) * 16
            val height = ((rawH * scale).toInt() / 16) * 16
            val safeW = width.coerceAtLeast(320)
            val safeH = height.coerceAtLeast(240)

            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            currentFileName = "UniversalPlayer_$stamp.mp4"

            val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(this)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, currentFileName)
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/UniversalPlayer")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
                val uri = contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException(getString(R.string.rec_mediastore_failed))
                pendingMediaUri = uri
                outputPfd = contentResolver.openFileDescriptor(uri, "w")
                    ?: throw IllegalStateException(getString(R.string.rec_fd_failed))
                recorder.setVideoSource(MediaRecorder.VideoSource.SURFACE)
                recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                recorder.setVideoEncoder(MediaRecorder.VideoEncoder.H264)
                recorder.setVideoEncodingBitRate(6_000_000)
                recorder.setVideoFrameRate(30)
                recorder.setVideoSize(safeW, safeH)
                recorder.setOutputFile(outputPfd!!.fileDescriptor)
            } else {
                val outDir = File(getExternalFilesDir(Environment.DIRECTORY_MOVIES), "UniversalPlayer")
                if (!outDir.exists()) outDir.mkdirs()
                val outFile = File(outDir, currentFileName)
                pendingMediaUri = Uri.fromFile(outFile)
                recorder.setVideoSource(MediaRecorder.VideoSource.SURFACE)
                recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                recorder.setVideoEncoder(MediaRecorder.VideoEncoder.H264)
                recorder.setVideoEncodingBitRate(6_000_000)
                recorder.setVideoFrameRate(30)
                recorder.setVideoSize(safeW, safeH)
                recorder.setOutputFile(outFile.absolutePath)
            }

            recorder.prepare()
            val surface = recorder.surface
            virtualDisplay = projection.createVirtualDisplay(
                "UniversalPlayerRecord",
                safeW,
                safeH,
                densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                surface,
                null,
                null
            )
            recorder.start()
            mediaRecorder = recorder

            ScreenRecorderController.setRecording(recording = true, elapsed = 0L)
            timerJob?.cancel()
            timerJob = serviceScope.launch {
                var sec = 0L
                while (true) {
                    delay(1000L)
                    sec++
                    ScreenRecorderController.updateElapsed(sec)
                }
            }
        } catch (t: Throwable) {
            cleanupOnFailure()
            ScreenRecorderController.setError(
                t.message ?: getString(R.string.rec_unsupported)
            )
            stopSelf()
        }
    }

    private fun stopRecordingAndCleanup(userCancelled: Boolean) {
        timerJob?.cancel()
        timerJob = null

        val hadRecorder = mediaRecorder != null
        try {
            mediaRecorder?.run {
                try {
                    stop()
                } catch (_: Throwable) {
                }
                reset()
                release()
            }
        } catch (_: Throwable) {
        }
        mediaRecorder = null

        try {
            virtualDisplay?.release()
        } catch (_: Throwable) {
        }
        virtualDisplay = null

        try {
            mediaProjection?.unregisterCallback(projectionCallback)
            mediaProjection?.stop()
        } catch (_: Throwable) {
        }
        mediaProjection = null

        try {
            outputPfd?.close()
        } catch (_: Throwable) {
        }
        outputPfd = null

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            pendingMediaUri?.let { uri ->
                runCatching {
                    val values = ContentValues().apply {
                        put(MediaStore.Video.Media.IS_PENDING, 0)
                    }
                    contentResolver.update(uri, values, null, null)
                }
            }
        }
        pendingMediaUri = null

        ScreenRecorderController.setRecording(false)
        if (hadRecorder && !userCancelled) {
            ScreenRecorderController.setMessage(getString(R.string.rec_saved_message, currentFileName))
        }
        serviceScope.launch {
            ScreenRecorderController.refreshClips(applicationContext)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun cleanupOnFailure() {
        timerJob?.cancel()
        runCatching { mediaRecorder?.release() }
        mediaRecorder = null
        runCatching { virtualDisplay?.release() }
        virtualDisplay = null
        runCatching {
            mediaProjection?.unregisterCallback(projectionCallback)
            mediaProjection?.stop()
        }
        mediaProjection = null
        runCatching { outputPfd?.close() }
        outputPfd = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            pendingMediaUri?.let { uri ->
                runCatching { contentResolver.delete(uri, null, null) }
            }
        }
        pendingMediaUri = null
    }

    private fun resolveMetrics(): Triple<Int, Int, Int> {
        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = wm.currentWindowMetrics.bounds
            val dpi = resources.displayMetrics.densityDpi
            Triple(bounds.width().coerceAtLeast(640), bounds.height().coerceAtLeast(360), dpi)
        } else {
            val dm = DisplayMetrics()
            @Suppress("DEPRECATION")
            wm.defaultDisplay.getRealMetrics(dm)
            Triple(dm.widthPixels.coerceAtLeast(640), dm.heightPixels.coerceAtLeast(360), dm.densityDpi)
        }
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val existing = mgr.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    getString(R.string.screen_recording_title),
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = getString(R.string.rec_notif_channel_desc)
                }
                mgr.createNotificationChannel(channel)
            }
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, ScreenRecordService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(getString(R.string.rec_notif_text))
            .setOngoing(true)
            .setContentIntent(openIntent)
            .addAction(0, getString(R.string.stop), stopIntent)
            .build()
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }
}
