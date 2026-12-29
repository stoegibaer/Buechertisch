# Büchertisch

Android-App für den Bestand eines Büchertischs: Strichcode scannen, sehen ob und wie oft ein Buch da ist, Verkäufe eintragen.

**[Neueste Version herunterladen](https://github.com/stoegibaer/Buechertisch/releases/latest)** (ab Android 8)

- Buchdaten über die ISBN von der Deutschen Nationalbibliothek, ersatzweise Open Library
- Scannen auch ohne Internet, die Titel werden später nachgeladen
- Eigenes Titelbild per Kamera oder aus der Galerie, wenn keines gefunden wird
- Suche, Filter, Sortierung, offene Zahlungen
- Alle Daten liegen auf dem Handy, Sicherung als Datei und Export für Excel

## Bauen

```
./gradlew testDebugUnitTest assembleRelease
```

Für signierte Releases braucht es `keystore.properties` und `release.jks` im Projektordner. Beide sind nicht im Repository. Updates lassen sich nur installieren, wenn sie mit demselben Schlüssel signiert sind.
