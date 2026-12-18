package com.example.terraguild

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** Sauvegarde des cases dans un fichier du téléphone : une ligne « y,x,date » par case. */
class DepotLocal(context: Context) {
    private val fichier = File(context.filesDir, "cases.txt")
    private val verrou = Mutex()

    fun charger(): List<Tuile> {
        if (!fichier.exists()) return emptyList()
        return try {
            fichier.readLines().mapNotNull { ligne ->
                val p = ligne.split(',')
                val y = p.getOrNull(0)?.toIntOrNull()
                val x = p.getOrNull(1)?.toIntOrNull()
                val t = p.getOrNull(2)?.toLongOrNull()
                if (p.size == 3 && y != null && x != null && t != null) Tuile(Case(y, x), t) else null
            }
        } catch (e: IOException) {
            Log.e("TerraGuild", "Lecture des cases", e)
            emptyList()
        }
    }

    /** Écrit dans un fichier temporaire puis remplace l'ancien : pas de sauvegarde à moitié écrite. */
    suspend fun enregistrer(tuiles: List<Tuile>) = withContext(Dispatchers.IO) {
        verrou.withLock {
            val tmp = File(fichier.parentFile, "cases.tmp")
            tmp.bufferedWriter().use { w ->
                tuiles.forEach { w.write("${it.case.y},${it.case.x},${it.priseLe}\n") }
            }
            Files.move(tmp.toPath(), fichier.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }
}
