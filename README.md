# Vela

Einfacher, seniorentauglicher Android-Startbildschirm (Launcher) mit großen Symbolen.

## Funktionen

- **Große Kacheln** mit Uhr und Datum, 1–4 Spalten, Symbol- und Schriftgröße einstellbar
- **Dock** unten mit bis zu 5 Lieblings-Apps (abschaltbar); Einstellungen wahlweise über 3 s Halten der Uhr oder des Docks
- **App-Übersicht** (optional): nach oben wischen oder „Alle Apps“; lange drücken legt eine App auf den Startbildschirm
- **Bildschirm aus per Doppeltipp** auf eine freie Stelle (optional, über eine kleine Bedienungshilfe; Entsperren per Fingerabdruck bleibt möglich)
- **Keine App-Übersicht** – angezeigt wird nur, was in den Einstellungen ausgewählt wurde
- **Wählbarer Hintergrund**: Farben (ohne Rot), eigenes Foto oder das **Systemhintergrundbild** (inkl. Zugang zur System-Hintergrundauswahl), optional abgedunkelt
- **Einheitliche Symbole**: App-Symbole werden in dieselbe abgerundete Form gebracht; Kachelstile *Farbig* (Farbton passend zum Symbol), *Hell* und *Glas*
- **Webseiten anheften**: öffnen immer im Standardbrowser, mit automatisch geladenem Webseiten-Symbol
- **Sprung-Symbole (Deeplinks)**: eigene Symbole, die direkt an eine bestimmte Stelle in einer App führen – z. B. zu einer Sendung in der ZDF-App
- **Assistent** für Sprung-Symbole:
  1. Link übernehmen – in der App (z. B. ZDF) auf *Teilen* → **„Als Symbol auf Vela“**, oder Link/Deeplink einfügen
  2. Ziel-App wird automatisch erkannt (registrierte App, vermutete App anhand der Domain oder Browser) – mit *Ausprobieren*
  3. Name und Symbol: Standard-Symbol der App, **Vorschaubild der Seite**, eingebautes Symbol mit Farbe oder eigenes Bild
- **Versteckte Einstellungen**: App „Vela Einstellungen“ starten oder am Startbildschirm die Uhr **3 Sekunden gedrückt halten**; optional mit PIN
- Zurück-Taste und Doppeltippen werden am Startbildschirm abgefangen
- **Updates direkt in der App** über GitHub-Releases

## Vela Setup (Handy-App)

`Vela-Setup-x.apk` aufs Handy installieren. Die App verbindet sich über **Android-Debugging im WLAN** mit dem Fernseher (wie `adb`, nur ohne PC) und kann:

