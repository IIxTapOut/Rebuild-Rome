# ADR-0012: Ein Server-Mixin gegen Hänger beim Verlassen der Welt

**Status:** angenommen, 2026-12-24 · ergänzt ADR-0006 („keine Mixins auf der Serverseite“)

## Anlass
Dörfer und Hauptstädte laden ihr Land seit 24.12. weit vor dem Spieler. Beim Test hing das Spiel einmal minutenlang bei „Welt wird gespeichert“, weil noch Land erzeugt wurde.
Der Stapel zeigte die Stelle in Minecraft selbst: `ChunkMap.processUnloads` fragt beim Schließen ohne Zeitlimit immer wieder denselben unfertigen Chunk, ob er
gespeichert werden kann. Die Arbeit, die ihn fertig machen würde, kommt nie dran.

## Entscheidung
`mixin/ChunkMapMixin` gibt jeder Runde beim Schließen höchstens 50 ms. Danach laufen die wartenden Arbeiten weiter, der Chunk wird fertig und die Welt schließt. Im laufenden Spiel ändert
der Mixin nichts. Weiterhin keine Mixins in Fremd-Mods.

## Geprüft
Zweimal mitten im Erzeugen von Land beendet: gespeichert nach je 4 Sekunden. Ohne den Mixin trat der Hänger bei rund zehn Läufen einmal auf, die Gegenprobe ist also kein harter Beweis.
