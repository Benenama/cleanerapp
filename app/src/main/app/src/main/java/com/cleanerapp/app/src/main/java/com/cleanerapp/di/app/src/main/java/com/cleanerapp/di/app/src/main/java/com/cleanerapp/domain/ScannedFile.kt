package com.cleanerapp.domain

/**
 * Représente un fichier trouvé lors du scan de l'appareil.
 */
data class ScannedFile(
    val path: String,
    val name: String,
    val sizeBytes: Long,
    val lastModified: Long,
    val mimeType: String?
)

/**
 * Un groupe de fichiers identiques (même contenu).
 * [keepCandidate] est le fichier suggéré à conserver (le plus ancien par défaut),
 * les autres sont des doublons proposés à la suppression.
 */
data class DuplicateGroup(
    val hash: String,
    val files: List<ScannedFile>
) {
    val keepCandidate: ScannedFile
        get() = files.minBy { it.lastModified }

    val duplicates: List<ScannedFile>
        get() = files.filter { it.path != keepCandidate.path }

    val wastedBytes: Long
        get() = duplicates.sumOf { it.sizeBytes }
}
