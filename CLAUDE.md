# CLAUDE.md

Guide pour Claude Code (claude.ai/code) dans ce dépôt. À lire avant d'ouvrir le code :
il évite de tout relire à chaque session. Vérifier un point précis dans le source reste
nécessaire (les chiffres de lignes et les versions dérivent).

## Ce que c'est

**DomoWallDock** : appli Android (kiosque) qui transforme une tablette en tableau de bord mural
pour **Home Assistant** ou **Gladys Assistant**. Dérivé (GPL-3) de
[WallDock](https://github.com/psycho1807/WallDock) de psycho1807 (`origin` = amont GitHub,
lecture seule). Kotlin + quelques classes Java, sans Compose (vues classiques + WebView).
Interface en fr / en / de / es.

- Identifiant : `fr.mcflypartages.domowalldock`, code dans le paquet **`app.walldock`**
  (volontaire : fusions depuis l'amont plus simples). Ne pas renommer le paquet.
- Remotes : `forgejo` = `ssh://forgejo@192.168.20.2:2222/McFly/DomoWallDock.git` (**la référence**),
  `origin` = amont. Le `main` local du clone suit l'amont GitHub : toujours partir de `forgejo/main`.
- Miroir public GitHub `McFlyPartages/DomoWallDock` (push mirror Forgejo, 8 h). Il ne copie **pas** les releases.

## Règles de travail (héritées de `/opt/workspace/CLAUDE.md`)

- Jamais de commit ni de checkout dans `/opt/workspace/walldock` (checkout principal). Worktree :
  `cd "$(/opt/workspace/.claude/scripts/worktree.sh walldock <branche> forgejo/main)"`
  (`android7` : `... android7 forgejo/android7`).
- Jamais de push sur `main` : branche + PR Forgejo (API, token `~/.config/forgejo-token`).
- Auteur des commits : `McFly <mcfly@mcflypartages.fr>` + `Co-Authored-By` Claude.
- **Aucune solution reposant sur ADB** : l'appli doit être utilisable par tout le monde.
- Jarvis reste dans l'appli (suppression demandée puis annulée) : ne pas la reproposer.
- Pas de régression d'anonymat : README/docs sont publics (miroir GitHub), sans IP ni noms internes.

## Compiler, tester

Le LXC n'a que 2 Go : **toujours** passer par le script, jamais `gradle` directement
(un Gradle à tas par défaut a déjà fait redémarrer le conteneur et coupé la session).

```bash
~/.local/android-toolchain/build.sh <worktree> assembleGithubDebug
~/.local/android-toolchain/build.sh <worktree> testGithubDebugUnitTest        # Robolectric
~/.local/android-toolchain/build.sh <worktree> lintVitalAnalyzeGithubRelease  # SEUL, avant la release
~/.local/android-toolchain/build.sh <worktree> assembleGithubRelease          # signé, voir ci-dessous
```

- Sortie résumée par le script ; journal complet : `~/.local/android-toolchain/build.log`.
- Sur `android7`, lancer lint et assemble **séparément** (Metaspace OOM sinon).
- Saveurs `github` (complète, mises à jour par l'appli, service d'accessibilité) et `play`
  (sans les deux). Les tâches courantes utilisent `github`.
- Signature : exporter `WALLDOCK_KEYSTORE=~/.config/gladyswalldock/release.p12` et
  `WALLDOCK_KEY_PASSWORD` (contenu de `~/.config/gladyswalldock/keystore-pass`) ; alias `gladyswalldock`
  (nom historique, ne pas changer). **Ne jamais afficher ni commiter** ces fichiers ; sans la clé,
  plus de mise à jour par-dessus l'appli installée. APK produits rangés dans `.worktrees/walldock/apk/`.
- Pas de CI Forgejo, pas d'émulateur (pas de KVM) : rien ne tourne sur Android ici.
  Le seul « aperçu » possible est Robolectric (voir ci-dessous) ; le rendu réel n'est vu que par
  l'utilisateur sur sa tablette.
- Lint : 2 erreurs `GestureBackNavigation` héritées de l'amont, laissées.

### Aperçus d'écran (Robolectric)

`SettingsPreviewTest` dessine les réglages en PNG dans `app/build/preview`
(`build.sh <wt> testGithubDebugUnitTest --tests app.walldock.SettingsPreviewTest`).
`TutoScreenshotsTest` et `ReadmeScreenshotsTest` régénèrent les captures des tutos/README
(`docs/images/tuto-gladys/<lang>/`, `docs/images/readme/<lang>/`) ; les titres de section sont
repérés par `HEADING_TAG`. **Habitude : quand l'interface change, montrer l'aperçu à l'utilisateur
avant de compiler/publier** (dépôt d'un brouillon de release Forgejo `apercu-x.y.z`, à supprimer
ensuite — `SendUserFile` ne marche pas dans cette session).

## Carte du code (`app/src/main/java/app/walldock/`)

| Zone | Fichiers | Rôle |
|---|---|---|
| Réglages persistés | `Prefs.kt` (`Prefs`, `AppState`, `Endpoints`), `SettingsBackup.kt` | Tout est dans SharedPreferences ; `AppState` = état partagé activité/services (même processus) ; `Endpoints` = sondes d'accès local/externe |
| Écran principal | `MainActivity.kt` | WebView du tableau de bord, dock, veille/écran (`applyScreen`, `checkScreensaver`), verrou de page (`doUpdateVisitedHistory`) |
| Service central | `ApiService.kt` | Service d'avant-plan : serveur API ESPHome (6053 + mDNS), capteurs, planification (`scheduleCheck`), pilotage de la charge, entités exposées |
| Réglages (UI) | `SettingsActivity.kt` (5 onglets : Connexions, Généraux, Services, Services HA, Applis Dock), `ServerForm.kt` (accès Local/Externe/Les deux) | |
| Réglages (web) | `WebSettingsServer.kt` (HTTP 8090, jeton Bearer `web_token`, 5 échecs → 429), `WebSettings.kt` (schéma, validation, application), `WebTests.kt`, `assets/web/index.html` | Désactivée par défaut ; secrets jamais renvoyés ; rien n'est écrit si un champ est refusé |
| Connexion auto | `AutoLogin.kt` (HA : `hassTokens` ; Gladys : `localStorage.user` ; code OAuth/PKCE S256 pour MA), `MusicAssistantLogin.kt`, `ConnectionTests.kt` | Gladys : vérif `localStorage.user` à chaque page (pushState) |
| MQTT | `mqtt/MqttClient.java` (client maison), `mqtt/Discovery.java` (découverte HA comprise par Gladys), `MqttBridge.kt` (+ `ChargeControl`) | Sujets `domowalldock/<appareil>/…`, testament ; charge par paliers (seuils bas/haut, hystérésis) |
| API ESPHome | `esphome/*` (Proto, Entity, EsphomeServer, Noise*) | Entités vues par HA ; sans chiffrement sauf Noise Sendspin |
| BLE | `BleProxy.kt` | Proxy Bluetooth ESPHome, écoute seule |
| Présence | `MotionDetector.kt` (caméra frontale), `ReturnService.kt`, `InteractionService.kt` | Extinction sans mouvement, réveil au mouvement |
| Veille | `PhotoSlideshow.kt`, `PhotoSchedule.kt` (créneaux `photo_slots` JSON, repli `photo_days/from/to`) | Diaporama Immich, hors créneau = horloge noire, option écran éteint hors créneaux |
| Voix | `Jarvis.kt`, `JarvisOverlay.kt`, `WakeWordDetector.kt`, `VoiceTraining.kt`, `VoiceVerifier.kt`, `wakeword/*` | Mot d'éveil (TFLite), assistant HA |
| Musique | `MusicAssistantScreen.kt`, `SendspinPlayer.kt`, `sendspin/*` (port 8928) | Lecteur Sendspin + écran Music Assistant (port 8095) |
| Divers UI | `Alarms.kt`, `TimerOverlay.kt`, `AlertOverlay.kt`, `CameraOverlay.kt`, `CalendarScreen.kt` (API Gladys `/api/v1/calendar/event?shared=true`), `TabletPlayer.kt` | |
| Mises à jour | `Updater.kt` | Lit `api.github.com/repos/McFlyPartages/DomoWallDock/releases` ; `BuildConfig.UPDATE_CHANNEL` (`""` main, `"android7"`) ; bêtas seulement si `allow_beta` ; installation auto décochée par défaut |
| Langue | `WallDockApp.kt` (objet `Language`, clé `app_language`) | Relance de l'appli au changement |

Tests : `app/src/test/java/app/walldock/` (Robolectric, ~40+). Textes dans `res/values`,
`values-fr`, `values-de`, `values-es` : **tout nouveau texte doit être traduit dans les 4 langues**.

Comportements voulus à ne pas « corriger » : Gladys décoche toujours Jarvis + BLE + Music
Assistant ; la case « Veille sans laisser Android s'endormir » reste cochée par défaut (nécessaire
sous LineageOS) ; la caméra partagée (HTTP 8081) n'existe pas dans `main`.

