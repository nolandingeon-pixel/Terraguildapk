package com.example.terraguild

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import kotlin.math.hypot
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Configuration.getInstance().userAgentValue = packageName
        setContent { MaterialTheme(colorScheme = lightColorScheme()) { Racine() } }
    }
}

@Composable
private fun Racine() {
    val context = LocalContext.current
    val fine = Manifest.permission.ACCESS_FINE_LOCATION
    var autorise by remember {
        mutableStateOf(context.checkSelfPermission(fine) == PackageManager.PERMISSION_GRANTED)
    }
    val demande = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        autorise = it[fine] == true
    }
    val demander = { demande.launch(arrayOf(fine, Manifest.permission.ACCESS_COARSE_LOCATION)) }
    LaunchedEffect(Unit) { if (!autorise) demander() }

    if (autorise) EcranJeu() else Box(Modifier.fillMaxSize(), Alignment.Center) {
        Button(onClick = { demander() }) { Text("Autoriser la position précise") }
    }
}

@Composable
private fun EcranJeu(vm: JeuViewModel = viewModel()) {
    val context = LocalContext.current.applicationContext
    val cycle = LocalLifecycleOwner.current
    LaunchedEffect(cycle) { cycle.repeatOnLifecycle(Lifecycle.State.STARTED) { vm.jouer(context) } }
    val etat = vm.etat
    val couche = remember { CoucheGrille() }

    var centre by remember { mutableStateOf<Position?>(null) }
    var suivre by remember { mutableStateOf(true) }          // la carte suit ma position
    var ajuster by remember { mutableIntStateOf(0) }         // demandes "voir toutes mes cases"
    val dernierAjuste = remember { IntArray(1) }
    var panneauAdmin by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                MapView(ctx).apply {
                    setTileSource(TileSourceFactory.MAPNIK)
                    setMultiTouchControls(true)
                    zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
                    setMinZoomLevel(3.0)                      // on peut dézoomer très loin
                    controller.setZoom(18.5)
                    overlays.add(couche)
                    // Un vrai glissement du doigt arrête le suivi (sinon le GPS ramène la carte)
                    var dx = 0f; var dy = 0f
                    setOnTouchListener { _, e ->
                        when (e.actionMasked) {
                            MotionEvent.ACTION_DOWN -> { dx = e.x; dy = e.y }
                            MotionEvent.ACTION_MOVE ->
                                if (e.pointerCount == 1 && hypot(e.x - dx, e.y - dy) > 24f) suivre = false
                        }
                        false
                    }
                    onResume()
                }
            },
            update = { map ->
                couche.etat = etat
                if (suivre) etat.position?.takeIf { it.lat != centre?.lat || it.lng != centre?.lng }?.let {
                    map.controller.setCenter(GeoPoint(it.lat, it.lng))
                    centre = it
                }
                if (ajuster != dernierAjuste[0]) {
                    dernierAjuste[0] = ajuster
                    voirToutesMesCases(map, etat.tuiles.values.toList())
                }
                map.invalidate()
            },
            onRelease = { it.onDetach() },
        )

        Column(Modifier.align(Alignment.TopCenter).safeDrawingPadding().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val message = etat.erreur ?: when {
                etat.position == null -> "Recherche du GPS…"
                etat.tropVite -> "Trop rapide : capture bloquée"
                etat.progression > 0f -> "Capture en cours…"
                etat.case in etat.tuiles -> "Cette case est à toi"
                else -> "Explore pour conquérir"
            }
            Bandeau("$message · ${etat.tuiles.size} cases", Color.White)
            if (etat.progression > 0f)
                LinearProgressIndicator(progress = { etat.progression }, Modifier.fillMaxWidth())
        }

        Column(Modifier.align(Alignment.BottomEnd).safeDrawingPadding().padding(16.dp),
            horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!suivre) FilledTonalButton({ suivre = true; centre = null }) { Text("📍 Recentrer") }
            if (etat.tuiles.isNotEmpty())
                FilledTonalButton({ suivre = false; ajuster++ }) { Text("🗺️ Toutes mes cases") }
            FilledTonalButton({ panneauAdmin = true }) { Text("🛠 Admin") }
            if (BuildConfig.DEBUG) {
                if (etat.test)
                    FilledTonalButton(vm::changerVitesseTest) { Text("Vitesse : ${etat.vitesseTest} km/h") }
                FilledTonalButton(vm::basculerTest) {
                    Text(if (etat.test) "Quitter le test" else "Joystick Test")
                }
            }
        }
        if (BuildConfig.DEBUG && etat.test)
            Joystick(Modifier.align(Alignment.BottomStart).safeDrawingPadding().padding(24.dp)) { x, y ->
                vm.joyX = x; vm.joyY = y
            }
        Text("© OpenStreetMap", Modifier.align(Alignment.BottomCenter).safeDrawingPadding(),
            color = Color.DarkGray, style = MaterialTheme.typography.labelSmall)
        if (panneauAdmin) PanneauAdmin(vm) { panneauAdmin = false }
    }
}

/** Cadre la carte sur l'ensemble de mes cases. */
private fun voirToutesMesCases(map: MapView, tuiles: List<Tuile>) {
    if (tuiles.isEmpty()) return
    val lats = tuiles.map { (it.case.y + .5) * PAS }
    val lngs = tuiles.map { (it.case.x + .5) * PAS }
    val marge = 0.001
    val zone = BoundingBox(lats.max() + marge, lngs.max() + marge, lats.min() - marge, lngs.min() - marge)
    map.post { map.zoomToBoundingBox(zone, true, 96) }
}

@Composable
private fun Bandeau(texte: String, couleur: Color) =
    Surface(color = couleur, shape = MaterialTheme.shapes.large, shadowElevation = 2.dp) {
        Text(texte, Modifier.padding(horizontal = 16.dp, vertical = 10.dp), color = Color(0xFF0F172A))
    }

@Composable
private fun Joystick(modifier: Modifier, onMove: (Float, Float) -> Unit) {
    var pouce by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    Box(modifier.size(120.dp).clip(CircleShape).background(Color(0x55334155))
        .pointerInput(Unit) {
            val rayon = size.width / 2f
            val relacher = { pouce = androidx.compose.ui.geometry.Offset.Zero; onMove(0f, 0f) }
            detectDragGestures(onDragEnd = relacher, onDragCancel = relacher) { change, delta ->
                change.consume()
                val p = pouce + delta
                pouce = if (p.getDistance() > rayon) p * (rayon / p.getDistance()) else p
                onMove(pouce.x / rayon, pouce.y / rayon)
            }
        }, Alignment.Center) {
        Box(Modifier.offset { IntOffset(pouce.x.roundToInt(), pouce.y.roundToInt()) }
            .size(48.dp).clip(CircleShape).background(Color.White))
    }
}
