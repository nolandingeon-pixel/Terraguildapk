package com.example.terraguild

import kotlin.math.floor

const val PAS = 0.0005
const val TAILLE_ZONE = 20                      // zone de 20x20 cases (~1 km)

data class Case(val y: Int, val x: Int) {
    val id get() = "${y}_$x"
    val zone get() = "${Math.floorDiv(y, TAILLE_ZONE)}_${Math.floorDiv(x, TAILLE_ZONE)}"

    companion object {
        // 1 / PAS = 2000 (multiplier limite les erreurs d'arrondi)
        fun de(lat: Double, lng: Double) = Case(floor(lat * 2000).toInt(), floor(lng * 2000).toInt())
    }
}

/** Une case capturée, enregistrée sur le téléphone. */
data class Tuile(val case: Case, val priseLe: Long)
