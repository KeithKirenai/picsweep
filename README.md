# ✨ PicSweep (GallerySwiper)

A modern, fluid, and premium Android gallery organizer built with **Jetpack Compose** and **Kotlin**. PicSweep makes clean-up fun by adopting a Tinder-style swipe interface to quickly review your photos, keep what you want, and bin the rest.

---

## 🚀 Key Features

*   **📱 Tinder-Style Swiping**: Swipe **Right** to keep a photo or swipe **Left** to throw it in the trash bin. Drag dynamically with natural, fluid haptic-backed animations.
*   **📳 Haptic Feedback & Vibrations**: Customized micro-vibrations align with your swipe decisions to provide direct sensory confirmation.
*   **🔊 Procedural Audio Synthesizer**: Uses a custom-built low-level PCM audio synthesizer that dynamically generates retro sound effects on-device without using static MP3/WAV files!
*   **🫨 Shake-to-Undo**: Real-time side-to-side accelerometer analysis allows you to just shake your device to instantly undo your last swipe choice.
*   **🗑️ Secure App Bin**: Staged deletion lets you review your trashed photos, restore them, or permanently purge them using modern Android Scoped Storage APIs.
*   **⚙️ Custom Settings**:
    *   Toggle sound effects & vibrations.
    *   Change UI themes.
    *   **Debug/Mock Mode**: Test the app immediately with simulated mock images without needing gallery read permissions!

---

## 🛠️ Technology Stack & Architecture

- **UI Framework**: Modern declarative UI with **Jetpack Compose**.
- **State Management**: **Model-View-ViewModel (MVVM)** pattern with `StateFlow` and structured repository layers.
- **Audio Generation**: Low-level **PCM 16-bit** audio generation (`AudioTrack` API) for synthesizing waveforms (sine waves, envelopes, procedural noise) on the fly.
- **Sensor APIs**: Uses the Android `SensorManager` and `Accelerometer` with high-frequency signature detection (3-shift shake validation) to prevent accidental undo triggers.
- **Local Database**: SQLite-based backend tracking binned items, properties, and restore metadata.
- **Modern Permissions**: Adapts to **Android 13+** (`READ_MEDIA_IMAGES` scoped storage) and legacy storage scopes gracefully.

---

## 🏗️ Getting Started

### Prerequisites
- Android Studio Ladybug or newer.
- JDK 17+.
- An Android device running Android 8.0 (Oreo) or higher (API level 26+).

### Building and Running
1. Clone this repository:
   ```bash
   git clone https://github.com/KeithKirenai/picsweep.git
   cd picsweep
   ```
2. Open the project in **Android Studio**.
3. Let Gradle sync and resolve all dependencies.
4. Run on a physical device (recommended to test shake-to-undo and haptic feedback) or an emulator.

---

## 🎛️ Procedural Audio Synthesizer Details

The sound effects in PicSweep are created procedurally inside [SoundSynthesizer.kt](app/src/main/java/com/example/galleryswiper/ui/SoundSynthesizer.kt). It crafts custom waveforms mathematically at a sample rate of `22050 Hz`:
- **Keep (Right Swipe)**: Generates a clear C5 tonic resolution tone (`523.25 Hz`) with an exponential decay envelope.
- **Trash (Left Swipe)**: Synthesizes a friction/white-noise decay swoosh.
- **Select / Drag**: Rising and falling pop pitches created using short-duration frequency sweeps.
