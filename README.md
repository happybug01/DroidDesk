# DroidDesk — un vrai bureau externe pour **n'importe quel** Android

> **Bureau façon DeX pour tout Android, sans root** : écran USB-C/HDMI + clavier/souris = vrai bureau
> (multi-fenêtres, barre des tâches, navigateur, fichiers, mode Jeux manette, accès web depuis un PC).
> Gratuit & open-source (MIT) — APK signés prêts à installer dans [`apk/`](apk/).

Samsung a DeX, Google a le mode bureau des Pixel récents… et les autres ? **DroidDesk** apporte
l'expérience « écran + clavier + souris = PC » à n'importe quel téléphone Android, **sans root**.

Branchez un écran externe (USB-C DisplayPort Alt Mode, adaptateur HDMI, etc.), un clavier et une
souris : DroidDesk détecte l'écran et ouvre automatiquement un **bureau complet** dessus.
**Pas de moniteur ?** Deux autres modes : le bureau peut tourner **sur l'écran du téléphone**
(bouton « Bureau sur cet écran »), et un **accès web depuis n'importe quel PC** du même Wi-Fi
(bouton « Accès web ») pour consulter/téléverser vos fichiers et lancer des applis à distance :

- 🖥️ fond d'écran plein écran sur le moniteur externe (l'écran du téléphone reste utilisable)
- 🧭 **barre des tâches** flottante en bas : lanceur, fenêtres ouvertes, clic long = ramener / réduire / fermer
- 🪟 **plusieurs fenêtres ouvertes en même temps**, en cascade, redimensionnables et déplaçables (freeform)
- 🗂️ **lanceur d'applications** en grille avec recherche et tuiles arrondies (bouton en bas à gauche ou touche `Meta`), animé
- 🌐 **navigateur léger intégré** (WebView) : barre d'adresse, précédent / suivant / recharger / accueil, barre de progression
- 🧠 **mémoire de session** : les fenêtres ouvertes, leur position et leur ordre sont enregistrés automatiquement et **restaurés au prochain lancement du bureau**
- 📁 **explorateur de fichiers intégré** au bureau (deuxième icône du lanceur) : photos, vidéos, musiques, téléchargements — ouvrez-les ou partagez-les d'un clic
- 🌐 **accès web (PC sur le même Wi-Fi)** : serveur local **HTTPS (TLS, port 8443)** + **HTTP en secours (8080)**, toutes interfaces, protégé par token — page web avec liste des fichiers (téléchargement / envoi vers Téléchargements), lancement d'applis et statut de la session. **Liens courts** : `https://dd.local:8443/CODE` (mDNS, natif Mac/iPhone/Android ; Windows = IP affichée) ou `http://<IP-wifi>:8080/CODE` — token 8 caractères, paramètre court `?t=`
- 🔒 **Sécurité (v0.6)** : certificat auto-signé embarqué dans l'app (CN=dd.local) ; au 1er accès le navigateur avertit → « Avancé → Continuer » (normal). Le token `?t=` reste obligatoire. Pour un certificat de confiance, passez par un reverse proxy (ex. Caddy). Le HTTP 8080 reste disponible en secours
- 🎮 **Mode Jeux « DroidDesk Arcade »** (style SteamOS) : grand carrousel de cartes pour vos jeux (`ApplicationInfo.CATEGORY_GAME`), navigable **à la manette** (D-pad / stick = déplacer, A = jouer, B = quitter) ou au clavier/souris
- ✨ **Interface retravaillée (v0.4)** : en-tête dégradé avec logo et version, cartes arrondies, boutons icônes, barre des tâches avec liseré, panneau d'accueil en carte, sections dans les réglages
- 🔄 **Mise à jour en un bouton (v0.4)** : l'app vérifie automatiquement `version.json` sur GitHub au démarrage ; si une version plus récente existe, un bouton **Télécharger et installer** télécharge uniquement le nouvel APK (avec progression) puis ouvre l'installateur système — aucun téléchargement si déjà à jour
- ⌨️ raccourcis clavier : `Meta` = lanceur, `Alt+Tab` / `Meta+Tab` = changer de fenêtre, `Échap` = fermer le lanceur

