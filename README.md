# CYBER//PLAYER

MP3-/Audio-Player für Android (Kotlin, Jetpack Compose, Media3) im Cyberpunk-Design.

## Features
- Gerätescan (MediaStore) + manueller Import per Dateiauswahl oder Ordner (SAF, rekursiv)
- Wiedergabe als Foreground-Service mit Media-Notification, Lockscreen-/Headset-Steuerung
- Playlists (anlegen, umbenennen, löschen, Titel hinzufügen/entfernen), Favoriten
- Warteschlange (als Nächstes, anhängen, entfernen, springen), Shuffle, Repeat (aus/alle/eins)
- Suche, Sortierung, Cover (eingebettet oder MediaStore), Mini-Player, Now-Playing
- Equalizer + Bass-Boost, Tempo 0.75x–2x, Sleep-Timer

## Build
```
./gradlew assembleDebug      # app/build/outputs/apk/debug/app-debug.apk
```
Benötigt JDK 17+ und Android SDK (Platform 35, Build-Tools 35.0.0); Pfad in `local.properties` (`sdk.dir=...`).
Fertige APK: `dist/CyberPlayer-release.apk` (Release-signiert). Keystore + `keystore.properties` liegen bewusst nicht im Repo (`./gradlew assembleRelease` liest `keystore.properties` mit storeFile/storePassword/keyAlias/keyPassword).

## GitHub Actions
`.github/workflows/build-apk.yml` baut bei jedem Push die APK (Artifact `CyberPlayer-apk`).
Ein Tag `v*` (z. B. `git tag v1.0 && git push origin v1.0`) erzeugt zusätzlich ein GitHub Release mit der APK.
Für Release-Signierung die Repo-Secrets `KEYSTORE_BASE64` (`base64 -w0 keystore.jks`), `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD` setzen; ohne Secrets wird mit dem Debug-Schlüssel signiert.
