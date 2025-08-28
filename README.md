# VisionTalk Client

## Overview

VisionTalk Client is an Android application specifically designed for **RayNeo X2 smart glasses**. It provides intelligent voice interaction and visual perception capabilities by automatically detecting voice input, capturing environmental photos, and uploading audio and image data to a PC-based multimodal AI pipeline for processing. The system returns a playable audio URL that the client automatically plays.

## System Architecture

```
RayNeo X2 Smart Glasses (Client)
    ↓ Audio Recording + Photo Capture
    ↓ Upload to PC Server
PC Multimodal AI Pipeline (Server)
    ↓ ASR (Speech Recognition)
    ↓ Visual Understanding
    ↓ Local LLM Inference
    ↓ TTS (Text-to-Speech)
    ↓ Return Audio URL
    ↓ Client Playback
```

## Core Features

### Voice Detection
- **Automatic Volume Detection**: Real-time monitoring of environmental volume, automatically starts recording when voice input is detected
- **Silence Detection**: Automatically stops recording after detecting silence to avoid recording invalid audio
- **Configurable Parameters**: Adjustable volume threshold, detection interval, and silence duration

### Photo Capture
- **Real-time Photography**: Automatically captures current environment photo after recording ends
- **CameraX Integration**: High-performance camera functionality using Android CameraX API
- **Image Optimization**: Automatic image rotation and compression processing

### Data Upload
- **Multimodal Data**: Simultaneously uploads audio files (.m4a) and image files (.jpg)
- **HTTP Upload**: Stable network transmission using OkHttp
- **Asynchronous Processing**: Non-blocking upload ensures smooth user experience

### Audio Playback
- **Auto-play**: Automatically plays audio after receiving the audio URL from server
- **Volume Optimization**: Automatically sets maximum volume for clear playback on smart glasses
- **Error Handling**: Comprehensive playback exception handling mechanism

## Technical Features

### Development Stack
- **Language**: Kotlin
- **UI Framework**: Jetpack Compose
- **Camera**: CameraX API
- **Audio**: MediaRecorder + MediaPlayer
- **Network**: OkHttp3
- **Permission Management**: Android Runtime Permissions

### Hardware Integration
- **RayNeo AR SDK**: Integrated Mercury SDK for smart glasses specific functionality
- **Camera Hardware**: Support for built-in smart glasses camera
- **Audio Hardware**: Support for built-in smart glasses microphone and speaker

### Performance Optimization
- **Resource Reuse**: MediaRecorder object reuse to reduce memory allocation
- **Asynchronous Processing**: Network requests and audio processing in background threads
- **Memory Management**: Timely release of Bitmap and MediaPlayer resources

## Installation & Configuration

### Requirements
- Android SDK: 26+ (Android 8.0+)
- Target SDK: 34 (Android 14)
- Compile SDK: 34
- Kotlin Version: 1.8.10
- Gradle Version: 8.1.1

### Dependencies
```kotlin
// Core dependencies
implementation("androidx.camera:camera-core:1.3.0-rc01")
implementation("androidx.camera:camera-camera2:1.3.0-rc01")
implementation("androidx.camera:camera-lifecycle:1.3.0-rc01")
implementation("androidx.camera:camera-view:1.3.0-rc01")
implementation("androidx.camera:camera-extensions:1.3.0-rc01")

// Network requests
implementation("com.squareup.okhttp3:okhttp:4.9.3")

// UI framework
implementation(platform("androidx.compose:compose-bom:2023.09.00"))
implementation("androidx.compose.ui:ui")
implementation("androidx.compose.material3:material3")

// RayNeo AR SDK
implementation(fileTree("libs")) // Contains RayNeoARSDK-For-Android-V0.1.2.aar
```

### Permissions
```xml
<uses-permission android:name="android.permission.CAMERA" />
<uses-permission android:name="android.permission.RECORD_AUDIO" />
<uses-permission android:name="android.permission.INTERNET" />
<uses-permission android:name="android.permission.WRITE_EXTERNAL_STORAGE" />
```

## Usage

### 1. Launch Application
- Install and launch the app on RayNeo X2 smart glasses
- App automatically requests necessary permissions (camera, audio recording, network)

### 2. Voice Interaction
- App automatically enters full-screen camera preview mode after launch
- Speak to the smart glasses, app automatically detects and starts recording
- Automatically takes photo and uploads data after recording ends

### 3. Receive Response
- Server returns audio URL after processing
- App automatically downloads and plays voice response
- Continues listening for new voice input after playback completes

### 4. Exit Application
- Tap anywhere on screen to exit app

## Server Configuration

### Server Address
```kotlin
// Configure server address in MainActivity.kt
private const val BASE_URL = "http://192.168.55.114:5050/process"
```

### Data Format
- **Request Method**: POST
- **Content Type**: multipart/form-data
- **Audio Field**: audio (M4A format)
- **Image Field**: image (JPEG format)

### Response Format
```json
{
    "audio_url": "http://server:port/audio/response.mp3"
}
```

## Configuration Parameters

### Audio Detection Parameters
```kotlin
private val amplitudeThreshold = 180      // Volume threshold
private val checkInterval = 80L           // Detection interval (ms)
private val silenceDuration = 2000L       // Silence duration (ms)
private val minRecordingDuration = 1500L  // Minimum recording duration (ms)
```

### Audio Quality Parameters
```kotlin
setAudioSamplingRate(44100)    // Sample rate: 44.1kHz
setAudioEncodingBitRate(128000) // Bit rate: 128kbps
setAudioChannels(1)            // Channels: Mono
```

### Network Timeout Parameters
```kotlin
connectTimeout(30, TimeUnit.SECONDS)  // Connection timeout
writeTimeout(60, TimeUnit.SECONDS)    // Write timeout
readTimeout(60, TimeUnit.SECONDS)     // Read timeout
```

## Development

### Project Structure
```
app/src/main/java/com/plcoding/cameraxguide/
├── MainActivity.kt          # Main activity with core logic
├── CameraPreview.kt         # Camera preview component
├── MyApplication.kt         # Application class, initializes AR SDK
└── ui/                      # UI related code
    └── theme/               # Theme configuration
```

### Core Classes
- **MainActivity**: Implements voice detection, recording, photo capture, upload and playback
- **CameraPreview**: Jetpack Compose camera preview component
- **MyApplication**: Application initialization, integrates RayNeo AR SDK

### Key Workflow
1. **Initialization**: Check permissions, initialize camera and audio systems
2. **Voice Detection**: Loop detection of volume, trigger recording
3. **Data Collection**: Take photo after recording, prepare upload data
4. **Network Transmission**: Upload audio and image using multipart/form-data
5. **Response Processing**: Receive audio URL and auto-play
6. **Continuous Listening**: Continue detecting new voice input

## Troubleshooting

### Common Issues
1. **Permission Issues**: Ensure camera, audio recording and network permissions are granted
2. **Network Connection**: Check server address and network connection status
3. **Audio Quality**: Adjust volume threshold and recording parameters
4. **Memory Issues**: Check application memory usage

### Debug Information
App uses Android Log system to record key information:
- `AudioDetection`: Audio detection related logs
- `Audio`: Recording related logs
- `Camera`: Camera related logs
- `Upload`: Upload related logs
- `MediaPlayer`: Playback related logs

## Version Information

- **Version**: 1.0
- **Build Version**: 1
- **Minimum Support**: Android 8.0 (API 26)
- **Target Version**: Android 14 (API 34)

---

**Note**: This application is specifically designed for RayNeo X2 smart glasses and requires a PC-based multimodal AI pipeline service to function.
