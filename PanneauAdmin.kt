package com.example.terraguild

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

private class Confirmation(val question: String, val action: () -> Unit)

/** Panel admin local : tout est enregistré sur le téléphone. */
@Composable
fun PanneauAdmin(vm: JeuViewModel, onFermer: () -> Unit) {
    val etat = vm.etat
    var confirmation by remember { mutableStateOf<Confirmation?>(null) }
    val case = etat.case

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(
            Modifier.safeDrawingPadding().padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text("🛠 Panel admin", style = MaterialTheme.typography.headlineSmall)
                TextButton(onFermer) { Text("Fermer") }
            }

            vm.adminMessage?.let { Text(it, color = MaterialTheme.colorScheme.primary) }

            Carte {
                Text("Statistiques", style = MaterialTheme.typography.titleMedium)
                Text("Cases capturées : ${etat.tuiles.size}")
                if (case != null) {
                    val dansZone = etat.tuiles.keys.count { it.zone == case.zone }
                    Text("Case actuelle : ${case.id} · zone ${case.zone}")
                    Text("Cases dans cette zone (~1 km) : $dansZone")
                } else Text("Position inconnue (GPS en recherche)")
            }

            Carte {
                Text("Où je suis", style = MaterialTheme.typography.titleMedium)
                Button(vm::adminSupprimerCase, enabled = case != null) { Text("Supprimer cette case") }
                Button(
                    { confirmation = Confirmation("Supprimer la zone ${case?.zone} (~1 km) ?") { vm.adminSupprimerZone() } },
                    enabled = case != null,
                ) { Text("Supprimer la zone") }
                OutlinedButton({ vm.adminCapturerAutour(2) }, enabled = case != null) {
                    Text("Capturer 5×5 autour de moi")
                }
                OutlinedButton({ vm.adminCapturerAutour(10) }, enabled = case != null) {
                    Text("Capturer 21×21 autour de moi")
                }
            }

            Carte {
                Text("Danger", style = MaterialTheme.typography.titleMedium)
                Button(
                    { confirmation = Confirmation("Supprimer TOUTES tes ${etat.tuiles.size} cases ?") { vm.adminToutSupprimer() } },
                    enabled = etat.tuiles.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text("Tout supprimer") }
            }
        }
    }

    confirmation?.let { c ->
        AlertDialog(
            onDismissRequest = { confirmation = null },
            title = { Text(c.question) },
            text = { Text("Cette action est irréversible.") },
            confirmButton = { TextButton({ c.action(); confirmation = null }) { Text("Supprimer") } },
            dismissButton = { TextButton({ confirmation = null }) { Text("Annuler") } },
        )
    }
}

@Composable
private fun Carte(contenu: @Composable ColumnScope.() -> Unit) =
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = contenu)
    }