## Deux versions : `main` et `android7`

- `main` : minSdk 26 (Android 8+), avance librement.
- `android7` : branche **figée**, minSdk 24, `versionName` `X.Y.Z-android7`, `UPDATE_CHANNEL`
  `"android7"`. Ne reçoit que des corrections **reportées à la main** (sans README ni docs).
- `versionCode` identique sur les deux pour une même version ; une nouvelle version de `main`
  doit avoir un `versionCode` strictement supérieur au dernier publié (voir `app/build.gradle.kts`
  sur `forgejo/main` : le suivant = valeur actuelle + 1).
- Report : `git apply --3way --exclude=app/build.gradle.kts --exclude=<fichier de test absent>`
  puis `sed` des versions ; **vérifier `git show --stat`** (un apply en échec = commit avec le seul
  README). Ne jamais écraser `app/build.gradle.kts` par `--ours` : garder seulement minSdk, versionName,
  versionCode et `UPDATE_CHANNEL` d'`android7`, sans perdre les ajouts de `main`.
- Lancer la suite de tests sur `android7` aussi (non testée sous Android 7 en vrai).

## Publier une version

1. `versionName` : finale `X.Y.Z`, bêta `X.Y.Z-betaN` (+ `-android7`), `versionCode` +1.
2. Compiler signé (`assembleGithubRelease`, après `lintVitalAnalyzeGithubRelease` seul), copier l'APK dans
   `.worktrees/walldock/apk/DomoWallDock-<version>.apk`.
