# TerraGuild 0.3 (100 % sur le téléphone)

Plus de Firebase, plus de compte : tes cases sont enregistrées dans le téléphone (fichier `cases.txt`).
Elles survivent à la fermeture de l'app et aux mises à jour. Elles sont effacées si tu désinstalles l'app.

- Dézoom jusqu'au niveau 3 : toutes tes cases s'affichent en carrés bleus. Boutons « Toutes mes cases » et « Recentrer ».
- Joystick test : 120 km/h par défaut, bouton « Vitesse » (40 / 120 / 400 km/h).
- Panel admin (🛠 Admin) : stats, supprimer la case / la zone / tout, capturer 5×5 ou 21×21 autour de toi (pratique pour tester le dézoom).

## Créer l'APK avec GitHub

1. github.com > New repository > nom `terraguild` > Create repository.
2. « uploading an existing file » > glisse le CONTENU du dossier TerraGuild (app, gradle, .github, build.gradle.kts…) > Commit changes.
3. Onglet Actions > Build APK > Run workflow.
4. Quand c'est vert (5 à 8 min) : clique sur le run > Artifacts > TerraGuild-debug-apk > dézippe > app-debug.apk.
