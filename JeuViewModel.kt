package com.example.terraguild

import android.annotation.SuppressLint
import android.app.Application
import android.content.Context
import android.location.Location
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.location.*
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.*
import kotlin.math.cos
import kotlin.math.hypot

data class Position(val lat: Double, val lng: Double, val tempsMs: Long)

data class EtatJeu(
    val position: Position? = null,
    val vitesse: Float? = null,          // km/h, null = non calculable
    val tuiles: Map<Case, Tuile> = emptyMap(),
    val progression: Float = 0f,
    val test: Boolean = false,
    val vitesseTest: Int = 120,          // km/h du joystick à fond
    val maintenant: Long = System.currentTimeMillis(),
    val erreur: String? = null,
) {
    val case get() = position?.let { Case.de(it.lat, it.lng) }
    // Le garde-fou ne vise que le vrai GPS : en mode test on se déplace volontairement vite
    val tropVite get() = !test && (vitesse ?: 0f) > 25f
}

class JeuViewModel(app: Application) : AndroidViewModel(app) {
    private val depot = DepotLocal(app)
    var etat by mutableStateOf(EtatJeu(tuiles = depot.charger().associateBy { it.case })); private set
    var adminMessage by mutableStateOf<String?>(null); private set
    var joyX = 0f
    var joyY = 0f

    fun basculerTest() {
        joyX = 0f; joyY = 0f
        // Vitesse remise à zéro : le retour au vrai GPS n'est pas un "saut"
        etat = etat.copy(test = !etat.test, vitesse = null, progression = 0f,
            position = if (etat.test) null else etat.position ?: Position(48.8566, 2.3522, horloge()))
    }

    /** Vitesse du joystick à fond : 40 → 120 → 400 km/h. */
    fun changerVitesseTest() {
        etat = etat.copy(vitesseTest = when (etat.vitesseTest) { 40 -> 120; 120 -> 400; else -> 40 })
    }

    private fun horloge() = SystemClock.elapsedRealtime()

    // ───────────── Cases (enregistrées sur le téléphone) ─────────────
    private fun definirTuiles(nouvelles: Map<Case, Tuile>) {
        etat = etat.copy(tuiles = nouvelles)
        val liste = nouvelles.values.toList()
        viewModelScope.launch {
            try { depot.enregistrer(liste) }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                Log.e("TerraGuild", "Sauvegarde", e)
                etat = etat.copy(erreur = "Sauvegarde impossible (stockage plein ?)")
            }
        }
    }

    private fun capturer(case: Case) =
        definirTuiles(etat.tuiles + (case to Tuile(case, System.currentTimeMillis())))

    // ───────────── Admin ─────────────
    fun adminSupprimerCase() {
        val c = etat.case ?: run { adminMessage = "Position inconnue"; return }
        val n = if (c in etat.tuiles) 1 else 0
        definirTuiles(etat.tuiles - c)
        adminMessage = "$n case supprimée"
    }

    fun adminSupprimerZone() {
        val c = etat.case ?: run { adminMessage = "Position inconnue"; return }
        val restantes = etat.tuiles.filterKeys { it.zone != c.zone }
        adminMessage = "${etat.tuiles.size - restantes.size} case(s) supprimée(s) dans la zone ${c.zone}"
        definirTuiles(restantes)
    }

    fun adminToutSupprimer() {
        adminMessage = "${etat.tuiles.size} case(s) supprimée(s)"
        definirTuiles(emptyMap())
    }

    /** Capture directement un carré de (2 × rayon + 1) cases de côté autour de moi. */
    fun adminCapturerAutour(rayon: Int) {
        val c = etat.case ?: run { adminMessage = "Position inconnue"; return }
        val now = System.currentTimeMillis()
        val ajout = (-rayon..rayon).flatMap { dy -> (-rayon..rayon).map { dx -> Case(c.y + dy, c.x + dx) } }
            .filter { it !in etat.tuiles }
            .associateWith { Tuile(it, now) }
        definirTuiles(etat.tuiles + ajout)
        adminMessage = "${ajout.size} case(s) ajoutée(s)"
    }

    // ───────────── Position ─────────────
    private fun deplacer(p: Position) {
        val avant = etat.position
        val dt = if (avant == null) 0L else p.tempsMs - avant.tempsMs
        val vitesse = if (avant != null && dt in 1L..9_999L) {
            val r = FloatArray(1)
            Location.distanceBetween(avant.lat, avant.lng, p.lat, p.lng, r)
            r[0] / (dt / 1000f) * 3.6f
        } else null
        etat = etat.copy(position = p, vitesse = vitesse)
    }

    /** Tourne uniquement quand l'écran est visible. */
    suspend fun jouer(context: Context): Unit = coroutineScope {
        // Évite une fausse vitesse au retour d'arrière-plan
        etat = etat.copy(vitesse = null)

        launch { gps(context).collect { if (!etat.test) deplacer(it) } }
        launch {                                  // joystick : vitesse réglable (120 km/h par défaut)
            var dernier = horloge()
            while (true) {
                delay(100)
                val t = horloge()
                val dt = (t - dernier) / 1000.0
                dernier = t
                val p = etat.position
                if (etat.test && p != null) {
                    val norme = hypot(joyX, joyY).coerceAtLeast(1f)
                    val metres = etat.vitesseTest / 3.6 * dt / norme
                    deplacer(Position(
                        p.lat - joyY * metres / 111_320,
                        p.lng + joyX * metres / (111_320 * cos(Math.toRadians(p.lat))), t))
                }
            }
        }
        var cible: Case? = null                   // capture : 3 s dans la même case
        var debut = 0L
        while (true) {
            delay(100)
            val case = etat.case
            val frais = etat.position?.let { horloge() - it.tempsMs < 10_000 } ?: false
            val possible = case != null && frais && !etat.tropVite && case !in etat.tuiles
            if (!possible || case != cible) { cible = case; debut = horloge() }
            val prog = if (possible) ((horloge() - debut) / 3000f).coerceAtMost(1f) else 0f
            etat = etat.copy(progression = prog, maintenant = System.currentTimeMillis())
            if (prog >= 1f) capturer(case!!)
        }
    }

    @SuppressLint("MissingPermission")
    private fun gps(context: Context): Flow<Position> = callbackFlow {
        val client = LocationServices.getFusedLocationProviderClient(context)
        val callback = object : LocationCallback() {
            override fun onLocationResult(res: LocationResult) {
                res.locations.filter { it.accuracy <= 30f }.forEach {
                    trySend(Position(it.latitude, it.longitude, it.elapsedRealtimeNanos / 1_000_000))
                }
            }
        }
        val demande = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1_000L).build()
        client.requestLocationUpdates(demande, callback, Looper.getMainLooper())
        awaitClose { client.removeLocationUpdates(callback) }
    }
}
