# System: Prozedurale Siedlungen fremder Kulturen

## Ziel
Kulturtypische Dörfer und Städte, die (a) natürlich ins Gelände passen, (b) über die Zeit wachsen,
(c) eine eigene Fraktion mit Diplomatie, Handel und Armee sind.

## Warum kein fertiger Mod?
- Millénaire hat lebendige Kulturdörfer, aber ein komplett eigenes NPC-/Wirtschaftssystem (zweites Spiel im Spiel).
- Recruits-Addons wie „Village Expansion“ / „Living Villages“ machen Vanilla-Dörfer zu Fraktionen, sind aber
  nicht für NeoForge 1.21.1 verfügbar und haben keine Kultur-Baustile. → **Als Ideenquelle nutzen.**
- Vanilla-Jigsaw kann Kulturdörfer erzeugen, aber nicht wachsen lassen.

## Konzept „Masterplan bei Gründung“
1. **Standortwahl** – Kultur-Präferenzen aus JSON (Biome, Küste, Hügel, Abstand zu anderen Siedlungen).
2. **Stadtplan nach Kultur-Layout**
   - Römer/Griechen: Raster (hippodamisch) auf flachem Land, angepasstes Raster am Hang mit Terrassen;
     Forum/Agora im Zentrum, Hauptstraßen (Cardo/Decumanus).
   - Gallier: Oppidum auf Hügelkuppe, Ringwall, organische Wege.
   - Germanen: lose Gehöfte entlang von Pfaden, Langhaus im Zentrum.
   Straßen folgen Höhenlinien (max. Steigung), Parzellen entlang der Straßen, jede mit Rolle
   (Wohnen, Handwerk, Militär, Tempel, Markt) und Größenklasse.
3. **Kern bauen** – Stufe 1 der Siedlung wird bei der Weltgenerierung gebaut.
4. **Wachstum** – Simulation füllt reservierte Parzellen in Prioritätsreihenfolge; Stufenaufstiege ersetzen
   Gebäude durch größere Varianten (z. B. Holzpalisade → Steinmauer).

## Simulation (pro Ingame-Tag, abstrakt)
`SettlementState`: Bevölkerung, Nahrung, Baumaterial, Wohlstand, Militärstärke, Bedrohung, Ruf ggü. Spieler.
- Wachstum = f(Nahrung, Wohlstand, Frieden); Krieg/Belagerung bremst.
- Handel mit dem Spieler erhöht Wohlstand beider Seiten.
- Militärstärke bestimmt Patrouillen/Armeegröße (Recruits-Einheiten der Kultur).

## Ausbaustufen
MineColonies-Gebäude haben 5 Stufen, jede ist ein eigener Bauplan (`…1.blueprint` … `…5.blueprint`).
KI-Siedlungen nutzen dieselben Stufen: Gründung mit Stufe 1, Wachstum = Umbau auf die nächste Stufe auf derselben
Parzelle (Parzelle wird bei Gründung für die größte Stufe reserviert). Nach jedem Umbau läuft der Terrain-Pass erneut.

## Blueprints
- Format: Structurize-Blueprints (gleiches Format wie MineColonies-Stilpakete) → wir können vorhandene
  Stile (Ancient Athens, Gaulish Village …) mitbenutzen und eigene ergänzen.
- Pool-Dateien je Kultur und Rolle in `data/rebuildrome/rebuildrome/blueprint_pools/`.
- Beim Platzieren ersetzt ein Processor MineColonies-Hüttenblöcke durch Deko-Blöcke.

## KI gegen KI (entschieden, ADR-0005)
- Siedlungen führen untereinander Krieg – **nur abstrakt** im Tages-Tick, ohne Einheiten und ohne Chunk-Laden.
- `SettlementState` bekommt dafür: `ownerFaction` (kann von `originCulture` abweichen), Zerstörungsgrad je Parzelle,
  Ereignisprotokoll.
- Beim nächsten Laden zieht die Bau-Warteschlange die Folgen nach: Banner/Soldaten der neuen Besitzer,
  Ruinen-Varianten zerstörter Gebäude, Wiederaufbau über Zeit.
- Meldungen an den Spieler bei wichtigen Ereignissen + Chronik.

## Offene Designfragen
- Wie viele Siedlungen pro Region? (Config, Start: ~1 pro 1000×1000 Blöcke)
