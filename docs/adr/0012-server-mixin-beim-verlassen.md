# ADR-0012: Ein Server-Mixin gegen Hänger beim Verlassen der Welt

**Status:** angenommen, 2026-12-24 · ergänzt ADR-0006 („keine Mixins auf der Serverseite“)

## Anlass
Dörfer und Hauptstädte laden ihr Land seit 24.12. weit vor dem Spieler. Beim Test hing das Spiel einmal minutenlang bei „Welt wird gespeichert“, weil noch Land erzeugt wurde.
Der Stapel zeigte die Stelle in Minecraft selbst: `ChunkMap.processUnloads` fragt beim Schließen ohne Zeitlimit immer wieder denselben unfertigen Chunk, ob er
gespeichert werden kann. Die Arbeit, die ihn fertig machen würde, kommt nie dran.

## Entscheidung
`mixin/ChunkMapMixin` gibt jeder Runde beim Schließen höchstens 20 ms und erledigt danach bis zu 40 ms lang die Arbeiten, auf die solche Chunks warten. Im laufenden Spiel ändert
der Mixin nichts. Weiterhin keine Mixins in Fremd-Mods.

## Nachtrag, 25.12.2026
Die erste Fassung begrenzte nur die Zeit je Runde (50 ms) und verließ sich darauf, dass der Server die wartenden Arbeiten danach selbst erledigt. Das tut er beim Schließen nicht, weil seine Zeit für den Tick dann schon
abgelaufen ist. Nach dem Bau eines neuen Rom hing das Spiel deshalb wieder, diesmal nachstellbar. Seitdem arbeitet der Mixin sie am Ende von `ChunkMap.tick` selbst ab.
Geprüft: drei Mal hintereinander mitten in neuem Land beendet, geschlossen nach 10, 4 und 6 Sekunden.

## Geprüft (erste Fassung)
Zweimal mitten im Erzeugen von Land beendet: gespeichert nach je 4 Sekunden. Ohne den Mixin trat der Hänger bei rund zehn Läufen einmal auf, die Gegenprobe ist also kein harter Beweis.