## Téléchargement

👉 APK signé prêt à installer (v0.6.2) : [apk/app-release-v0.6.2.apk](apk/app-release-v0.6.2.apk) — installable directement sur le téléphone (activez « sources inconnues »). Anciennes versions : [v0.6.1](apk/app-release-v0.6.1.apk), [v0.6.0](apk/app-release-v0.6.0.apk), [v0.5.1](apk/app-release-v0.5.1.apk), [v0.5.0](apk/app-release-v0.5.0.apk), [v0.4.0](apk/app-release-v0.4.0.apk), [v0.3.0](apk/app-release-v0.3.0.apk), [v0.2.0](apk/app-release-v0.2.0.apk).

### Dépannage « accès web depuis un PC » (v0.6)
- Le téléphone et le PC doivent être sur le **même Wi-Fi** ; couper le **VPN** des deux côtés
- Sur le routeur, désactiver **« isolation client » / « AP isolation »** (bloque téléphone↔PC)
- Autoriser les **ports 8443 et 8080** entrants dans le pare-feu du PC
- Liens : `https://dd.local:8443/CODE` (HTTPS ; avertissement certificat auto-signé au 1er accès → « Continuer ») ou `http://dd.local:8080/CODE` en secours, et les variantes avec l'IP affichée
- Sur Mac/iPhone, `dd.local` marche sans rien installer ; sur Windows, Bonjour est requis pour `.local`, sinon utilisez l'IP affichée dans l'app
- Le token est dans l'URL (`?t=`) : ne le partagez pas

La mise à jour peut aussi se faire **depuis l'app** : bouton « Vérifier les mises à jour » (vérification auto au lancement), téléchargement automatique du nouvel APK si besoin, puis installateur système. La version installée est affichée dans l'en-tête, et la carte « Mises à jour » compare **installée vs dernière version connue** (ex. « Installée : v0.5.0 · Dernière : v0.5.1 — à jour ✓ »).

## Prérequis

- Android 8.0 (API 26) ou plus récent
- Un téléphone dont le port USB-C supporte le **DisplayPort Alt Mode** (la plupart des flagships
  depuis ~2017 et de nombreux milieux de gamme), ou un adaptateur HDMI supporté par l'appareil
- Un écran, un clavier et une souris (Bluetooth ou USB)

Aucune permission spéciale, aucun root : DroidDesk n'utilise que des API publiques Android
(`DisplayManager`, `ActivityOptions.setLaunchDisplayId()`, fenêtres freeform sur écran secondaire).

## Publier une release (CI automatique)

La CI (`.github/workflows/release.yml`) construit et signe l'APK à chaque **tag** :

```bash
git tag v0.7.0
git push origin v0.7.0
```

