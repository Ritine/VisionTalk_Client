package com.plcoding.cameraxguide

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Bitmap.CompressFormat
import android.graphics.Matrix
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit


class MainActivity : AppCompatActivity() {

    // ============= Public Section =============

    // Permission array (requires CAMERA, RECORD_AUDIO, INTERNET)
    companion object {
        private val APP_PERMISSIONS = arrayOf(
            Manifest.permission.CAMERA,
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.INTERNET
        )
        
        // Server base URL configuration - modify IP address as needed
        // Phone hotspot: http://172.20.10.4:5050, Home Wi-Fi (4THU_6RZZNT): http://192.168.55.114:5050
        private const val BASE_URL = "http://192.168.55.114:5050/process"
    }

    private fun hasRequiredPermissions(): Boolean {
        return APP_PERMISSIONS.all {
            ContextCompat.checkSelfPermission(
                applicationContext,
                it
            ) == PackageManager.PERMISSION_GRANTED
        }
    }
    


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Check permissions
        if (!hasRequiredPermissions()) {
            ActivityCompat.requestPermissions(this, APP_PERMISSIONS, 0)
        }

        // Initialize audio and photo mode
        initAudioAndPhotoMode()
    }

    override fun onDestroy() {
        super.onDestroy()
        // Resource cleanup
        handler.removeCallbacksAndMessages(null)

        try {
            mediaRecorder?.apply {
                stop()
                release()
            }
        } catch (e: Exception) {
            Log.e("Audio", "Error releasing MediaRecorder", e)
        } finally {
            mediaRecorder = null
        }

        mediaPlayer?.release()
        mediaPlayer = null
    }


    // ============= Audio + Photo Mode Related Code =============



    // CameraX for taking photos
    private lateinit var controller: LifecycleCameraController

    // MediaRecorder for audio recording
    private var mediaRecorder: MediaRecorder? = null

    // Recording flag
    private var isRecording = false

    // Audio file path
    private var audioFilePath: String? = null

    // Handler for automatic volume detection loop
    private val handler = Handler(Looper.getMainLooper())

    // Threshold and timing settings (adjustable based on actual environment)
    private val amplitudeThreshold = 180
    private val checkInterval = 80L
    private val silenceDuration = 2000L
    private val minRecordingDuration = 1500L

    private var recordingStartTime: Long = 0
    private var silenceTimer: Handler? = null

    private var mediaPlayer: MediaPlayer? = null

    /**
     * Initialize "Audio + Photo" mode
     */
    private fun initAudioAndPhotoMode() {
        // Initialize CameraX for taking photos
        controller = LifecycleCameraController(applicationContext).apply {
            bindToLifecycle(this@MainActivity)
            setEnabledUseCases(CameraController.IMAGE_CAPTURE)
            isTapToFocusEnabled = false
        }

        // Setup layout: full-screen camera preview + tap anywhere to exit
        setContent {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black) // Set full-screen black background
            ) {
                // Camera preview (currently full-screen, can be modified for thumbnail view)
                CameraPreview(
                    controller = controller,
//                    modifier = Modifier
//                        .size(100.dp) // Resize to 100x100 dp
//                        .align(Alignment.BottomEnd) // Align to bottom-right corner
//                        .padding(16.dp) // Add padding
                      modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onTap = {
                                    // Any tap will be intercepted by this top-level Box
                                    finish() // Single tap to exit app
                                }
                            )
                        }
                )
            }
        }

        // Automatically start volume detection
        startAudioDetection()
    }

    /**
     * Start audio detection loop
     */
    private fun startAudioDetection() {
        try {
            prepareMediaRecorderForAmplitude()

            handler.post(object : Runnable {
                override fun run() {
                    try {
                        val amplitude = mediaRecorder?.maxAmplitude ?: 0
                        Log.d("AudioDetection", "Amplitude = $amplitude")

                        if (amplitude > amplitudeThreshold) {
                            if (!isRecording) startRecording()
                            silenceTimer?.removeCallbacksAndMessages(null)
                            silenceTimer = null
                        } else {
                            if (isRecording && silenceTimer == null) {
                                silenceTimer = Handler(Looper.getMainLooper())
                                silenceTimer?.postDelayed({
                                    stopRecording()
                                }, silenceDuration)
                            }
                        }

                    } catch (e: Exception) {
                        Log.e("AudioDetection", "Error in audio detection loop", e)
                    } finally {
                        handler.postDelayed(this, checkInterval)
                    }
                }
            })
        } catch (e: Exception) {
            Log.e("AudioDetection", "Failed to start audio detection", e)
        }
    }

    /**
     * Configure MediaRecorder audio parameters (unified configuration to avoid code duplication)
     */
    private fun configureMediaRecorder(mediaRecorder: MediaRecorder) {
        mediaRecorder.apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            
            // Set high-quality audio recording parameters
            setAudioSamplingRate(44100)  // 44.1kHz sample rate
            setAudioEncodingBitRate(128000)  // 128kbps bit rate
            setAudioChannels(1)  // Mono recording
        }
    }

    /**
     * Initialize MediaRecorder (for amplitude detection only)
     */
    private fun prepareMediaRecorderForAmplitude() {
        // If MediaRecorder already exists, just reset state; otherwise create new one
        if (mediaRecorder == null) {
            mediaRecorder = MediaRecorder()
        } else {
            mediaRecorder?.reset() // Reset state instead of releasing
        }

        mediaRecorder?.apply {
            // Use unified configuration function
            configureMediaRecorder(this)
            
            // Output to temporary file (for amplitude detection only), formal recording will reset file path later
            setOutputFile(File(getExternalFilesDir(null), "temp.m4a").absolutePath)

            try {
                prepare()
                start()
                Log.d("Audio", "MediaRecorder prepared for amplitude detection")
            } catch (e: IOException) {
                Log.e("MediaRecorder", "Failed to prepare MediaRecorder", e)
            }
        }
    }

    /**
     * Start recording
     */
    private fun startRecording() {
        if (isRecording) return

        val timestamp = System.currentTimeMillis()
        val audioFile = File(getExternalFilesDir(null), "audio_${timestamp}.m4a")
        audioFilePath = audioFile.absolutePath

        try {
            mediaRecorder?.apply {
                stop() // Stop previous recording if any
                reset() // Reset state, reuse object
                
                // Use unified configuration function
                configureMediaRecorder(this)
                
                setOutputFile(audioFilePath)
                prepare()
                start()
                isRecording = true
                recordingStartTime = System.currentTimeMillis()
                Log.d("Audio", "Recording started")
            }
        } catch (e: Exception) {
            Log.e("Audio", "Failed to start recording", e)
            stopRecording() // Release resources on exception
        }
    }

    /**
     * Stop recording
     */
    private fun stopRecording() {
        if (!isRecording) return

        try {
            val duration = System.currentTimeMillis() - recordingStartTime
            isRecording = false

            mediaRecorder?.apply {
                stop()
                reset() // Only reset state, don't release object
            }
            // Don't set to null, keep object reuse

            silenceTimer?.removeCallbacksAndMessages(null)
            silenceTimer = null

            if (duration < minRecordingDuration) {
                Log.d("Audio", "Recording too short, discarding file.")
                audioFilePath?.let {
                    File(it).takeIf { file -> file.exists() }?.delete()
                }
                // Reinitialize MediaRecorder to continue amplitude detection
                prepareMediaRecorderForAmplitude()
                return
            }

            audioFilePath?.let {
                val audioFile = File(it)
                if (audioFile.exists()) {
                    // After recording, take photo and upload
                    takePhoto(controller) { bitmap ->
                        uploadAudioAndPhoto(audioFile, bitmap)
                    }
                }
            }

            // Reinitialize MediaRecorder to continue amplitude detection
            prepareMediaRecorderForAmplitude()
        } catch (e: Exception) {
            Log.e("Audio", "Failed to stop recording", e)
        }
    }

    /**
     * Take photo
     */
    private fun takePhoto(
        controller: LifecycleCameraController,
        onPhotoTaken: (Bitmap) -> Unit
    ) {
        controller.takePicture(
            ContextCompat.getMainExecutor(applicationContext),
            object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    super.onCaptureSuccess(image)
                    val matrix = Matrix().apply {
                        postRotate(image.imageInfo.rotationDegrees.toFloat())
                    }
                    val rotatedBitmap = Bitmap.createBitmap(
                        image.toBitmap(),
                        0,
                        0,
                        image.width,
                        image.height,
                        matrix,
                        true
                    )
                    onPhotoTaken(rotatedBitmap)
                    image.close()
                }

                override fun onError(exception: ImageCaptureException) {
                    super.onError(exception)
                    Log.e("Camera", "Couldn't take photo: ", exception)
                }
            }
        )
    }

    /**
     * Upload audio + photo
     */
    private fun uploadAudioAndPhoto(audioFile: File, bitmap: Bitmap) {
        val client = getOkHttpClient()

        // Convert Bitmap to byte array
        val stream = ByteArrayOutputStream()
        bitmap.compress(CompressFormat.JPEG, 100, stream)
        val byteArray = stream.toByteArray()

        // Create RequestBody
        val audioRequestBody =
            audioFile.asRequestBody("audio/mpeg".toMediaTypeOrNull())
        val imageRequestBody =
            byteArray.toRequestBody("image/jpeg".toMediaTypeOrNull(), 0, byteArray.size)

        // Construct multipart/form-data
        val timestamp = System.currentTimeMillis()
        val requestBody = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("audio", audioFile.name, audioRequestBody)
            .addFormDataPart("image", "frame_${timestamp}.jpg", imageRequestBody)
            .build()

        val request = Request.Builder()
            .url(BASE_URL) // Use configured server address
            .post(requestBody)
            .build()

        // Asynchronous request
        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                Log.e("Upload", "Failed to upload audio and photo", e)
            }

            override fun onResponse(call: Call, response: Response) {
                if (response.isSuccessful) {
                    val jsonString = response.body?.string() ?: ""
                    Log.d("Upload", "Response JSON: $jsonString")

                    val jsonObject = JSONObject(jsonString)
                    // Backend returned audio URL field, example uses "audio_url"
                    val outputUrl = jsonObject.optString("audio_url", "")

                    runOnUiThread {
                        if (outputUrl.isNotEmpty()) {
                            playOutput(outputUrl)
                        } else {
                            Log.e("Upload", "Output URL is empty")
                        }
                    }
                } else {
                    Log.e("Upload", "Failed, code: ${response.code}")
                }
            }
        })
    }

    /**
     * Play audio returned from backend
     */
    private fun playOutput(outputUrl: String) {
        mediaPlayer?.release()
        mediaPlayer = MediaPlayer().apply {
            try {
                // Get AudioManager and set STREAM_ALARM volume to maximum
                val audioManager =
                    applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                val maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_ALARM)
                audioManager.setStreamVolume(AudioManager.STREAM_ALARM, maxVolume, 0)

                // Set MediaPlayer audio stream type
                setAudioStreamType(AudioManager.STREAM_ALARM)

                // Configure data source and prepare asynchronously
                setDataSource(outputUrl)
                prepareAsync()

                // Set listeners
                setOnPreparedListener { mp ->
                    mp.start()
                }
                setOnCompletionListener {
                    it.release()
                    mediaPlayer = null
                }
                setOnErrorListener { mp, what, extra ->
                    Log.e("MediaPlayer", "Error: what=$what, extra=$extra")
                    mp.release()
                    mediaPlayer = null
                    true
                }
            } catch (e: Exception) {
                Log.e("MediaPlayer", "Error init player", e)
                release()
                mediaPlayer = null
            }
        }
    }

    /**
     * Get OkHttpClient
     */
    private fun getOkHttpClient(): OkHttpClient {
        return OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS) // Set connection timeout
            .writeTimeout(60, TimeUnit.SECONDS)   // Set write timeout
            .readTimeout(60, TimeUnit.SECONDS)    // Set read timeout
            .build()
    }
}