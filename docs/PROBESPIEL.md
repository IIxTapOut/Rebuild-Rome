# Probespiel – Anleitung für Finn

**Paket:** `RebuildRome-0.9.0.mrpack` (die KI baut es mit `./gradlew build && python3 tools/build_mrpack.py` und schickt es im Chat). Nur für den eigenen Gebrauch.

## Installieren (Modrinth App)
1. Datei auf den PC laden. In der App in der Seitenleiste **neue Instanz erstellen → Modpack hochladen** und die `.mrpack` wählen. Die App lädt Minecraft 1.21.1, NeoForge, Java und alle Mods selbst.
2. Instanz-Einstellungen → **Java und Speicher** → 6 bis 8 GB.
3. **Spielen.** Der erste Start dauert länger.

Neue Version: neue Datei genauso als eigene Instanz einrichten. **Von 0.7.0 auf 0.8.0 am besten eine neue Welt beginnen:** MineColonies ist weg, alte Städte müssen neu gegründet werden, und Roms neue Bauten entstehen nur in neuen Welten. **Von 0.8.x auf 0.9.0 geht die alte Welt weiter:** den Ordner der Welt aus `saves` der alten Instanz in `saves` der neuen kopieren (Instanz → Ordner öffnen). Das gezeichnete Mittelmeer gibt es nur in einer neuen Welt.

## Welt erstellen
- **Neue Welt**, Reiter „Welt“ → **Welttyp „Mare Nostrum“** (der letzte in der Reihe: mit **Umschalt+Klick** auf den Knopf kommt er sofort). „Standard“ gibt weiter eine zufällige Welt.
- Reiter „Spiel“: Schwierigkeit mindestens Einfach (auf Friedlich kämpft keiner richtig). Cheats an, wenn man Dinge schnell ausprobieren will.
- **Karte vorher erzeugen (empfohlen):** siehe unten, „Welt vorab erzeugen“.
- **Straßen:** Die Hauptstädte auf demselben Land sind von Anfang an verbunden, Dörfer und deine Stadt hängen sich an. Die große Karte zeigt die Straßen, die du kennst.
- Das Erstellen dauert **ein bis zwei Minuten** (Platzsuche für Rom, auf dem langsamen Testrechner knapp zwei Minuten). Nicht abbrechen.
- Man startet vor den Toren. Rom baut sich in den ersten Minuten vor einem auf, ein Balken zeigt den Fortschritt. So lange ruckelt es.

## Die ersten Schritte
1. Durch das Tor zum Forum, in der **Curia** mit dem Konsul sprechen: Gründungsauftrag und Ausrüstung.
2. Kurz danach steht ein **guter Bauplatz auf der Karte** (grüner Kranz). Dort die **Groma** aufstellen und den Stadtplan öffnen. Jeder andere Platz geht auch, mindestens 220 Blöcke von Roms Mauern; das Menü sagt, wie gut das Land ist.
3. **Stadt gründen**: Straßen, Rathaus und die ersten Häuser entstehen von selbst.
4. **Taste G**: Stadtplan. Bauplatz anklicken, **Bauen**. Material kommt aus dem Staatsspeicher, Fehlendes wird gekauft. „Frei bauen“ setzt Aquädukte, Brücken und weitere Häuser, wohin du willst.
5. Mit dem Rang der Stadt kommen Ämter, Soldaten und Gebäude. `/senat` zeigt Aufträge und Wahlen.

## Tasten und Befehle
`G` Stadtplan · `K` Fähigkeiten und Gefolge · `H` Legionsbefehle · `N` Pferd · `O` Leibwache. Alles unter Steuerung → „Rebuild Rome“ änderbar.
`/senat` · `/rom leute` · `/rom orte` · `/rom ludus` · `/rom denkmal` · `/rom handel` · `/domus`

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

## Geprüft am 27.12.
175 GameTests und 363 Unit-Tests ohne MineColonies. Im Testclient angesehen: Gründung auf Land mit 14, 26 und 34 Blöcken Höhenunterschied, Straßennetz einer ganzen Welt, Menüs, Karte, Dorfleben. Das fertige Paket installiert wie mit einer Startsoftware: Welt erstellt, Rom steht nach dreizehn Minuten auf dem langsamen Testrechner.
