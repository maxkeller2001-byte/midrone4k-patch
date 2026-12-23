# midrone4k-patch

Macht die alte **Mi Drone 4K**-App (Android, Version V 3.1.67.1, Versionscode 367) auf aktuellen
Android-Geräten wieder benutzbar. Dieses Repository enthält **keine App und keine
Firmware**, sondern nur ein Werkzeug, das deine eigene Original-APK umbaut.

*English summary: see [below](#english).*

> **Warnung – Nutzung auf eigene Gefahr.**
> Das ist ein inoffizielles Hobbyprojekt ohne Verbindung zu Xiaomi oder FIMI.
> Eine Drohne ist ein Fluggerät: Ein Fehler in der App oder ein Firmware-Wechsel
> kann zu Absturz, Sachschaden, Verletzungen oder einem unbrauchbaren Gerät führen.
> Es gibt keinerlei Gewährleistung. Du bist selbst dafür verantwortlich, die
> Regeln für Drohnenflüge an deinem Ort einzuhalten und zu prüfen, ob du die App
> für dich verändern darfst. Gib die umgebaute APK nicht weiter.

## Was der Umbau ändert

| Bereich | Änderung |
|---|---|
| Verbindung | Die Fernsteuerung der 4K-Drohne wird per USB-Tethering wieder gefunden (ab Android 11 vergibt das Handy andere Adressen als die App erwartet). |
| Sprache | Oberfläche auf Deutsch und Englisch statt Chinesisch, umschaltbar. |
| Ansagen | Sprachausgabe über die Android-Sprachausgabe in der gewählten Sprache. |
| Karte | OpenStreetMap und Luftbilder (Esri World Imagery) über der eingebauten Karte, mit Zwischenspeicher auf dem Handy. |
| Gimbal-Firmware | Die App spielt die Gimbal-Firmware aus einer lokalen Datei auf, auch eine ältere Version. Auswahl über das zweite App-Icon „MiDrone Extras". |
| Gimbal-Abstimmung | Die Gimbal-Empfindlichkeit lässt sich von 0 bis 120 einstellen (Original: 80 bis 120). Braucht Gimbal-Firmware ab 2016; mit 2006 meldet die App „bitte aktualisieren“. Mit Firmware 2030 nimmt der Gimbal Werte bis hinunter zu 50 an; der Minus-Knopf hält deshalb bei 50 an. |
| Flugprotokolle | Dateinamen ohne Doppelpunkt, damit aktuelles Android sie speichern kann. Mit Drohne noch ungetestet. |
| Update-Liste | Lesbare Firmware-Namen (Flugsteuerung, Fernsteuerung, Gimbal, Kamera …) und ein neutraler Beschreibungstext statt Fragezeichen. |
| Darstellung | Kurze Button-Beschriftungen bleiben einzeilig, die Schrift wird bei Bedarf verkleinert (ab Android 8). |
| Android | Start auf aktuellen Android-Versionen (getestet mit Android 17 auf arm64). |

## Voraussetzungen

- Die **Original-APK** der Mi Drone App in genau dieser Version:

  | | |
  |---|---|
  | Version | **V 3.1.67.1** (Versionscode 367) |
  | Paketname | `com.fimi.soul` |
  | Dateigröße | 87.266.197 Bytes (rund 83 MB) |
  | SHA-256 | `9baa68183f47fd01553ccd1f601a010ceec24938558f015e5a15003213af51cb` |

  Andere Versionen lehnt das Skript ab. Die Version steht in der installierten
  Original-App unter Android-Einstellungen → Apps → Mi Drone.
- [Python](https://www.python.org) 3.8 oder neuer
- Java 17 oder neuer (`java` und `keytool` im Pfad)
- [apktool](https://apktool.org) **3.0.3** als `apktool.jar` neben `patch.py`
- Android SDK build-tools (`zipalign`, `apksigner`), z. B. über Android Studio
- Ein Handy mit 64-Bit-ARM (arm64-v8a)

## Anwendung

```
python patch.py pfad/zur/original.apk
```

Das Skript prüft die APK, zerlegt sie, spielt die Änderungen ein, baut sie neu und
signiert sie. Heraus kommt `MiDrone-4K-patched.apk`.

Beim ersten Lauf entsteht ein eigener Signaturschlüssel (`midrone-patch.jks` und
`midrone-patch.pass`). Hebe beide auf: Nur mit demselben Schlüssel lässt sich die
App später ohne Deinstallation aktualisieren. Ist die Original-App installiert,
muss sie vorher deinstalliert werden.

```
adb install -r MiDrone-4K-patched.apk
```

Optionen zeigt `python patch.py --help`.

## Benutzung der App

- **Verbinden:** Am Handy USB-Tethering einschalten, dann die App öffnen.
- **MiDrone Extras** (zweites Icon): Sprache wählen und Gimbal-Firmware auswählen.
- **Gimbal-Firmware:** Die Firmware-Dateien sind nicht enthalten. Wer eigene
  Dateien hat, legt sie als `MI_GC_4K.2006` und `MI_GC_4K.2030` in den Ordner
  `MiDrone/firmware` auf dem Handy. Die App bietet die gewählte Datei an, sobald
  ihre Version von der auf dem Gimbal abweicht.
- **Karte:** Kartenausschnitte werden beim Ansehen gespeichert und sind danach
  auch ohne Internet da.

## Bekannte Grenzen

- Passt nur auf genau diese App-Version.
- Bisher nur auf einem Windows-PC und einem Handy getestet.
- Kein WLAN-Modus getestet, nur USB.
- Flugprotokolle bekommen Dateinamen ohne Doppelpunkt, damit aktuelles Android sie speichern kann. Mit Drohne noch ungetestet.
- Englische Texte sind in engen Feldern teils stark abgekürzt.
- Die Kartenkacheln kommen von OpenStreetMap und Esri. Bitte deren
  Nutzungsbedingungen beachten und nicht massenhaft Kacheln laden.

## Aufbau

| Pfad | Inhalt |
|---|---|
| `patch.py` | Das Werkzeug. |
| `patches/changes.json` | Die Änderungen. Von den Originaldateien stehen dort nur Prüfsummen der Zeilen, im Klartext nur die neuen Zeilen. |
| `patches/files/` | Neue Dateien (deutsche Texte, kleines natives Modul, zwei Klassen). |
| `patches/classes3.dex` | Übersetzter Code aus `src/java`. |
| `src/` | Quelltext der neuen Teile (Java und C). |
| `dev/make_patch.py` | Erzeugt `changes.json` aus zwei zerlegten Ständen. |

## Den neuen Code selbst bauen

`patches/classes3.dex` entsteht aus `src/java` (mit den Platzhalter-Klassen aus
`src/java-stubs` nur zum Übersetzen):

```
javac -source 8 -target 8 -cp android.jar -d classes (alle .java aus src/java-stubs und src/java)
java -cp d8.jar com.android.tools.r8.D8 --min-api 21 --lib android.jar --output out classes/com/fimi/fix/*.class
```

`libnetfix.so` entsteht aus `src/native/netfix.c` mit dem Android NDK (arm64-v8a).

## Rechtliches

Die Mi Drone App, ihre Firmware und alle zugehörigen Marken gehören ihren
jeweiligen Inhabern. Dieses Repository enthält davon nichts. Die Dateien hier
stehen unter der MIT-Lizenz (siehe `LICENSE`).
Kartendaten © OpenStreetMap-Mitwirkende; Luftbilder © Esri und Datenlieferanten.

---

<a name="english"></a>
## English

Unofficial tool that rebuilds **your own copy** of the old Mi Drone 4K Android app
(version V 3.1.67.1, version code 367) so that it works on current Android versions. This repository
contains **no app and no firmware**.

> **Warning: use at your own risk.**
> This is a hobby project with no affiliation with Xiaomi or FIMI and no warranty.
> A drone is an aircraft: a bug in the app or a firmware change can lead to a
> crash, damage, injury or an unusable device. You are responsible for following
> the drone rules where you fly and for checking whether you may modify the app
> for yourself. Do not redistribute the patched APK.

### What the patch changes

| Area | Change |
|---|---|
| Connection | The 4K remote is found again over USB tethering (from Android 11 on, phones hand out other addresses than the app expects). |
| Language | German and English user interface instead of Chinese, switchable. |
| Voice | Voice prompts through the Android text-to-speech engine in the chosen language. |
| Map | OpenStreetMap and aerial imagery (Esri World Imagery) on top of the built-in map, cached on the phone. |
| Gimbal firmware | The app flashes the gimbal firmware from a local file, including an older version. Selection through the second launcher icon "MiDrone Extras". |
| Gimbal tuning | Gimbal sensitivity adjustable from 0 to 120 (original: 80 to 120). Needs gimbal firmware 2016 or newer; with 2006 the app asks for an update. With firmware 2030 the gimbal accepts values down to 50, so the minus button stops at 50. |
| Flight logs | Log file names without colons, so current Android can store them. Not yet tested with a drone. |
| Update list | Readable firmware names (flight controller, remote controller, gimbal, camera …) and a neutral description text instead of question marks. |
| Layout | Short button labels stay on one line, the font shrinks if needed (Android 8 and later). |
| Android | Starts on current Android versions (tested with Android 17 on arm64). |

### Requirements

- The **original APK** of the Mi Drone app in exactly this version:

  | | |
  |---|---|
  | Version | **V 3.1.67.1** (version code 367) |
  | Package name | `com.fimi.soul` |
  | File size | 87,266,197 bytes (about 83 MB) |
  | SHA-256 | `9baa68183f47fd01553ccd1f601a010ceec24938558f015e5a15003213af51cb` |

  The script rejects any other version. You find the version of an installed
  original app under Android settings → Apps → Mi Drone.
- [Python](https://www.python.org) 3.8 or newer
- Java 17 or newer (`java` and `keytool` on the PATH)
- [apktool](https://apktool.org) **3.0.3**, saved as `apktool.jar` next to `patch.py`
- Android SDK build-tools (`zipalign`, `apksigner`), for example from Android Studio
- A 64-bit ARM phone (arm64-v8a)

### Usage

```
python patch.py path/to/original.apk
```

The script checks the APK, unpacks it, applies the changes, rebuilds and signs it.
The result is `MiDrone-4K-patched.apk`.

The first run creates a signing key (`midrone-patch.jks` and `midrone-patch.pass`).
Keep both: only the same key lets you update the app later without uninstalling.
If the original app is installed, uninstall it first.

```
adb install -r MiDrone-4K-patched.apk
```

`python patch.py --help` lists the options.

### Using the app

- **Connect:** switch on USB tethering on the phone, then open the app.
- **MiDrone Extras** (second icon): choose the language and the gimbal firmware.
- **Gimbal firmware:** the firmware files are not included. If you have your own
  files, put them as `MI_GC_4K.2006` and `MI_GC_4K.2030` into the folder
  `MiDrone/firmware` on the phone. The app offers the chosen file as soon as its
  version differs from the one on the gimbal.
- **Map:** map tiles are stored when you look at them and are then available
  without internet.

### Known limits

- Fits exactly this app version only.
- Tested on one Windows PC and one phone so far.
- Wi-Fi mode is untested, only USB.
- English texts are heavily abbreviated in some narrow fields.
- Map tiles come from OpenStreetMap and Esri. Respect their terms of use and do
  not download tiles in bulk.

### Legal

The Mi Drone app, its firmware and all related trademarks belong to their
respective owners. None of it is part of this repository. The files here are
under the MIT license (see `LICENSE`).
Map data © OpenStreetMap contributors; imagery © Esri and its data providers.
