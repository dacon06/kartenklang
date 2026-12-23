# Kartenklang

Musikquiz für Android: QR-Karte scannen, Song hören, Jahr raten, dann aufdecken.

- Spielt Musikdateien aus einem Ordner auf dem Handy. In der App ist keine Musik enthalten.
- Kein Konto, keine Werbung, kein Internetzugriff. Die App fragt nur nach der Kamera.
- Ab Android 8.

**Installieren:** Die Adresse dieser Seite in [Obtainium](https://github.com/ImranR98/Obtainium) hinzufügen oder die APK unter „Releases“ laden.

**Karten:** Der QR-Code enthält `MK-` und die Nummer aus `Songliste.csv`. Vergebene Nummern nicht ändern, sonst passen gedruckte Karten nicht mehr.

**Bauen:** `bash app/bauen.sh <Version> <Versionsnummer>` unter Windows mit Git Bash, Android Studio und den Android-Paketen `platform-34` und `build-tools 34` im Ordner `sdk`.

Privates Hobbyprojekt, keine Verbindung zu anderen Musikspielen. QR-Erkennung: [ZXing](https://github.com/zxing/zxing), Apache-Lizenz 2.0.