- Fernseher im WLAN finden (Kabelloses Debugging), koppeln (6-stelliger Code) oder per IP:5555 verbinden
- **Vela TV installieren/aktualisieren** (neueste Release-APK direkt von GitHub)
- Vela als **Standard-Startbildschirm** festlegen und den **Home-Tasten-Dienst** ohne Fummeln einschalten (inkl. Selbstreparatur nach Updates)
- Den **System-Startbildschirm deaktivieren** – wie [cleanyourtv](https://github.com/gathin23/cleanyourtv) per `pm disable-user`, nie deinstalliert, mit automatischer Rücknahme falls die Home-Taste danach nicht bei Vela landet, und **Wiederherstellen** per Knopf
- **Debloat** mit den getesteten Listen aus [cleanyourtv](https://github.com/gathin23/cleanyourtv) (MIT-Lizenz, über 500 TV-Modelle; Modell wird automatisch erkannt) oder über „Alle Apps“ – Häkchen setzen, übernehmen, jederzeit umkehrbar
- „Google TV Einrichtung“ (setupwraith) wird nur auf Wunsch abgeschaltet: ohne sie funktioniert Casten vom Handy nach einem Neustart nicht mehr; vorher wird geprüft, dass ihr nicht das gespeicherte WLAN gehört
- **Sprung-Symbole und Webseiten am Handy anlegen**: Link einfügen oder aus einer App „Teilen“ → „Vela Setup“; Ziel-App am Fernseher wird vorgeschlagen, Name und Vorschaubild werden automatisch geholt
- **Hintergrundfoto** vom Handy auf den Fernseher laden und wieder löschen
- **Aktualisiert sich selbst** über GitHub-Releases
- Den **Launcher einrichten**: Apps (mit Symbolen vom TV), Reihenfolge, Spalten, Kachelstil, Schrift, Uhr, Hintergrund – und mit einem Tipp auf den Fernseher übertragen

## Android TV

Eigene APK `Vela-TV-x.apk` (App-ID `at.b05.vela.tv`), parallel zur Handy-Version installierbar:

- **Apple-TV-Stil**: großes „Top Shelf“ mit der gewählten App, ruhige 16:9-Kacheln, die sich beim Auswählen anheben, dunkler Hintergrund, Uhr oben rechts
- **Statusleiste** wie im Vorbild: Begrüßung, große Uhr, Datum; rechts Eingänge (falls vorhanden), Netzwerk, Einstellungen und das Vela-Symbol für die Launcher-Einstellungen
- Farbiges Leuchten passend zur gewählten App, großer App-Name, aktive Reihe in einer Glasfläche
- **Automatische Updates**: Vela prüft täglich GitHub, lädt neue Versionen und spielt sie selbst ein (ab Android 12 nach dem ersten Mal ohne Rückfrage; sonst erscheint „Update installieren“ in der Statusleiste). Abschaltbar in den Einstellungen.
- **Statusleiste anpassen**: Symbole aus- und einblenden oder verschieben (Vela-Einstellungen → Statusleiste oder Vela Setup)
- **Vela-Einstellungen**: „Einstellungen“ oben rechts lange drücken (kurz drücken öffnet die Android-Einstellungen)
- **Werbeblocker**: AdGuard DNS per Klick in der Statusleiste an/aus (über „Privates DNS“, ohne VPN; braucht die Freigabe aus Vela Setup Schritt 3)
- **Schlaf-Timer** in der Statusleiste: 30 / 60 / 90 Minuten oder 2 Stunden, danach geht der Fernseher in Standby (eine Minute vorher kommt ein Hinweis; braucht den Home-Tasten-Dienst)
- **Apps verschieben**: OK auf einer Kachel lange drücken → Kachel wackelt → mit den Pfeiltasten verschieben → OK legt ab
- Bedienung mit der Fernbedienung (D-Pad)
- Apps mit TV-Banner werden im Banner-Format gezeigt
- Einstellungen: nach oben zur Uhr gehen und **OK 3 Sekunden halten** – oder bequem mit **Vela Setup** am Handy
- **Home-Taste übernehmen** (wie Projectivy): In den Einstellungen unter *Home-Taste* die Bedienungshilfe „Vela TV – Home-Taste“ einschalten. Sobald der Google-TV-Startbildschirm erscheint (Home-Taste, Zurück aus einer App, Einschalten), holt Vela sich nach vorne. Google TV bleibt installiert; abschalten jederzeit über den Schalter oder die Bedienungshilfen.
- Lässt sich die Bedienungshilfe nicht einschalten (gesperrte Einstellungen bei installierten APKs), per ADB:
  ```
  adb shell appops set at.b05.vela.tv ACCESS_RESTRICTED_SETTINGS allow
  adb shell settings put secure enabled_accessibility_services at.b05.vela.tv/at.b05.vela.HomeOverrideService
  adb shell settings put secure accessibility_enabled 1
  ```

## Installation

1. Neueste APK unter [Releases](https://github.com/b05at/Vela/releases) herunterladen und installieren
2. „Vela Einstellungen“ öffnen → **Als Startbildschirm festlegen**
3. Apps auswählen, Sprung-Symbole anlegen, Hintergrund wählen

Mindestens Android 10.

## Build

Jeder Push auf `main` baut per GitHub Actions eine signierte Release-APK und veröffentlicht sie als Release.
Lokal: `./gradlew assembleRelease`

Signiert wird mit dem Schlüssel unter `keystore/` (immer derselbe, damit In-App-Updates funktionieren).
Optional kann über die Secrets `VELA_KEYSTORE_BASE64`, `VELA_KEYSTORE_PASSWORD`, `VELA_KEY_ALIAS`, `VELA_KEY_PASSWORD` ein eigener Schlüssel verwendet werden.
