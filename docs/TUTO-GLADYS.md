# Tutoriel : DomoWallDock avec Gladys Assistant

<p align="center">
  <a href="TUTO-GLADYS.md"><img src="images/flags/fr.svg" width="32" alt="Français"></a>&nbsp;
  <a href="TUTO-GLADYS.en.md"><img src="images/flags/gb.svg" width="32" alt="English"></a>&nbsp;
  <a href="TUTO-GLADYS.de.md"><img src="images/flags/de.svg" width="32" alt="Deutsch"></a>&nbsp;
  <a href="TUTO-GLADYS.es.md"><img src="images/flags/es.svg" width="32" alt="Español"></a>
</p>

Ce guide transforme une tablette Android en tableau de bord mural pour [Gladys Assistant](https://gladysassistant.com/) : écran toujours prêt, connexion automatique, capteurs de la tablette dans Gladys et batterie préservée.

> Les adresses et comptes des captures (`192.168.1.20`, `tablette@exemple.fr`…) sont des exemples : remplacez-les par les vôtres.

---

## 1. Installer l'appli

1. Téléchargez l'APK (voir [Téléchargement](../README.md#téléchargement) dans le README) :
   - `DomoWallDock-x.y.z.apk` pour Android 8 et plus ;
   - `DomoWallDock-x.y.z-android7.apk` pour une tablette Android 7.
2. Ouvrez le fichier sur la tablette et autorisez l'installation depuis cette source.
3. Au premier lancement, les **réglages s'ouvrent tout seuls**.

Plus tard, pour revenir aux réglages : touchez la petite poignée **▲** (en bas à droite par défaut) pour ouvrir le dock, puis **Réglages**, et tapez le code administrateur (la touche OK du pavé numérique valide).

![Le dock ouvert sur l'écran principal](images/tuto-gladys/fr/00-dock.png)

Les réglages sont rangés en cinq onglets : **Connexions**, **Généraux**, **Services**, **Services HA** et **Applis Dock**. La barre du haut donne aussi le choix de la **langue de l'appli** (🌐 : celle de la tablette, ou français, anglais, allemand, espagnol ; l'appli redémarre pour l'appliquer à l'enregistrement), **Enregistrer** (enregistre sans quitter) et **Quitter** (ferme les réglages sans enregistrer).

![Barre du haut des réglages](images/tuto-gladys/fr/01-barre.png)

---

## 2. Se connecter à Gladys (onglet « Connexions »)

![Connexion à Gladys](images/tuto-gladys/fr/02-connexion.png)

1. **Tableau de bord affiché** : choisissez **Gladys Assistant**. Sa colonne s'encadre en bleu. La colonne Home Assistant peut rester vide. Si Home Assistant est aussi configuré, le dock affiche un raccourci **⇄** pour passer de l'un à l'autre.
2. **Accès** :
   - **Local** : la tablette reste à la maison, elle joint Gladys par son adresse IP ;
   - **Externe** : uniquement par une adresse internet en `https://` (reverse proxy, tunnel…) ;
   - **Les deux** : l'appli prend l'adresse locale quand elle répond, sinon l'externe (tablette qui sort de la maison).
3. **Adresse locale** : HTTP (ou HTTPS si votre Gladys l'utilise), l'**IP** de Gladys et le **port** (80 par défaut).
4. **Adresse e-mail et mot de passe** d'un compte Gladys : la tablette se connecte toute seule quand la page de connexion s'affiche. Conseil : créez dans Gladys un compte dédié à la tablette, sans droits d'administration.
5. **Tableau de bord par défaut** (facultatif) : la page à afficher, par exemple `/dashboard/salon` : le champ commence déjà par `/dashboard/`, il suffit d'ajouter le nom du tableau de bord (effacez-le pour laisser Gladys choisir). Cochez **Verrouiller** pour que la tablette n'affiche que cette page, et cochez **Plein écran** pour ajouter `?fullscreen=force` (Gladys sans menu ni bouton de sortie). Avec le verrouillage, la rubrique **Autres tableaux de bord autorisés** permet d'en laisser d'autres accessibles : touchez **+** pour ajouter une ligne (par exemple `/dashboard/cuisine`), ✕ pour la retirer.
6. Touchez **Tester la connexion** : un ✅ par adresse configurée. Sinon, le message dit ce qui bloque (serveur injoignable, compte refusé…).

> **Réseau** : si la tablette est sur un autre réseau Wi-Fi ou un autre VLAN que Gladys (réseau « objets connectés », invités…), votre pare-feu doit la laisser joindre Gladys (port 80, ou celui de votre Gladys) et, pour l'étape 5, le broker MQTT (port 1883).

---

## 3. Réglages généraux (onglet « Généraux »)

![Réglages généraux](images/tuto-gladys/fr/03-communs.png)

- **Code administrateur** (4 chiffres minimum) : il protège les réglages.
- **Retour au tableau de bord** après quelques secondes sans toucher l'écran, quand une autre appli du dock est ouverte.
- **Zoom** du tableau de bord, position de la **poignée du dock**, **adresses autorisées**, démarrage automatique de l'appli.
- **Garder l'écran allumé** (coché par défaut) : décoché, la tablette se met en veille selon le délai d'Android (Paramètres > Affichage > Veille) au lieu de rester allumée, utile si elle n'est pas branchée en permanence ; le déverrouillage reste manuel.
- **Veille sans laisser Android s'endormir** (coché par défaut) : quand l'écran est « éteint » (nuit, absence de mouvement, commande), il reste noir à luminosité minimale et l'écran de veille d'Android ne prend pas la place.

**Écran de veille** : une horloge (ou des photos, ou une page Gladys, voir plus bas) après un délai sans toucher l'écran, en secondes.

![Écran de veille](images/tuto-gladys/fr/04-veille.png)

**Écran éteint chaque nuit** : touchez une heure pour la régler avec les roues heures / minutes.

![Écran éteint chaque nuit](images/tuto-gladys/fr/05-nuit.png)

**Détection de mouvement** : la caméra frontale allume l'écran quand quelqu'un passe, et peut l'éteindre après un délai sans personne (en secondes, 0 = jamais). Les images restent sur la tablette et ne sont jamais enregistrées.

![Détection de mouvement](images/tuto-gladys/fr/06-mouvement.png)

**Autorisations** : pour un vrai mode kiosque, touchez **Définir DomoWallDock comme écran d'accueil** et **Autoriser l'affichage par-dessus les autres applis**.

![Autorisations](images/tuto-gladys/fr/07-autorisations.png)

Si Android refuse l'affichage par-dessus les autres applis, voir le [dépannage](#superposition-afficher-par-dessus-dautres-applis-refusée).

Dans le même onglet : **sauvegarde / restauration** des réglages dans un fichier. Les applis à garder sous la main se cochent dans l'onglet **Applis Dock**.

Pensez aussi à désactiver l'**optimisation de batterie** d'Android pour DomoWallDock, sinon le système peut couper l'appli ([dontkillmyapp.com](https://dontkillmyapp.com) détaille chaque marque).

---

## 4. Le calendrier de Gladys (onglet « Services »)

![Calendrier](images/tuto-gladys/fr/08-calendrier.png)

Cochez **Bouton « Calendrier » dans le dock** : quand Gladys est affiché, il montre les calendriers de Gladys (les vôtres et ceux partagés), en vue jour, semaine, mois ou agenda.

---

## 5. La tablette dans Gladys (MQTT)

La tablette s'annonce toute seule à Gladys par MQTT et y apparaît comme un appareil.

**Prérequis** : l'intégration **MQTT** de Gladys configurée (Intégrations → MQTT), avec son broker (celui que Gladys installe, ou un broker existant) et un utilisateur / mot de passe.

![Réglages MQTT](images/tuto-gladys/fr/10-mqtt.png)

1. Dans l'onglet **Services → MQTT**, cochez **Connecter la tablette à un broker MQTT**.
2. Renseignez l'**adresse du broker**, le **port** (1883), l'**utilisateur** et le **mot de passe**.
3. Touchez **Tester la connexion MQTT** : ✅ attendu.
4. **Enregistrer**.
5. Dans Gladys : **Intégrations → MQTT → appareils découverts**, ajoutez **« DomoWallDock … »**.

Vous obtenez dans Gladys :

| Fonction | Type |
|---|---|
| Batterie (%), température de la batterie | capteurs |
| En charge, Charge demandée, Mouvement | capteurs oui / non |
| Écran | interrupteur (allumer / éteindre) |
| Recharger, Retour au tableau de bord | boutons |

![La tablette dans Gladys, avec ses 8 fonctionnalités](images/tuto-gladys/gladys-mqtt.png)

Vous pouvez par exemple allumer l'écran de la tablette quand quelqu'un sonne, ou l'éteindre quand la maison passe en mode absent.

---

## 6. Préserver la batterie d'une tablette toujours branchée

Une batterie gardée à 100 % en permanence s'abîme et peut gonfler. Android interdit à une appli de couper la charge : DomoWallDock publie donc un capteur **« Charge demandée »** et Gladys pilote une **prise connectée** sur le chargeur.

![Gestion de la charge](images/tuto-gladys/fr/09-batterie.png)

1. Branchez le chargeur de la tablette sur une prise connectée déjà gérée par Gladys.
2. Dans l'onglet **Services → Batterie**, cochez **Gérer la charge** (MQTT doit être actif). Réglez les seuils : recharge sous 30 %, arrêt à 80 % par défaut.
3. Dans Gladys, créez deux scènes déclenchées par le changement d'état de **« Charge demandée »** :
   - passe à **1** → **allumer** la prise du chargeur ;
   - passe à **0** → **éteindre** la prise.

Si la tablette disparaît du réseau (plantage, Wi-Fi coupé), le broker remet tout seul « Charge demandée » à 1 : la prise se rallume et la batterie ne se vide pas.

---

## 7. Écran de veille : photos ou page Gladys

![Écran de veille photos ou page](images/tuto-gladys/fr/11-photos.png)

Au lieu de l'horloge, l'écran de veille peut afficher :

- un **album [Immich](https://immich.app/)** : adresse d'Immich, clé d'API et lien de l'album, puis **Tester Immich**. La case **« Utiliser Immich… »** permet de le désactiver sans effacer l'adresse, la clé ni l'album.
- un **dossier de photos** de la tablette ;
- une **page de Gladys**, par exemple un tableau de bord épuré `/dashboard/veille` (elle passe avant les photos).

**Clé d'API Immich (droits minimum)** :

1. Dans Immich, ouvrez le menu de votre profil (en haut à droite) → **Paramètres du compte** → **Clés d'API** → **Nouvelle clé d'API**.
2. Donnez-lui un nom (par exemple `DomoWallDock`), puis cochez seulement ces trois droits :
   - `album.read` : lire l'album ;
   - `asset.read` : lister les photos de l'album ;
   - `asset.view` : afficher les miniatures.
3. Validez, puis **copiez la clé tout de suite** : Immich ne l'affiche qu'une fois.

Avec `album.read` seul, l'album est lisible mais aucune photo ne s'affiche : **Tester Immich** vérifie les trois droits et indique celui qui manque. **Lien de l'album** : ouvrez l'album dans Immich et copiez l'adresse de la page (`…/albums/` suivi d'un identifiant) ; l'identifiant seul fonctionne aussi.

Les photos peuvent être limitées à certains **jours** et **horaires** (case « Limiter l'écran de veille photos… ») : en dehors, l'écran de veille affiche l'horloge sur fond noir, donc l'écran reste sombre. Un créneau peut passer minuit (ex. 20:00 à 07:00). Vous pouvez ajouter **plusieurs créneaux**, chacun avec ses jours et ses heures (par exemple 7h–9h et 18h–22h en semaine, 10h–23h le week-end). Avec l'option **« Écran éteint hors des créneaux, allumé pendant »**, l'écran s'éteint à la fin d'un créneau, se rallume au début du suivant et ne s'éteint pas faute de mouvement pendant un créneau (un toucher ou un mouvement le rallume hors créneau).

---

## 8. Les autres services

Quand vous choisissez Gladys, l'appli décoche d'elle-même le **proxy Bluetooth** et l'assistant vocal **Jarvis** (ils passent par Home Assistant), ainsi que le lecteur **Music Assistant** (onglet **Services HA**). Vous pouvez les recocher : par exemple si vous utilisez aussi Home Assistant, ou un serveur Music Assistant (il fonctionne avec ou sans Home Assistant).

---

## 9. Au quotidien

- La poignée **▲** ouvre le dock : vos applis, le calendrier, **Recharger** la page, **Réglages**.
- Si Gladys ne répond plus, un écran de secours affiche l'heure ; le tableau de bord revient tout seul.
- **Mise à jour** : réglages → Généraux → Mises à jour. L'appli consulte les releases GitHub ; cochez **Installer automatiquement les nouvelles versions** ou touchez **Vérifier et installer maintenant** (Android demande une confirmation à l'écran). Case **Recevoir aussi les versions bêta** pour les bêtas. L'installation à la main de l'APK par-dessus l'ancien reste possible, les réglages sont conservés. Les mêmes boutons **Vérifier les mises à jour** et **Installer maintenant** existent sur la page web des réglages ; Android demande toujours de confirmer l'installation sur l'écran de la tablette.
- Avant un gros changement : **Sauvegarder les réglages…** dans l'onglet Généraux.

---

## 10. Dépannage

### L'écran de veille d'Android s'affiche à la place de la veille

Depuis la version 0.29.1, gardez cochées « Garder l'écran allumé » et « Veille sans laisser Android s'endormir » (onglet « Généraux ») : aucun réglage Android ni ADB n'est nécessaire. En veille, l'écran reste noir à luminosité minimale, ce qui laisse un léger rétroéclairage sur un écran LCD. Si vous appuyez sur le bouton d'alimentation, Android s'endort quand même. Pour un noir plus complet, cochez aussi **« Veille en noir complet : luminosité 0 »** : sur beaucoup de tablettes le rétroéclairage se coupe, sans perdre le réveil au toucher, au mouvement ou par commande.

### Superposition (Afficher par-dessus d'autres applis) refusée

Sans cette autorisation, le retour automatique au tableau de bord ne fonctionne pas. Essayez d'abord la méthode 1 ; si l'option reste indisponible dans les menus, passez à la méthode 2.

#### Méthode 1 : par les menus Android

Testée et confirmée sous **LineageOS 24**. Cause probable : les « paramètres restreints » d'Android 13 et plus pour les applis installées hors du Play Store.

1. Ouvrez **Paramètres → Applis → DomoWallDock**.
2. Touchez le menu **⋮** (en haut à droite) → **Autoriser les paramètres restreints**, puis confirmez avec le code ou l'empreinte.
3. Ouvrez **Paramètres → Applis → Accès spécial des applis → Affichage par-dessus d'autres applis → DomoWallDock** et activez l'option.

Si le menu **⋮** n'apparaît pas : ouvrez DomoWallDock, tentez d'activer l'option pour déclencher le blocage, puis retournez dans **Infos sur l'appli**.

#### Méthode 2 : par ADB, sans root

Méthode rapportée par **Spenceur** (forum Gladys) sur une tablette Android 11 qui affichait « Fonctionnalité non disponible ». Merci à Spenceur !

**1. Installer ADB sur l'ordinateur** (il faut aussi un câble USB capable de transférer des données) :

- **Mac avec Homebrew** : `brew install android-platform-tools`.
- **Windows** : téléchargez les [Android SDK Platform-Tools](https://developer.android.com/tools/releases/platform-tools), décompressez le ZIP, ouvrez le dossier `platform-tools`, tapez `powershell` dans la barre d'adresse de l'Explorateur puis **Entrée**. Dans les commandes ci-dessous, remplacez `adb` par `.\adb.exe`.
- **Mac sans Homebrew ou Linux** : téléchargez les mêmes Platform-Tools, décompressez-les et ouvrez un terminal dans le dossier. Remplacez `adb` par `./adb`.

**2. Activer le débogage USB sur la tablette** :

1. **Paramètres → À propos de la tablette** : touchez 7 fois **Numéro de build** (saisissez le code s'il est demandé).
2. **Paramètres → Options pour les développeurs** (parfois sous **Système**) : activez **Débogage USB**.
3. Branchez la tablette déverrouillée et touchez **Autoriser** à la question « Autoriser le débogage USB ? ».

**3. Vérifier que la tablette est détectée** :

```bash
adb devices
```

Un identifiant suivi de `device` doit s'afficher. S'il est suivi de `unauthorized`, acceptez la demande sur la tablette puis relancez la commande. Si la liste est vide, changez de câble ou de port USB.

**4. Autoriser la superposition** (DomoWallDock doit déjà être installé) :

```bash
adb shell appops set fr.mcflypartages.domowalldock SYSTEM_ALERT_WINDOW allow
adb shell appops get fr.mcflypartages.domowalldock SYSTEM_ALERT_WINDOW
```

La première commande peut ne rien afficher. La seconde doit afficher `SYSTEM_ALERT_WINDOW: allow`. Un `rejectTime=...` correspondant à un ancien refus peut apparaître : il ne gêne pas le fonctionnement.

**5. Fermer complètement l'appli** :

```bash
adb shell am force-stop fr.mcflypartages.domowalldock
```

Rouvrez DomoWallDock et testez directement la fonction qui demandait la superposition. Le menu Android peut encore afficher « Fonctionnalité non disponible » alors que la fonction marche dans l'appli.

**6. Une fois le test réussi**, débranchez la tablette et **désactivez le débogage USB**.