3. Release Forgejo (pré-version) avec tag `vX.Y.Z[-betaN][-android7]` + APK, pour `main` **et** `android7`.
4. GitHub : `python3 -I ~/.local/bin/domowalldock-gh-release.py <tags…>` (jeton
   `~/.config/github-domowalldock-token`) ; l'appli lit GitHub. Sync du miroir de code :
   `POST /repos/McFly/DomoWallDock/push_mirrors-sync`.
5. **Les bêtas se publient directement** (Forgejo + GitHub) sans redemander (décidé le 2026-12-04).
   Les versions finales et la fusion des PR restent à l'utilisateur.
6. Après fusion : `worktree.sh --remove walldock <branche>`, supprimer la branche (jamais celles d'autres sessions).

## Pièges déjà rencontrés

- Compiler hors `build.sh` → OOM du LXC et session coupée.
- Tag de release posé avant fusion de la PR : si la PR change, refaire tag + release.
- Les tests Robolectric d'`android7` peuvent perdre leurs dépendances lors d'un report mal fait.
- Les journaux de MA/HA sont illisibles depuis ici (protection de l'add-on SSH) : ne pas la désactiver sans l'utilisateur.
- Home Assistant 2026.12 exige le PKCE (`code_challenge` S256) pour le flux de connexion de Music Assistant.
- Pas d'émulateur : annoncer clairement ce qui n'a été ni vu ni essayé sur une vraie tablette.
