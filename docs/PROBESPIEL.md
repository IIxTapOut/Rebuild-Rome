# Probespiel – Anleitung für Finn

**Paket:** `RebuildRome-0.7.0.mrpack` (die KI baut es mit `./gradlew build && python3 tools/build_mrpack.py` und schickt es im Chat). Nur für den eigenen Gebrauch: Die MineColonies-Dateien darin dürfen nicht weiterverteilt werden.

## Installieren (Modrinth App)
1. Datei auf den PC laden. In der App in der Seitenleiste **neue Instanz erstellen → Modpack hochladen** und die `.mrpack` wählen. Die App lädt Minecraft 1.21.1, NeoForge, Java und alle Mods selbst.
2. Instanz-Einstellungen → **Java und Speicher** → 6 bis 8 GB.
3. **Spielen.** Der erste Start dauert länger.

Neue Version: neue Datei genauso als eigene Instanz einrichten. Die Welt liegt in der alten Instanz unter `saves/` und lässt sich hinüberkopieren (vorher sichern).

## Welt erstellen
- **Neue Welt**, Welttyp Standard, Schwierigkeit mindestens Einfach (auf Friedlich kämpft keiner richtig). Cheats an, wenn man Dinge schnell ausprobieren will.
- Das Erstellen dauert **ein bis zwei Minuten** (Platzsuche für Rom, auf dem langsamen Testrechner knapp zwei Minuten). Nicht abbrechen.
- Man startet vor den Toren. Rom baut sich in den ersten Minuten vor einem auf, ein Balken zeigt den Fortschritt. So lange ruckelt es.

## Die ersten Schritte
1. Durch das Tor zum Forum, in der **Curia** mit dem Konsul sprechen: Gründungsauftrag und Ausrüstung.
2. Mindestens 220 Blöcke von Roms Mauern weggehen, eine flache Stelle suchen, die **Groma** aufstellen und den Stadtplan öffnen.
3. Häuser baut man im Stil **Roma**. Die Bürger holen das Material aus dem Lager.
4. Mit der Stadtstufe kommen Ämter, Soldaten und Gebäude. `/senat` zeigt Aufträge und Wahlen.

## Tasten und Befehle
`K` Fähigkeiten und Gefolge · `H` Legionsbefehle · `N` Pferd · `O` Leibwache. Alles unter Steuerung → „Rebuild Rome“ änderbar.
`/senat` · `/rom leute` · `/rom orte` · `/rom ludus` · `/rom denkmal` · `/rom handel` · `/domus`

## Worauf ich Feedback brauche
- Wie lange dauert das Erstellen der Welt, und wie flüssig läuft es in Rom?
- Ist Dentatus im Zweikampf zu leicht oder zu schwer?
- Passen Preise und Tempo (Denare, Schule, Ämter)?
- Schwebendes, Lücken, komisches Gelände → Screenshot mit Koordinaten (F3).
- Absturz → `crash-reports/` oder `logs/latest.log` aus dem Ordner der Instanz schicken.

## Bekannt
- Via Romana kann beim Laden einer Welt selten abstürzen (einmal auf dem langsamen Testrechner gesehen). Neu starten hilft.
- Belagerungen sind zurückgestellt: Tore und Mauern gehen im Krieg nicht kaputt.

## Geprüft am 26.12.
Paket wie in einem Launcher eingerichtet (echtes NeoForge, alle 32 Mods, Sodium an): startet, neue Welt entsteht, Rom steht vor dem Startpunkt.
