package app.dadsaga

import androidx.core.content.FileProvider

/**
 * The app's own `FileProvider`, through which the phone's camera app writes the one photo the dad takes into the
 * app's cache (ADR-0103 §3). A subclass, as `FileProvider`'s documentation advises; not exported, so only an intent's
 * grant for one shot opens a file, and it maps only `CameraShots/`.
 */
class CameraShotProvider : FileProvider(R.xml.camera_shots) {
    companion object {
        /** Its authority under [packageName], as the manifest names it. */
        fun authority(packageName: String) = "$packageName.camerashots"
    }
}
