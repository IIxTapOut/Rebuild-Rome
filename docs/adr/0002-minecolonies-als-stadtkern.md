# ADR-0002: MineColonies als Stadtkern, eigene KI-Siedlungen statt Millénaire

**Status:** für die Stadt des Spielers ersetzt durch ADR-0013 · **Datum:** 2026-12-20

## Kontext
Der Spieler soll ein Dorf mit NPCs aufbauen, die bauen und sammeln. Fremde Kulturen sollen eigene Siedlungen haben.

## Optionen
1. **MineColonies** für die Spielerstadt – ausgereiftestes Kolonie-System, Bauarbeiter bauen sichtbar nach Blueprints,
   große Stil-Auswahl (u. a. Byzantine, Ancient Athens), Event-API.
2. **Millénaire 9** – Kulturdörfer inkl. Byzantiner, aber Beta und eigenes Komplett-System.
3. **Warhost / Ancient Warfare Reforged** – All-in-one (Fraktionen, NPC-Armeen, Belagerung, Worksites), aber Beta,
   viele fremde Pflichtabhängigkeiten.

## Entscheidung
MineColonies für den Spieler. Fremde Siedlungen erzeugt **unser Mod** (Structurize-Blueprints, eigener Planer,
eigene Simulation), damit alles aus einem Guss ist.

## Plan B
Falls MineColonies + Recruits sich als zu schwer verbindbar erweisen (M1-Spikes): Warhost erneut bewerten.
