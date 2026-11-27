# Vela

Einfacher, seniorentauglicher Android-Startbildschirm (Launcher) mit großen Symbolen.

## Funktionen

- **Große Kacheln** mit Uhr und Datum, 1–4 Spalten, Symbol- und Schriftgröße einstellbar
- **Keine App-Übersicht** – angezeigt wird nur, was in den Einstellungen ausgewählt wurde
- **Wählbarer Hintergrund**: Farben (ohne Rot), eigenes Foto oder das **Systemhintergrundbild** (inkl. Zugang zur System-Hintergrundauswahl), optional abgedunkelt
- **Einheitliche Symbole**: App-Symbole werden in dieselbe abgerundete Form gebracht; Kachelstile *Farbig* (Farbton passend zum Symbol), *Hell* und *Glas*
- **Sprung-Symbole (Deeplinks)**: eigene Symbole, die direkt an eine bestimmte Stelle in einer App führen – z. B. zu einer Sendung in der ZDF-App
- **Assistent** für Sprung-Symbole:
  1. Link übernehmen – in der App (z. B. ZDF) auf *Teilen* → **„Als Symbol auf Vela“**, oder Link/Deeplink einfügen
  2. Ziel-App wird automatisch erkannt (registrierte App, vermutete App anhand der Domain oder Browser) – mit *Ausprobieren*
  3. Name und Symbol: Standard-Symbol der App, **Vorschaubild der Seite**, eingebautes Symbol mit Farbe oder eigenes Bild
- **Versteckte Einstellungen**: App „Vela Einstellungen“ starten oder am Startbildschirm die Uhr **3 Sekunden gedrückt halten**; optional mit PIN
- Zurück-Taste und Doppeltippen werden am Startbildschirm abgefangen
- **Updates direkt in der App** über GitHub-Releases

## Android TV

Eigene APK `Vela-TV-x.apk` (App-ID `at.b05.vela.tv`), parallel zur Handy-Version installierbar:

- Bedienung mit der Fernbedienung (D-Pad), fokussierte Kachel wird vergrößert und umrandet
- Apps mit TV-Banner werden im Banner-Format gezeigt
- Einstellungen: nach oben zur Uhr gehen und **OK 3 Sekunden halten** – oder „Vela TV Einstellungen“ in der App-Liste
- Hinweis: Google TV / Chromecast erlaubt keinen eigenen Standard-Startbildschirm. Auf vielen anderen Android-TV-Boxen und Fire TV (über Umwege) geht es.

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
