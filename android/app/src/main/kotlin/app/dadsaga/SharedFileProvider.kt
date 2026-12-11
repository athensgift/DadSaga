package app.dadsaga

import androidx.core.content.FileProvider

/**
 * The app's own `FileProvider` (ADR-0103 §3, ADR-0123 §5): the phone's camera app writes the one photo the dad takes
 * into the app's cache through it, and the app the dad shares his film with reads that film through it. A subclass, as
 * `FileProvider`'s documentation advises; not exported, so only an intent's grant for one file opens it, and it maps
 * only the cache's `CameraShots/` and `SagaFilms/`.
 */
class SharedFileProvider : FileProvider(R.xml.shared_files) {
    companion object {
        /** Its authority under [packageName], as the manifest names it. */
        fun authority(packageName: String) = "$packageName.files"
    }
}
