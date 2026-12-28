# Probespiel – Anleitung für Finn

**Paket:** `RebuildRome-0.9.2.mrpack` (die KI baut es mit `./gradlew build && python3 tools/build_mrpack.py` und schickt es im Chat). Nur für den eigenen Gebrauch.

## Installieren (Modrinth App)
1. Datei auf den PC laden. In der App in der Seitenleiste **neue Instanz erstellen → Modpack hochladen** und die `.mrpack` wählen. Die App lädt Minecraft 1.21.1, NeoForge, Java und alle Mods selbst.
2. Instanz-Einstellungen → **Java und Speicher** → 6 bis 8 GB.
3. **Spielen.** Der erste Start dauert länger.

Neue Version: neue Datei genauso als eigene Instanz einrichten. **Von 0.7.0 auf 0.8.0 am besten eine neue Welt beginnen:** MineColonies ist weg, alte Städte müssen neu gegründet werden, und Roms neue Bauten entstehen nur in neuen Welten. **Von 0.8.x auf 0.9.0 geht die alte Welt weiter:** den Ordner der Welt aus `saves` der alten Instanz in `saves` der neuen kopieren (Instanz → Ordner öffnen). Das gezeichnete Mittelmeer gibt es nur in einer neuen Welt. **Von 0.9.0 auf 0.9.1:** Zufallswelten gehen weiter. Für „Mare Nostrum“ eine neue Welt beginnen: Die Karte hat sich geändert, in einer Welt aus 0.9.0 gäbe es Kanten zwischen altem und neuem Land, und Schiffe fahren dort nicht. **Von 0.9.1 auf 0.9.2:** Eine Welt aus 0.9.1 läuft weiter, der ruhigere Boden kommt aber nur in neu entdecktem Land.

## Welt erstellen
- **Neue Welt**, Reiter „Welt“ → **Welttyp „Mare Nostrum“** (der letzte in der Reihe: mit **Umschalt+Klick** auf den Knopf kommt er sofort). „Standard“ gibt weiter eine zufällige Welt.
- Reiter „Spiel“: Schwierigkeit mindestens Einfach (auf Friedlich kämpft keiner richtig). Cheats an, wenn man Dinge schnell ausprobieren will.
- **Karte vorher erzeugen (empfohlen):** siehe unten, „Welt vorab erzeugen“.
- **Straßen:** Die Hauptstädte auf demselben Land sind von Anfang an verbunden, Dörfer und deine Stadt hängen sich an. Die große Karte zeigt die Straßen, die du kennst.
- „Mare Nostrum“ ist in unter einer Minute erstellt, eine zufällige Welt braucht **ein bis zwei Minuten** (Platzsuche für Rom). Nicht abbrechen.
- Man startet vor den Toren. Rom baut sich in den ersten Minuten vor einem auf, ein Balken zeigt den Fortschritt. So lange ruckelt es.

## Welt vorab erzeugen (Chunky, einmalig, empfohlen)
Damit es beim Reisen nicht ruckelt. Befehle müssen erlaubt sein. Im Chat, wenn Rom steht:
1. `/chunky center 0 0`
2. `/chunky radius 3000` (Italien, Sizilien, Alpen, Karthago, ein Stück Griechenland; 142.000 Chunks, etwa 1 GB) oder `/chunky radius 2000` (63.000 Chunks, etwa 0,5 GB)
3. `/chunky start`, und das Spiel einfach offen lassen. Anhalten mit `/chunky pause`, weiter mit `/chunky continue`, Stand mit `/chunky progress`.

Der Testrechner (2 Kerne, die nebenbei auch das Bild rechnen) schafft 8 Chunks je Sekunde. Ein PC mit 6 Kernen und Grafikkarte sollte ein Mehrfaches schaffen; die Anzeige im Chat sagt nach einer Minute, wie lange es noch dauert.
Die ganze Karte braucht niemand auf einmal. Städte und Dörfer entstehen erst, wenn du in ihre Nähe kommst.

