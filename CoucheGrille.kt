package com.example.terraguild

import android.graphics.*
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Overlay
import kotlin.math.max

class CoucheGrille : Overlay() {
    var etat = EtatJeu()
    private val trait = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 2f; color = 0x33334155
    }
    private val fond = Paint(Paint.ANTI_ALIAS_FLAG)

    private fun rect(map: MapView, c: Case): RectF {
        val no = map.projection.toPixels(GeoPoint((c.y + 1) * PAS, c.x * PAS), Point())
        val se = map.projection.toPixels(GeoPoint(c.y * PAS, (c.x + 1) * PAS), Point())
        return RectF(no.x.toFloat(), no.y.toFloat(), se.x.toFloat(), se.y.toFloat())
    }

    override fun draw(canvas: Canvas, map: MapView, shadow: Boolean) {
        if (shadow) return
        if (map.zoomLevelDouble < ZOOM_DETAIL) apercu(canvas, map) else detail(canvas, map)
        dessinerPosition(canvas, map)
    }

    /** Dézoomé : toutes mes cases, en carrés d'au moins 6 dp pour rester visibles, sans grille. */
    private fun apercu(canvas: Canvas, map: MapView) {
        val mini = 6f * map.resources.displayMetrics.density
        val box = map.projection.boundingBox
        fond.color = 0xCC2563EB.toInt()
        for (t in etat.tuiles.values) {
            val lat = (t.case.y + .5) * PAS
            val lng = (t.case.x + .5) * PAS
            if (lat < box.latSouth || lat > box.latNorth || lng < box.lonWest || lng > box.lonEast) continue
            val r = rect(map, t.case)
            val demi = max(r.width(), mini) / 2f
            canvas.drawRect(r.centerX() - demi, r.centerY() - demi,
                r.centerX() + demi, r.centerY() + demi, fond)
        }
    }

    /** Zoomé : la grille complète, comme avant. */
    private fun detail(canvas: Canvas, map: MapView) {
        val box = map.projection.boundingBox
        val bas = Case.de(box.latSouth, box.lonWest)
        val haut = Case.de(box.latNorth, box.lonEast)
        val tuiles = etat.tuiles

        for (y in bas.y..haut.y) for (x in bas.x..haut.x) {
            val case = Case(y, x)
            val r = rect(map, case)
            if (case in tuiles) {
                fond.color = 0x662563EB
                canvas.drawRect(r, fond)
            }
            canvas.drawRect(r, trait)
        }
    }

    private fun dessinerPosition(canvas: Canvas, map: MapView) {
        etat.position?.let {
            val p = map.projection.toPixels(GeoPoint(it.lat, it.lng), Point())
            val d = map.resources.displayMetrics.density
            fond.color = Color.WHITE
            canvas.drawCircle(p.x.toFloat(), p.y.toFloat(), 10 * d, fond)
            fond.color = 0xFF2563EB.toInt()
            canvas.drawCircle(p.x.toFloat(), p.y.toFloat(), 7 * d, fond)
        }
    }

    companion object { const val ZOOM_DETAIL = 16.0 }
}
