# Changelog

Neueste Einträge oben. Format: `## JJJJ-MM-TT – Kurztitel` + Stichpunkte.

## 2026-12-20 – Rahmen festgelegt
- Finns Entscheidungen eingetragen: Einzelspieler, Kulturen Römer/Griechen/Barbaren, Griechen zuerst, Mythologie später (M9).
- ADR-0005: Einzelspieler-Fokus und KI-gegen-KI-Kriege als Hintergrundsimulation mit Meldungen/Chronik.
- Vision, Roadmap, Siedlungs- und Kriegs-Design angepasst; Gallier/Germanen als Barbaren-Varianten benannt.

## 2026-12-20 – M0: Projektfundament
- Doku-System: AGENTS.md (Einstieg für alle Modelle), STATUS, UEBERGABE, VISION, MACHBARKEIT, MODPACK,
  ARCHITEKTUR, ROADMAP, System-Designs, ADR-0001 bis ADR-0004.
- Entscheidung: Minecraft 1.21.1, NeoForge 21.1.x, Java 21; Kern-Mods MineColonies, Villager Recruits,
  Epic Knights + Antique Legacy.
- Gradle-Build mit ModDevGradle; MineColonies/Structurize (LDTTeam-Maven) und Recruits (Modrinth-Maven) als compileOnly.
- Kultur-Definitionen (JSON + Codec + Reload-Listener): Römer, Griechen, Gallier, Germanen.
- TerrainFitter-Prototyp (Bodenhöhe, Fundament/Podium, Smoothstep-Böschung) mit 6 Unit-Tests.
- MineColonies-Brücke: Abo auf `BuildingConstructionModEvent`. Recruits-Brücke als Gerüst.