## Die ersten Schritte
1. Durch das Tor zum Forum, in der **Curia** mit dem Konsul sprechen: Gründungsauftrag und Ausrüstung.
2. Kurz danach steht ein **guter Bauplatz auf der Karte** (grüner Kranz). Dort die **Groma** aufstellen und den Stadtplan öffnen. Jeder andere Platz geht auch, mindestens 220 Blöcke von Roms Mauern; das Menü sagt, wie gut das Land ist.
3. **Stadt gründen**: Straßen, Rathaus und die ersten Häuser entstehen von selbst.
4. **Taste G**: Stadtplan. Bauplatz anklicken, **Bauen**. Material kommt aus dem Staatsspeicher, Fehlendes wird gekauft. „Frei bauen“ setzt Aquädukte, Brücken und weitere Häuser, wohin du willst.
5. Mit dem Rang der Stadt kommen Ämter, Soldaten und Gebäude. `/senat` zeigt Aufträge und Wahlen.

## Tasten und Befehle
`G` Stadtplan · `K` Fähigkeiten und Gefolge · `H` Legionsbefehle · `N` Pferd · `O` Leibwache. Alles unter Steuerung → „Rebuild Rome“ änderbar.
`/senat` · `/rom leute` · `/rom orte` · `/rom ludus` · `/rom denkmal` · `/rom handel` · `/domus`

## Schiffe (neu in 0.9.1, nur in neuen Welten mit „Mare Nostrum“)
- Nächster Hafen: **Ostia**, gut 450 Blöcke südwestlich von Rom. Am Pier die **Glocke** läuten oder das Schiff anklicken: Ziele, Preis, Wartezeit. „Mitfahren“ (Ostia – Syrakus etwa 14 Minuten) oder „Abkürzen“.
- An Bord zeigt ein Rechtsklick auf das Schiff die Restzeit. Am Ziel gehst du von selbst an Land.
- Boote siehst du auf allen großen Flüssen. Schön anzusehen: Nil bei Memphis, Rheinschlucht, Donaubrücken.
- Zu viel für den PC? Einstellungen → „Schiffe“ aus.

## Shader und Purescale vergleichen
Beides liegt bei und ist aus. Am besten in Rom auf der Hauptstraße testen, Bildrate mit `F7` oder `F3`.
1. **`F10`** schaltet den Shader an und aus (das erste Mal dauert es einige Sekunden). Er steht auf „Mittel“. `F8` → „Shader-Einstellungen“ (geht, wenn er an ist) → Profil „Niedrig“, wenn es ruckelt, „Hoch“, wenn noch Luft ist.
2. **`F6`** schaltet Purescale an und aus, `F9` öffnet seine Einstellungen. Es rechnet das Bild kleiner und vergrößert es wieder. Das hilft nur, wenn die Grafikkarte bremst, also vor allem mit Shader.
3. Interessant ist: ohne alles, nur Shader, Shader und Purescale.

## Worauf ich Feedback brauche
- Wie lange dauert das Erstellen der Welt, und wie flüssig läuft es in Rom?
- Ist Dentatus im Zweikampf zu leicht oder zu schwer?
- Passen Preise und Tempo (Denare, Schule, Ämter)?
- Schwebendes, Lücken, komisches Gelände → Screenshot mit Koordinaten (F3).
- Absturz → `crash-reports/` oder `logs/latest.log` aus dem Ordner der Instanz schicken.

## Bekannt
- Via Romana kann beim Laden einer Welt selten abstürzen (einmal auf dem langsamen Testrechner gesehen). Neu starten hilft.
- Belagerungen sind zurückgestellt: Tore und Mauern gehen im Krieg nicht kaputt.

## Geprüft am 28.12.
180 GameTests und 375 Unit-Tests. Im Testclient angesehen: alle neun Hauptstädte, alle 21 Städte, alle sechs großen Häfen mit offener Einfahrt, neun Schiffsmodelle, Durchfahrten unter den Brücken an Donau und Oder, Mitfahren und Abkürzen, Brücken über
Nil, Donau, Po und Axius, Nildelta, Rheinschlucht, Gibraltar, Olymp, Meteora, Vesuv, Ätna, Stromboli, 21 der 23 kleinen Orte, die große Karte. Straßennetz: alle Orte verbunden, keine Straße kreuzt einen Seeweg. Das fertige Paket installiert wie mit
einer Startsoftware: Die neue Welt ist nach 40 Sekunden da, Rom steht nach knapp acht Minuten, Ostia mit Hafen zwei Minuten nach der Ankunft dort (langsamer Testrechner). Rauch der Vulkane auch mit Shader sichtbar (0.9.0).
