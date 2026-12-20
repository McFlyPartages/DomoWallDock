# Anleitung: DomoWallDock mit Gladys Assistant

<p align="center">
  <a href="TUTO-GLADYS.md"><img src="images/flags/fr.svg" width="32" alt="Français"></a>&nbsp;
  <a href="TUTO-GLADYS.en.md"><img src="images/flags/gb.svg" width="32" alt="English"></a>&nbsp;
  <a href="TUTO-GLADYS.de.md"><img src="images/flags/de.svg" width="32" alt="Deutsch"></a>&nbsp;
  <a href="TUTO-GLADYS.es.md"><img src="images/flags/es.svg" width="32" alt="Español"></a>
</p>

Diese Anleitung macht aus einem Android-Tablet ein Wand-Dashboard für [Gladys Assistant](https://gladysassistant.com/): ein stets bereiter Bildschirm, automatische Anmeldung, die Sensoren des Tablets in Gladys und ein geschonter Akku.

> Die Adressen und Konten in den Bildschirmfotos (`192.168.1.20`, `tablet@beispiel.de`…) sind Beispiele: Ersetze sie durch deine eigenen.

---

## 1. App installieren

1. Lade das APK herunter (siehe [Download](../README.de.md#download) im README):
   - `DomoWallDock-x.y.z.apk` für Android 8 und neuer;
   - `DomoWallDock-x.y.z-android7.apk` für ein Tablet mit Android 7.
2. Öffne die Datei auf dem Tablet und erlaube die Installation aus dieser Quelle.
3. Beim ersten Start **öffnen sich die Einstellungen von selbst**.

Später gelangst du so zu den Einstellungen: Tippe auf den kleinen Griff **▲** (standardmäßig unten rechts), um das Dock zu öffnen, dann auf **Einstellungen**, und gib den Admin-Code ein (die OK-Taste des Ziffernblocks bestätigt).

![Das geöffnete Dock auf dem Hauptbildschirm](images/tuto-gladys/de/00-dock.png)

Die Einstellungen sind in fünf Tabs gegliedert: **Verbindungen**, **Allgemein**, **Dienste**, **HA-Dienste** und **Dock-Apps**. In der oberen Leiste finden sich außerdem die **Sprache der App** (🌐: die des Tablets oder Französisch, Englisch, Deutsch, Spanisch; die App startet beim Speichern neu, um sie zu übernehmen), **Speichern** (speichert, ohne zu verlassen) und **Beenden** (schließt die Einstellungen ohne zu speichern).

![Obere Leiste der Einstellungen](images/tuto-gladys/de/01-barre.png)

---

## 2. Mit Gladys verbinden (Tab „Verbindungen“)

![Verbindung zu Gladys](images/tuto-gladys/de/02-connexion.png)

1. **Angezeigtes Dashboard**: Wähle **Gladys Assistant**. Seine Spalte wird blau umrahmt. Die Spalte Home Assistant kann leer bleiben. Ist Home Assistant ebenfalls eingerichtet, zeigt das Dock eine Schaltfläche **⇄** zum Wechseln zwischen beiden.
2. **Zugriff**:
   - **Lokal**: Das Tablet bleibt zu Hause und erreicht Gladys über seine IP-Adresse;
   - **Extern**: nur über eine Internetadresse mit `https://` (Reverse Proxy, Tunnel…);
   - **Beides**: Die App nimmt die lokale Adresse, wenn sie antwortet, sonst die externe (ein Tablet, das das Haus verlässt).
3. **Lokale Adresse**: HTTP (oder HTTPS, wenn deine Gladys es nutzt), die **IP** von Gladys und der **Port** (standardmäßig 80).
4. **E-Mail-Adresse und Passwort** eines Gladys-Kontos: Das Tablet meldet sich selbst an, wenn die Anmeldeseite erscheint. Tipp: Lege in Gladys ein eigenes Konto für das Tablet an, ohne Administratorrechte.
5. **Standard-Dashboard** (optional): die anzuzeigende Seite, z. B. `/dashboard/wohnzimmer`: Das Feld beginnt bereits mit `/dashboard/`, es genügt, den Namen des Dashboards anzuhängen (leeren, um Gladys wählen zu lassen). Kreuzen Sie **Sperren** an, damit das Tablet nur diese Seite zeigt, und kreuzen Sie **Vollbild** an, um `?fullscreen=force` hinzuzufügen (Gladys ohne Menü und ohne Schaltfläche zum Beenden). Mit der Sperre kannst du unter **Weitere erlaubte Dashboards** weitere Dashboards zugänglich lassen: Tippe auf **+**, um eine Zeile hinzuzufügen (z. B. `/dashboard/kueche`), auf ✕, um sie zu entfernen.
6. Tippe auf **Anmeldung testen**: ein ✅ pro eingerichteter Adresse. Andernfalls sagt die Meldung, woran es hakt (Server nicht erreichbar, Konto abgelehnt…).

> **Netzwerk**: Ist das Tablet in einem anderen WLAN oder VLAN als Gladys (Netz für smarte Geräte, Gäste…), muss deine Firewall ihm erlauben, Gladys zu erreichen (Port 80 oder der Port deiner Gladys) und, für Schritt 5, den MQTT-Broker (Port 1883).

---

## 3. Allgemeine Einstellungen (Tab „Allgemein“)

![Allgemeine Einstellungen](images/tuto-gladys/de/03-communs.png)

- **Admin-Code** (mindestens 4 Ziffern): Er schützt die Einstellungen.
- **Zurück zum Dashboard** nach einigen Sekunden ohne Berührung, wenn eine andere Dock-App geöffnet ist.
- **Zoom** des Dashboards, Position des **Dock-Griffs**, **erlaubte Adressen**, automatischer Start der App.
- **Bildschirm eingeschaltet lassen** (standardmäßig aktiv): Deaktiviert, geht das Tablet nach der Android-Zeit (Einstellungen > Display > Bildschirm-Timeout) in den Ruhezustand, praktisch, wenn es nicht dauerhaft am Strom hängt; das Entsperren bleibt manuell.
- **Standby, ohne Android einschlafen zu lassen** (standardmäßig aktiviert): Ist der Bildschirm „aus“ (Nacht, keine Bewegung, Befehl), bleibt er schwarz bei minimaler Helligkeit und der Android-Bildschirmschoner übernimmt nicht.

**Bildschirmschoner**: eine Uhr (oder Fotos, oder eine Gladys-Seite, siehe unten) nach einer Wartezeit ohne Berührung, in Sekunden.

![Bildschirmschoner](images/tuto-gladys/de/04-veille.png)

**Bildschirm jede Nacht aus**: Tippe auf eine Uhrzeit, um sie mit den Stunden- / Minutenrädern einzustellen.

![Bildschirm jede Nacht aus](images/tuto-gladys/de/05-nuit.png)

**Bewegungserkennung**: Die Frontkamera schaltet den Bildschirm ein, wenn jemand vorbeigeht, und kann ihn nach einer Wartezeit ohne Personen ausschalten (in Sekunden, 0 = nie). Die Bilder bleiben auf dem Tablet und werden nie gespeichert.

![Bewegungserkennung](images/tuto-gladys/de/06-mouvement.png)

**Berechtigungen**: Für einen echten Kiosk-Modus tippe auf **DomoWallDock als Startbildschirm festlegen** und **Über anderen Apps einblenden erlauben**.

![Berechtigungen](images/tuto-gladys/de/07-autorisations.png)

Verweigert Android das Einblenden über anderen Apps, siehe [Fehlerbehebung](#einblenden-über-anderen-apps-über-anderen-apps-einblenden-verweigert).

Im selben Tab: **Sicherung / Wiederherstellung** der Einstellungen in einer Datei. Die gewünschten Apps werden im Tab **Dock-Apps** angehakt.

Schalte außerdem die **Akku-Optimierung** von Android für DomoWallDock ab, sonst kann das System die App beenden ([dontkillmyapp.com](https://dontkillmyapp.com) beschreibt jede Marke).

---

## 4. Der Gladys-Kalender (Tab „Dienste“)

![Kalender](images/tuto-gladys/de/08-calendrier.png)

Hake **Schaltfläche „Kalender“ im Dock** an: Wenn Gladys angezeigt wird, zeigt sie die Kalender von Gladys (deine und die geteilten) als Tag, Woche, Monat oder Agenda.

---

## 5. Das Tablet in Gladys (MQTT)

Das Tablet meldet sich per MQTT selbst bei Gladys an und erscheint dort als Gerät.

**Voraussetzung**: die eingerichtete **MQTT**-Integration von Gladys (Integrationen → MQTT) mit ihrem Broker (dem von Gladys installierten oder einem vorhandenen) sowie Benutzer / Passwort.

![MQTT-Einstellungen](images/tuto-gladys/de/10-mqtt.png)

1. Im Tab **Dienste → MQTT** hake **Tablet mit einem MQTT-Broker verbinden** an.
2. Trage **Broker-Adresse**, **Port** (1883), **Benutzer** und **Passwort** ein.
3. Tippe auf **MQTT-Verbindung testen**: ✅ erwartet.
4. **Speichern**.
5. In Gladys: **Integrationen → MQTT → erkannte Geräte**, „**DomoWallDock …**“ hinzufügen.

Du erhältst in Gladys:

| Funktion | Typ |
|---|---|
| Akku (%), Akkutemperatur | Sensoren |
| Lädt, Laden gewünscht, Bewegung | Ja-/Nein-Sensoren |
| Bildschirm | Schalter (an / aus) |
| Dashboard neu laden, Zurück zum Dashboard | Tasten |

![Das Tablet in Gladys mit seinen 8 Funktionen (Gladys auf Französisch)](images/tuto-gladys/gladys-mqtt.png)

So kannst du zum Beispiel den Bildschirm einschalten, wenn jemand klingelt, oder ausschalten, wenn das Haus in den Abwesenheitsmodus wechselt.

---

## 6. Den Akku eines dauerhaft angeschlossenen Tablets schonen

Ein dauerhaft auf 100 % gehaltener Akku verschleißt und kann sich aufblähen. Android verbietet einer App, das Laden abzuschalten: DomoWallDock veröffentlicht daher einen Sensor **„Laden gewünscht“**, und Gladys steuert eine **smarte Steckdose** am Ladegerät.

![Ladesteuerung](images/tuto-gladys/de/09-batterie.png)

1. Stecke das Ladegerät des Tablets in eine smarte Steckdose, die Gladys bereits steuert.
2. Hake im Tab **Dienste → Akku** **Laden steuern** an (MQTT muss aktiv sein). Stelle die Schwellen ein: Laden unter 30 %, Stopp bei 80 % (Standard).
3. Lege in Gladys zwei Szenen an, die bei einer Zustandsänderung von **„Laden gewünscht“** auslösen:
   - wechselt auf **1** → Steckdose des Ladegeräts **einschalten**;
   - wechselt auf **0** → Steckdose **ausschalten**.

Verschwindet das Tablet aus dem Netzwerk (Absturz, WLAN weg), setzt der Broker „Laden gewünscht“ von selbst auf 1: Die Steckdose geht wieder an und der Akku entleert sich nicht.

---

## 7. Bildschirmschoner: Fotos oder eine Gladys-Seite

![Bildschirmschoner mit Fotos oder Seite](images/tuto-gladys/de/11-photos.png)

Statt der Uhr kann der Bildschirmschoner Folgendes zeigen:

- ein **[Immich](https://immich.app/)-Album**: Immich-Adresse, API-Schlüssel und Album-Link, dann **Immich testen**. Mit dem Kästchen **„Immich … verwenden“** lässt es sich ausschalten, ohne Adresse, Schlüssel oder Album zu löschen.
- einen **Fotoordner** des Tablets;
- eine **Gladys-Seite**, z. B. ein schlichtes Dashboard `/dashboard/bildschirmschoner` (sie hat Vorrang vor den Fotos).

**Immich-API-Schlüssel (Mindestberechtigungen)**:

1. Öffnen Sie in Immich das Profilmenü (oben rechts) → **Kontoeinstellungen** → **API-Schlüssel** → **Neuer API-Schlüssel**.
2. Geben Sie ihm einen Namen (z. B. `DomoWallDock`) und aktivieren Sie nur diese drei Berechtigungen:
   - `album.read`: das Album lesen;
   - `asset.read`: die Fotos des Albums auflisten;
   - `asset.view`: die Vorschaubilder anzeigen.
3. Bestätigen und **den Schlüssel sofort kopieren**: Immich zeigt ihn nur einmal an.

Mit `album.read` allein ist das Album lesbar, aber es erscheint kein Foto: **Immich testen** prüft alle drei Berechtigungen und nennt die fehlende. **Album-Link**: Album in Immich öffnen und die Adresse der Seite kopieren (`…/albums/` und eine Kennung); die Kennung allein funktioniert auch.

Die Fotos lassen sich auf bestimmte **Tage** und **Zeiten** beschränken (Kästchen „Foto-Bildschirmschoner auf bestimmte Tage…“): außerhalb zeigt der Bildschirmschoner die Uhr auf Schwarz, der Bildschirm bleibt dunkel. Ein Zeitraum kann über Mitternacht gehen (z. B. 20:00 bis 07:00). Sie können **mehrere Zeiträume** hinzufügen, jeweils mit eigenen Tagen und Zeiten (z. B. 7–9 und 18–22 Uhr werktags, 10–23 Uhr am Wochenende). Mit der Option **„Bildschirm außerhalb der Zeiträume aus, währenddessen an“** schaltet sich der Bildschirm am Ende eines Zeitraums aus, zu Beginn des nächsten wieder ein und wird während eines Zeitraums nicht mangels Bewegung ausgeschaltet (außerhalb weckt ihn eine Berührung oder Bewegung).

---

## 8. Weitere Dienste

Wählst du Gladys, wählt die App den **Bluetooth-Proxy** und den Sprachassistenten **Jarvis** (sie laufen über Home Assistant) sowie den **Music-Assistant**-Player selbst ab (Tab **HA-Dienste**). Du kannst sie wieder anwählen: etwa wenn du auch Home Assistant nutzt oder einen Music-Assistant-Server (er funktioniert mit oder ohne Home Assistant).

---

## 9. Im Alltag

- Der Griff **▲** öffnet das Dock: deine Apps, der Kalender, die Seite **Neu laden**, **Einstellungen**.
- Antwortet Gladys nicht mehr, zeigt ein Notfallbildschirm die Uhrzeit; das Dashboard kommt von selbst zurück.
- **Update**: Einstellungen → Allgemein → Updates. Die App prüft die GitHub-Releases; **Neue Versionen automatisch installieren** aktivieren oder **Jetzt prüfen und installieren** antippen (Android fragt auf dem Bildschirm nach einer Bestätigung). **Auch Beta-Versionen erhalten** für Betas. Das APK von Hand über das alte zu installieren funktioniert weiterhin, die Einstellungen bleiben erhalten. Dieselben Schaltflächen **Nach Updates suchen** und **Jetzt installieren** gibt es auf der Einstellungs-Webseite; Android verlangt weiterhin die Bestätigung der Installation auf dem Tablet-Bildschirm.
- Vor einer großen Änderung: **Einstellungen sichern…** im Tab Allgemein.

---

## 10. Fehlerbehebung

### Statt des Standbys erscheint der Android-Bildschirmschoner

Ab Version 0.29.1 „Bildschirm eingeschaltet lassen“ und „Standby, ohne Android einschlafen zu lassen“ aktiviert lassen (Reiter „Allgemein“): Es ist weder eine Android-Einstellung noch ADB nötig. Im Standby bleibt der Bildschirm schwarz bei minimaler Helligkeit; bei einem LCD bleibt eine schwache Hintergrundbeleuchtung. Wenn Sie die Ein-/Aus-Taste drücken, schläft Android trotzdem ein. Für ein dunkleres Schwarz zusätzlich **„Standby in Schwarz: Helligkeit 0“** aktivieren: Bei vielen Tablets geht die Hintergrundbeleuchtung aus, ohne das Aufwecken per Berührung, Bewegung oder Befehl zu verlieren.

### Einblenden über anderen Apps („Über anderen Apps einblenden“) verweigert

Ohne diese Berechtigung funktioniert die automatische Rückkehr zum Dashboard nicht. Probiere zuerst Methode 1; bleibt die Option in den Menüs nicht verfügbar, nimm Methode 2.

#### Methode 1: über die Android-Menüs

Unter **LineageOS 24** getestet und bestätigt. Wahrscheinliche Ursache: die „eingeschränkten Einstellungen“ ab Android 13 für Apps, die nicht aus dem Play Store installiert wurden.

1. Öffne **Einstellungen → Apps → DomoWallDock**.
2. Tippe auf das Menü **⋮** (oben rechts) → **Eingeschränkte Einstellungen zulassen** und bestätige mit Code oder Fingerabdruck.
3. Öffne **Einstellungen → Apps → Spezieller App-Zugriff → Über anderen Apps einblenden → DomoWallDock** und aktiviere die Option.

Erscheint das Menü **⋮** nicht: Öffne DomoWallDock, versuche die Option zu aktivieren, um die Sperre auszulösen, und gehe dann zurück zur **App-Info**.

#### Methode 2: mit ADB, ohne Root

Von **Spenceur** (Gladys-Forum) auf einem Android-11-Tablet beschrieben, das „Funktion nicht verfügbar“ anzeigte. Danke, Spenceur!

**1. ADB auf dem Computer installieren** (du brauchst außerdem ein USB-Kabel, das Daten übertragen kann):

- **Mac mit Homebrew**: `brew install android-platform-tools`.
- **Windows**: Lade die [Android SDK Platform-Tools](https://developer.android.com/tools/releases/platform-tools) herunter, entpacke die ZIP-Datei, öffne den Ordner `platform-tools`, tippe `powershell` in die Adresszeile des Explorers und drücke **Enter**. Ersetze in den folgenden Befehlen `adb` durch `.\adb.exe`.
- **Mac ohne Homebrew oder Linux**: Lade dieselben Platform-Tools herunter, entpacke sie und öffne ein Terminal im Ordner. Ersetze `adb` durch `./adb`.

**2. USB-Debugging auf dem Tablet aktivieren**:

1. **Einstellungen → Über das Tablet**: tippe 7-mal auf **Build-Nummer** (gib bei Nachfrage den Code ein).
2. **Einstellungen → Entwickleroptionen** (manchmal unter **System**): aktiviere **USB-Debugging**.
3. Schließe das entsperrte Tablet an und tippe bei der Frage „USB-Debugging zulassen?“ auf **Zulassen**.

**3. Prüfen, ob das Tablet erkannt wird**:

```bash
adb devices
```

Es muss eine Kennung gefolgt von `device` erscheinen. Steht dahinter `unauthorized`, bestätige die Anfrage auf dem Tablet und führe den Befehl erneut aus. Ist die Liste leer, wechsle das Kabel oder den USB-Anschluss.

**4. Das Einblenden erlauben** (DomoWallDock muss bereits installiert sein):

```bash
adb shell appops set fr.mcflypartages.domowalldock SYSTEM_ALERT_WINDOW allow
adb shell appops get fr.mcflypartages.domowalldock SYSTEM_ALERT_WINDOW
```

Der erste Befehl gibt eventuell nichts aus. Der zweite muss `SYSTEM_ALERT_WINDOW: allow` ausgeben. Ein `rejectTime=...` von einer früheren Ablehnung kann erscheinen: das stört nicht.

**5. Die App vollständig beenden**:

```bash
adb shell am force-stop fr.mcflypartages.domowalldock
```

Öffne DomoWallDock erneut und teste direkt die Funktion, die das Einblenden benötigt hat. Das Android-Menü zeigt eventuell weiterhin „Funktion nicht verfügbar“, obwohl die Funktion in der App läuft.

**6. Wenn der Test erfolgreich war**, trenne das Tablet und **deaktiviere das USB-Debugging**.
