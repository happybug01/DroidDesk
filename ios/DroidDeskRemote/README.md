# DroidDesk Remote (iPhone) — app compagnon

App SwiftUI qui se connecte à l'API web de **DroidDesk sur le téléphone Android** (v0.3+) :
statut + écrans détectés, **lancement d'applis à distance**, et **fichiers du téléphone**
(liste, téléchargement vers l'app Fichiers de l'iPhone via la feuille de partage).

Pourquoi une app compagnon et pas « DroidDesk sur iPhone » : le sandbox iOS interdit tout ce qui
fait le bureau (fenêtres libres sur écran externe, services permanents, accès fichiers système,
lancement d'applis tierces en fenêtre). L'iPhone sert ici de télécommande/fichiers vers le
téléphone Android, via le réseau local.

## Prérequis

- Un **Mac avec Xcode 15+** (je ne peux pas compiler/signer d'IPA sans macOS).
- Sur le téléphone Android : DroidDesk v0.3+, bouton **« Accès web depuis un PC »** activé,
  même Wi-Fi que l'iPhone. L'app affiche l'URL (IP:port) et le **token**.
- Un compte Apple (gratuit ou payant).

## Générer l'IPA

1. Ouvrez `ios/DroidDeskRemote.xcodeproj` dans Xcode.
2. Cible `DroidDeskRemote` → *Signing & Capabilities* → **Team** : connectez votre compte Apple
   (équipe personnelle gratuite = signature valable **7 jours**, à renouveler via AltStore ;
   programme développeur payant 99 $/an = **1 an**).
3. Sélectionnez un iPhone branché en USB (ou « Any iOS Device » pour un IPA universel).
4. **Product → Archive**, puis dans l'organiseur : **Distribute App → Custom → Copy App**
   (ou « Development ») → exportez le `.ipa`.
5. Sideloadez l'IPA sur l'iPhone avec **AltStore** (recommandé, renouvelle la signature
   automatiquement), Sideloadly, ou 3uTools.

## Utilisation

1. Lancez **DroidDesk Remote** sur l'iPhone.
2. Renseignez l'**IP**, le **port** et le **token** affichés dans DroidDesk (Android) → *Se connecter*.
3. Onglets : **Statut**, **Applications** (toucher = lancer sur le téléphone), **Fichiers**
   (bouton Télécharger → enregistrer dans Fichiers).

## Notes de sécurité

- Le serveur web de DroidDesk n'écoute que sur l'**IP Wi-Fi du téléphone** et exige le token
  (en-tête `X-DroidDesk-Token` ou `?token=`) : ne partagez pas le token, et n'activez l'accès
  web que sur un Wi-Fi de confiance.
- `Info.plist` autorise le HTTP en local uniquement (`NSAllowsLocalNetworking`), pas sur tout Internet.
