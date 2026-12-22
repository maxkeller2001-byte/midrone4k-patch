# midrone4k-patch

Macht die alte **Mi Drone 4K**-App (Android, Versionscode 367) auf aktuellen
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
| Gimbal-Abstimmung | Die Gimbal-Empfindlichkeit lässt sich von 0 bis 120 einstellen (Original: 80 bis 120). Ob der Gimbal Werte unter 80 annimmt, ist ungetestet. |
| Android | Start auf aktuellen Android-Versionen (getestet mit Android 17 auf arm64). |

## Voraussetzungen

- Die **Original-APK** der Mi Drone App, Versionscode 367.
  SHA-256: `9baa68183f47fd01553ccd1f601a010ceec24938558f015e5a15003213af51cb`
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
- Kein WLAN-Modus getestet, nur USB.
- Flugprotokolle werden unter aktuellem Android nicht gespeichert.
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
(version code 367) so that it works on current Android versions. The repository
contains no app and no firmware.

**Use at your own risk.** No affiliation with Xiaomi or FIMI, no warranty. A drone
can cause damage or injury; a firmware change can leave a device unusable. You are
responsible for following local drone rules and for checking whether you may
modify the app for yourself. Do not redistribute the patched APK.

Changes: USB tethering connection to the 4K remote on Android 11+, German and
English user interface (switchable), voice prompts through the Android speech
engine, OpenStreetMap and Esri imagery map tiles, flashing the gimbal firmware
from a local file (including an older version), gimbal sensitivity adjustable from 0 to 120 (original: 80 to 120; untested whether the gimbal accepts values below 80), a second launcher icon
"MiDrone Extras" for these choices.

Requirements: the original APK (SHA-256 above), Python 3.8+, Java 17+,
apktool 3.0.3 saved as `apktool.jar` next to `patch.py`, Android SDK build-tools,
an arm64 phone.

```
python patch.py path/to/original.apk
adb install -r MiDrone-4K-patched.apk
```

The first run creates a signing key (`midrone-patch.jks`, `midrone-patch.pass`);
keep both for later updates. Uninstall the original app first.
