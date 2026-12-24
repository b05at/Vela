# Vela

Schlichter, seniorentauglicher Startbildschirm für **Android TV / Google TV** im Apple-TV-Stil – plus **Vela Setup**, eine Handy-App, die den Fernseher über WLAN-Debugging einrichtet.

Das Repo enthält zwei Apps:

| App | Datei | Gerät |
|---|---|---|
| **Vela TV** | `Vela-TV-x.apk` | Fernseher / Streaming-Stick |
| **Vela Setup** | `Vela-Setup-x.apk` | Handy |

## Android TV

APK `Vela-TV-x.apk` (App-ID `at.b05.vela.tv`):

- **Apple-TV-Stil**: großes „Top Shelf“ mit der gewählten App, ruhige 16:9-Kacheln, die sich beim Auswählen anheben, dunkler Hintergrund, Uhr oben rechts
- **Statusleiste**: Begrüßung, große Uhr, Datum; rechts Eingänge (nur bei Fernsehern mit HDMI), Netzwerk, Werbeblocker, Schlaf-Timer und Einstellungen
- Farbiges Leuchten passend zur gewählten App, Dock-Glasfläche in der ersten Reihe
- **Automatische Updates**: Vela prüft täglich GitHub, lädt neue Versionen und spielt sie selbst ein (ab Android 12 nach dem ersten Mal ohne Rückfrage; sonst erscheint „Update installieren“ in der Statusleiste). Abschaltbar in den Einstellungen.
- **Statusleiste anpassen**: Symbole aus- und einblenden oder verschieben (Vela-Einstellungen → Statusleiste oder Vela Setup)
- **Vela-Einstellungen**: „Einstellungen“ oben rechts lange drücken (kurz drücken öffnet die Android-Einstellungen)
- **Werbeblocker**: AdGuard DNS per Klick in der Statusleiste an/aus (über „Privates DNS“, ohne VPN; braucht die Freigabe aus Vela Setup Schritt 3)
- **Schlaf-Timer** in der Statusleiste: 30 / 60 / 90 Minuten oder 2 Stunden, danach geht der Fernseher in Standby (eine Minute vorher kommt ein Hinweis; braucht den Home-Tasten-Dienst)
- **Apps verschieben**: OK auf einer Kachel lange drücken → Kachel wackelt → mit den Pfeiltasten verschieben → OK legt ab
- Bedienung mit der Fernbedienung (D-Pad)
- Apps mit TV-Banner werden im Banner-Format gezeigt
- **Sprung-Symbole (Deeplinks)** und **Webseiten**, z. B. direkt zu einer Sendung in der ZDF-App – am bequemsten mit Vela Setup am Handy anlegen
- **Home-Taste übernehmen** (wie Projectivy): In den Einstellungen unter *Home-Taste* die Bedienungshilfe „Vela TV – Home-Taste“ einschalten. Sobald der Google-TV-Startbildschirm erscheint (Home-Taste, Zurück aus einer App, Einschalten), holt Vela sich nach vorne. Google TV bleibt installiert; abschalten jederzeit über den Schalter oder die Bedienungshilfen.
- Lässt sich die Bedienungshilfe nicht einschalten (gesperrte Einstellungen bei installierten APKs), per ADB:
  ```
  adb shell appops set at.b05.vela.tv ACCESS_RESTRICTED_SETTINGS allow
  adb shell settings put secure enabled_accessibility_services at.b05.vela.tv/at.b05.vela.HomeOverrideService
  adb shell settings put secure accessibility_enabled 1
  ```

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

## Installation

1. **Vela Setup** aus den [Releases](https://github.com/b05at/Vela/releases) aufs Handy installieren
2. Am Fernseher Entwickleroptionen freischalten (Einstellungen → System → Info → 7× auf den Build tippen), dann „USB-Debugging“ und „Kabelloses Debugging“ einschalten
3. In Vela Setup verbinden und die Schritte durchgehen: Vela TV installieren, als Startbildschirm festlegen, Launcher einrichten

Mindestens Android 10.

## Build

Jeder Push auf `main` baut per GitHub Actions beide signierten APKs und veröffentlicht sie als Release.
Lokal: `./gradlew assembleRelease`

Signiert wird mit dem Schlüssel unter `keystore/` (immer derselbe, damit In-App-Updates funktionieren).
Optional kann über die Secrets `VELA_KEYSTORE_BASE64`, `VELA_KEYSTORE_PASSWORD`, `VELA_KEY_ALIAS`, `VELA_KEY_PASSWORD` ein eigener Schlüssel verwendet werden.
