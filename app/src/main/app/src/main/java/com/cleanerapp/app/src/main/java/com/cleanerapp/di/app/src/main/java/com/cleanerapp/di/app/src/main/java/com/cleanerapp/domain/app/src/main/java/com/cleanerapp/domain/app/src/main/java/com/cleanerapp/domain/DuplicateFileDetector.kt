package com.cleanerapp.domain

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

/**
 * Détecte les fichiers en double sur l'appareil.
 *
 * Stratégie en 3 passes pour rester rapide sur de gros volumes de fichiers :
 *  1) Grouper par taille exacte (deux fichiers de tailles différentes ne peuvent
 *     jamais être identiques -> élimine 90%+ des comparaisons inutiles).
 *  2) Pour les fichiers qui partagent une taille, calculer un hash rapide sur le
 *     premier bloc (ex: 4 Ko) afin d'éliminer les faux positifs peu coûteux.
 *  3) Pour les survivants, calculer un hash complet (SHA-256) afin de confirmer
 *     une égalité strictement exacte avant de proposer la suppression.
 *
 * Aucune suppression automatique : la fonction retourne uniquement des groupes,
 * c'est l'UI qui demande confirmation à l'utilisateur avant toute suppression.
 */
class DuplicateFileDetector {

    companion object {
        private const val QUICK_HASH_BYTES = 4096L
        private const val MIN_FILE_SIZE_BYTES = 4096L // ignore les fichiers < 4 Ko (peu utile)
    }

    suspend fun findDuplicates(files: List<ScannedFile>): List<DuplicateGroup> =
        withContext(Dispatchers.Default) {

            // Étape 1 : grouper par taille
            val bySize = files
                .filter { it.sizeBytes >= MIN_FILE_SIZE_BYTES }
                .groupBy { it.sizeBytes }
                .filterValues { it.size > 1 }

            // Étape 2 : hash rapide (premier bloc) pour affiner, en parallèle
            val candidateGroups = bySize.values.flatMap { sameSize ->
                sameSize
                    .groupBy { quickHashSafe(it.path) }
                    .filterValues { it.size > 1 }
                    .values
            }

            // Étape 3 : hash complet (SHA-256) en parallèle, pour confirmation exacte
            val fullHashResults = candidateGroups.map { group ->
                async {
                    group.groupBy { fullHashSafe(it.path) }
                        .filterKeys { it.isNotEmpty() }
                        .filterValues { it.size > 1 }
                }
            }.awaitAll()

            fullHashResults
                .flatMap { it.entries }
                .map { (hash, group) -> DuplicateGroup(hash = hash, files = group) }
                .sortedByDescending { it.wastedBytes }
        }

    private fun quickHashSafe(path: String): String = try {
        val file = File(path)
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(QUICK_HASH_BYTES.toInt())
            val read = input.read(buffer)
            if (read > 0) digest.update(buffer, 0, read)
        }
        digest.digest().joinToString("") { "%02x".format(it) }
    } catch (e: Exception) {
        "unreadable_${path.hashCode()}"
    }

    private fun fullHashSafe(path: String): String = try {
        val file = File(path)
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(1 shl 16) // 64 Ko
            var read: Int
            while (input.read(buffer).also { read = it } != -1) {
                digest.update(buffer, 0, read)
            }
        }
        digest.digest().joinToString("") { "%02x".format(it) }
    } catch (e: Exception) {
        ""
    }
}
