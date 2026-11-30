# DroidDesk — un vrai bureau externe pour **n'importe quel** Android

Samsung a DeX, Google a le mode bureau des Pixel récents… et les autres ? **DroidDesk** apporte
l'expérience « écran + clavier + souris = PC » à n'importe quel téléphone Android, **sans root**.

Branchez un écran externe (USB-C DisplayPort Alt Mode, adaptateur HDMI, etc.), un clavier et une
souris : DroidDesk détecte l'écran et ouvre automatiquement un **bureau complet** dessus :

- 🖥️ fond d'écran plein écran sur le moniteur externe (l'écran du téléphone reste utilisable)
- 🧭 **barre des tâches** en bas : lanceur d'applications, fenêtres ouvertes, horloge
- 🗂️ **lanceur d'applications** en grille avec recherche (bouton en bas à gauche ou touche `Meta`)
- 🪟 **fenêtres flottantes redimensionnables** en cascade (freeform) pour les applis lancées
- ⌨️ raccourcis clavier : `Meta` = lanceur, `Alt+Tab` / `Meta+Tab` = changer de fenêtre, `Échap` = fermer le lanceur

## Prérequis

- Android 8.0 (API 26) ou plus récent
- Un téléphone dont le port USB-C supporte le **DisplayPort Alt Mode** (la plupart des flagships
  depuis ~2017 et de nombreux milieux de gamme), ou un adaptateur HDMI supporté par l'appareil
- Un écran, un clavier et une souris (Bluetooth ou USB)

Aucune permission spéciale, aucun root : DroidDesk n'utilise que des API publiques Android
(`DisplayManager`, `ActivityOptions.setLaunchDisplayId()`, fenêtres freeform sur écran secondaire).

## Installation

Ouvrez le projet dans **Android Studio** (ou `./gradlew assembleDebug` avec un JDK 17 et le SDK
Android 35 installé ; si `gradle/wrapper/gradle-wrapper.jar` est absent, lancez une fois
`gradle wrapper` avec une installation Gradle locale). Générez l'APK et installez-le.

## Utilisation

1. Ouvrez DroidDesk sur le téléphone et activez la surveillance (bouton dédié, tuile de
   réglages rapides, ou automatiquement au lancement de l'app).
2. Branchez l'écran externe → le bureau se lance tout seul (désactivable dans les réglages).
3. Ouvrez le lanceur et cliquez sur une application : elle s'ouvre en fenêtre sur l'écran externe.
4. Débranchez l'écran → la session bureau se ferme proprement.

## Architecture

```
MainActivity            UI téléphone : statut écran, lancer le bureau, réglages
DesktopService          Service foreground qui écoute DisplayManager (DisplayListener)
                        et lance le bureau dès qu'un écran de présentation est branché
DesktopActivity         Le bureau lui-même, lancé SUR l'écran externe via
                        ActivityOptions.setLaunchDisplayId() :
                        barre des tâches (tâches en cours via ActivityManager.getAppTasks()),
                        lanceur (grille + recherche), raccourcis clavier,
                        fenêtres en cascade via ActivityOptions.setLaunchBounds()
DesktopTileService      Tuile de réglages rapides pour activer/désactiver la surveillance
BootReceiver            Relance la surveillance au boot (optionnel)
SettingsRepository      DataStore : auto-start, boot, horloge, couleur du fond d'écran
```

Points clés :

- `DisplayManager.getDisplays(DISPLAY_CATEGORY_PRESENTATION)` détecte les écrans externes.
- `ActivityOptions.makeBasic().setLaunchDisplayId(id)` + `setLaunchBounds(rect)` ouvre une appli
  en fenêtre redimensionnable sur l'écran externe.
- `ActivityManager.getAppTasks()` + `moveTaskToFront()` alimentent la barre des tâches et le
  `Alt+Tab`.

## Limites connues (sans root)

- Le bureau gère les fenêtres **lancées depuis DroidDesk** ; les applis déjà ouvertes sur le
  téléphone ne migrent pas automatiquement (c'est ce que DeX fait avec des privilèges système).
- Une appli qui déclare explicitement `resizeableActivity="false"` s'ouvrira en plein écran sur
  le moniteur ; on ne peut pas la forcer en fenêtre sans privilèges système.
- Sur Android 15+, activez *Options développeur → Fenêtrege bureau* pour que le système gère
  lui-même les fenêtres sur l'écran externe.

## Roadmap

- [ ] Intégration **Shizuku** pour exécuter des commandes `wm`/`am` système (fenêtrege bureau global)
- [ ] Épinglage d'applis favorites dans la barre des tâches
- [ ] Prise en charge de plusieurs écrans externes simultanés (un bureau par écran)
- [ ] Widgets et barre de menus par fenêtre
- [ ] Mode sans fil (Chromecast / Miracast) en complément du filaire

## Licence

MIT — voir [LICENSE](LICENSE).