→ GitHub Actions : installe JDK 17 + SDK 35 + Gradle 8.10.2, build `:app:assembleRelease`
signé avec la **clé de signature stockée en secret Actions** (`DROIDDESK_KEYSTORE_B64` + mots de
passe — voir `release/README.md` ; la clé n'est plus dans le repo, elle est gitignorée), vérifie
la signature (`apksigner`), puis **commit automatiquement sur `main`** : `apk/app-release-v0.7.0.apk`
+ `version.json` mis à jour → les utilisateurs voient « Mise à jour disponible » dans l'app.
L'APK est aussi uploadé en artifact du run.

⚠️ Le dépôt doit rester **public** pour que la mise à jour en un bouton fonctionne
(`raw.githubusercontent.com` exige une authentification sur un dépôt privé).

## Compilation depuis les sources

Ouvrez le projet dans **Android Studio**, ou en ligne de commande avec un JDK 17 + SDK Android 35 :

```bash
./gradlew :app:assembleRelease   # APK signé si DROIDDESK_KEYSTORE + mots de passe sont définis
./gradlew :app:assembleDebug     # APK de debug (signé avec la clé debug)
```

(Si `gradle/wrapper/gradle-wrapper.jar` est absent, lancez une fois `gradle wrapper` avec une
installation Gradle locale.)

## Utilisation

1. Installez l'APK, ouvrez DroidDesk et activez la surveillance (bouton dédié, tuile de réglages
   rapides, ou automatiquement au lancement de l'app).
2. Branchez l'écran externe → le bureau se lance tout seul (désactivable dans les réglages).
3. Ouvrez le lanceur et cliquez sur une application : elle s'ouvre en fenêtre sur l'écran externe.
   Plusieurs applis peuvent être ouvertes en même temps ; la barre des tâches permet de passer de
   l'une à l'autre (`Alt+Tab` aussi).
4. **Mémoire** : débranchez l'écran, rebranchez-le plus tard (même téléphone, même écran) → vos
   fenêtres se rouvrent à leur place. Réglage « Restaurer la session » + bouton « Effacer la
   session enregistrée » dans les réglages.
5. Le navigateur léger est la première icône du lanceur.

## Architecture

```
MainActivity            UI téléphone : statut écran, lancer le bureau, réglages
DesktopService          Service foreground qui écoute DisplayManager (DisplayListener)
                        et lance le bureau dès qu'un écran de présentation est branché
DesktopActivity         Le bureau, lancé SUR l'écran externe via setLaunchDisplayId() :
                        barre des tâches (ActivityManager.getAppTasks / moveTaskToFront /
                        AppTask.finishAndRemoveTask), lanceur animé, fenêtres en cascade via
                        setLaunchBounds(), raccourcis clavier, restauration de session
BrowserActivity         Navigateur léger intégré (WebView) ouvert en fenêtre sur l'écran externe
FilesActivity           Explorateur de fichiers du téléphone (MediaStore), ouvert en fenêtre
GameModeActivity        Mode Jeux style SteamOS : carrousel de jeux, navigation manette
                        (onKeyDown D-pad/BUTTON_A/B + onGenericMotionEvent stick) ou clavier/souris
WebServer               Serveur HTTP local (ServerSocket, token) : /api/files, /api/file,
                        /api/upload, /api/apps, /api/launch, /api/status, /api/session + page web
SessionRepository       DataStore : fenêtres ouvertes (package, position, ordre) par écran,
                        sauvegardées en continu et restaurées au lancement
DesktopTileService      Tuile de réglages rapides pour activer/désactiver la surveillance
BootReceiver            Relance la surveillance au boot (optionnel)
SettingsRepository      DataStore : auto-start, boot, horloge, restauration de session, fond d'écran
```

## Pourquoi pas sur iPhone ? (comparaison avec XeOS)

On a évalué l'option iPhone : l'app **XeOS** ([externaldisplayiphone.com](https://externaldisplayiphone.com),
App Store `id6758286241`) propose la même idée — un « bureau » sur écran externe — mais **c'est payant**
(essai 7 jours, puis 4,99 $/semaine, 14,99 $/an ou ~30 $ à vie) et surtout **iOS bloque tout au niveau du
sandbox** : les « fenêtres » de XeOS sont limitées à son propre navigateur / applis web / outils internes,
les vraies applis iOS ne peuvent pas y apparaître (sa propre FAQ le reconnaît). C'est donc **plus compliqué
et moins puissant**.

| | DroidDesk (Android, ce projet) | XeOS (iPhone) |
|---|---|---|
| Prix | **Gratuit, open-source (MIT)** | Payant (abonnement ou ~30 $ à vie) |
| Fenêtres | **Vraies fenêtres d'applis** (freeform, API publiques) | Coquille interne à l'app (navigateur + web apps) |
| Multi-fenêtres | Oui, système | Oui, mais uniquement dans XeOS |
| Fichiers | Vrais fichiers du téléphone (MediaStore) | Limité au bac à sable de l'app |
| Bureau sans écran / PC faible | Oui (écran du téléphone + accès web LAN) | Navigateur web uniquement |
| Mode jeux manette | Oui (DroidDesk Arcade) | Cloud gaming web uniquement |

Sur iPhone, le complément utile reste notre app compagnon **DroidDesk Remote** (`ios/`) pour piloter le
bureau Android depuis l'iPhone.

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
- [ ] Onglets dans le navigateur intégré, favoris
- [ ] Mode sans fil (Chromecast / Miracast) en complément du filaire

## Licence

MIT — voir [LICENSE](LICENSE).
