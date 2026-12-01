# Clé de signature des releases (CI)

`droiddesk-release.jks` est la clé PKCS12 utilisée pour signer **toutes** les APK publiés
(v0.2.0 → v0.6.1 et suivantes). Android exige la **même signature** pour qu'une mise à jour
s'installe par-dessus une ancienne version — c'est pourquoi cette clé est dans le repo et
utilisée par la CI (`.github/workflows/release.yml`, mots de passe : `droiddesk`).

⚠️ **Risque** : n'importe qui peut lire ce fichier et signer un faux « DroidDesk ».
Atténuation : l'app ne télécharge les mises à jour que depuis ce dépôt GitHub
(`version.json` → `raw.githubusercontent.com/happybug01/DroidDesk/...`), et le serveur web
exige un token. Pour un projet public plus sérieux, déplacer la clé dans les
[GitHub Actions secrets](https://docs.github.com/en/actions/security-for-github-actions/security-guides/using-secrets-in-github-actions)
et la retirer du repo.
