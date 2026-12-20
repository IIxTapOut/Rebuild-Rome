# ADR-0004: Siedlungen mit „Masterplan bei Gründung“

**Status:** angenommen · **Datum:** 2026-12-20

## Entscheidung
Bei der Gründung einer KI-Siedlung wird der vollständige Stadtplan (Straßen, Parzellen, Mauer, Rollen) passend
zum Gelände berechnet und gespeichert. Gebaut wird zunächst nur der Kern; Wachstum füllt reservierte Parzellen.

## Begründung
- Keine Kollisionen und keine „Gebäude auf der Straße“ beim späteren Wachstum.
- Siedlung sieht in jeder Ausbaustufe geplant und kulturtypisch aus.
- Terrain-Erdarbeiten sind pro Parzelle vorab bekannt und testbar.

## Folgen
Masterplan wird in `SavedData` gespeichert (Größe beachten: Parzellen als Rechtecke, nicht als Blocklisten).
