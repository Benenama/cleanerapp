package com.cleanerapp.domain

import android.os.Environment
import android.webkit.MimeTypeMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Parcourt le stockage de l'appareil et retourne la liste des fichiers trouvés.
 * Nécessite la permission MANAGE_EXTERNAL_STORAGE (Android 11+) déjà accordée
 * avant l'appel — la vérification est faite côté UI/ViewModel.
 */
class FileSystemScanner {

    // Dossiers système à ignorer pour accélérer le scan et éviter les faux positifs
    private val excludedDirNames = setOf(
        "Android", ".thumbnails", ".trashed", ".cache"
    )

    suspend fun scanAll(): List<ScannedFile> = withContext(Dispatchers.IO) {
        val root = Environment.getExternalStorageDirectory()
        val results = mutableListOf<ScannedFile>()
        scanRecursive(root, results)
        results
    }

    private fun scanRecursive(dir: File, results: MutableList<ScannedFile>) {
        val entries = dir.listFiles() ?: return
        for (entry in entries) {
            when {
                entry.isDirectory -> {
                    if (entry.name !in excludedDirNames && !entry.name.startsWith(".")) {
                        scanRecursive(entry, results)
                    }
                }
                entry.isFile -> {
                    results.add(
                        ScannedFile(
                            path = entry.absolutePath,
                            name = entry.name,
                            sizeBytes = entry.length(),
                            lastModified = entry.lastModified(),
                            mimeType = MimeTypeMap.getSingleton()
                                .getMimeTypeFromExtension(entry.extension.lowercase())
                        )
                    )
                }
            }
        }
    }
}
