# Clé de signature des releases (CI) — EN SECRET, JAMAIS DANS LE REPO

La clé PKCS12 qui signe les APK (même clé pour toutes les versions, obligatoire pour que
Android accepte les mises à jour) **ne doit plus être commitée** : elle vit dans les
**secrets GitHub Actions** du dépôt.

## Configuration des secrets (à faire une fois, par le propriétaire du repo)

Dans GitHub : *repo → Settings → Secrets and variables → Actions → New repository secret*, créer :

| Secret | Valeur |
|---|---|
| `DROIDDESK_KEYSTORE_B64` | keystore en base64 (voir commande ci-dessous) |
| `DROIDDESK_STORE_PASSWORD` | mot de passe du keystore |
| `DROIDDESK_KEY_ALIAS` | alias de la clé (`droiddesk`) |
| `DROIDDESK_KEY_PASSWORD` | mot de passe de la clé |

Commande pour obtenir le base64 de la clé (elle existe encore dans l'historique git de la
branche `vibe/droiddesk-ci-b889b5`) :

```bash
git show vibe/droiddesk-ci-b889b5:release/droiddesk-release.jks | base64 -w0 > ks.b64
gh secret set DROIDDESK_KEYSTORE_B64 --body-file ks.b64
gh secret set DROIDDESK_STORE_PASSWORD --body <<< "MOT_DE_PASSE"
gh secret set DROIDDESK_KEY_ALIAS --body <<< "droiddesk"
gh secret set DROIDDESK_KEY_PASSWORD --body <<< "MOT_DE_PASSE"
rm ks.b64
```

La CI (`.github/workflows/release.yml`) décode `DROIDDESK_KEYSTORE_B64` dans
`release/droiddesk-release.jks` au moment du build ; le fichier est gitignoré (`*.jks`).

## Si la clé fuit malgré tout

Générer une **nouvelle** clé, re-configurer les 4 secrets, et re-signer toutes les futures
releases avec. ⚠️ Les APK déjà publiés (v0.2.0 → v0.6.1) ne pourront plus être mis à jour
in-app (signature différente) : les utilisateurs devront réinstaller manuellement.

## Repo public ou privé ?

Le repo peut rester **public** : le code et les APK ne sont pas sensibles. Par contre, si le
repo passe en **privé**, l'URL `raw.githubusercontent.com/...` utilisée par la mise à jour
en un bouton de l'app renvoie 404 sans authentification → **l'auto-update cesserait de
fonctionner** (les utilisateurs devraient télécharger l'APK en étant connectés à GitHub).
