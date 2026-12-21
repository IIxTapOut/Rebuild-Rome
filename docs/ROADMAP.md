# Roadmap

Jeder Meilenstein endet mit einem **spielbaren Stand** und einer Spieltest-Checkliste in STATUS.md.
Reihenfolge bewusst so gewählt, dass die riskanten Kernsysteme (Terrain, Siedlungen) früh geprüft werden.

| M | Titel | Inhalt | Ergebnis |
|---|---|---|---|
| **M0** | Fundament | Repo-Struktur, Doku-System, Gradle-Build mit MineColonies/Recruits als Abhängigkeit, Kultur-JSON + Loader, TerrainFitter-Prototyp mit Tests, Paket-Grundstock | ✅ |
| **M1** | Technik-Spikes | ✅ GameTest-Server mit allen Kern-Mods; KI-Fraktionen in Recruits, Terrain in der Welt, Blueprints aus Code platzieren, Bild-Renderer | Gewissheit über die Integrationspunkte |
| **M2** ✅ | Terrain in der Welt | TerrainApplier + PlacementQueue; Spieler-Stadt: Böschungs-Pass nach jedem MineColonies-Bau; GameTest „Hang“ | Spieler-Gebäude sehen natürlich aus |
| **M3** ✅ | Erste Fremdkultur | Griechen: Standortwahl, Masterplan, Kern bei Worldgen, Recruits-Fraktion, Soldaten mit Antique-Legacy-Ausrüstung | Griechische Dörfer in der Welt |
| **M4** 🟡 | Stadtstufen & Armee-Brücke (Teil 1 ✅: Stufen, Denar, Anwerbung; Soldatenkonzept: `docs/systeme/militaer.md`) | Vicus→Caput Imperii, Anwerbung aus Kaserne, Kosten aus Lager, Armee-Limits, Denar | Aufbau hat spürbare Belohnungen |
| **M5** 🟡 | Wachstum & Roma-Stil (Teil 1 ✅ Wachstum) | Siedlungs-Simulation + Wachstum; erster eigener römischer Stil (Kerngebäude) | Welt verändert sich über Zeit |
| **M6** 🟡 | Diplomatie, Handel, Krieg | Ruf, Verträge, Händler/Karawanen, KI-Kriegsentscheidungen, Eroberung → Provinz, **Hintergrund-Kriege KI gegen KI** mit Meldungen (ADR-0005) | Kompletter Kern-Loop |
| **M7** 🟡 | Barbaren & Loot | Barbaren (gallische + germanische Variante), KI-Römer; Anführer, einzigartiger Loot | Alle drei Kulturen in der Welt |
| **M10** 🟡 | Prachtbauten & Boni (Reihenfolge nach Finn 21.12.): 1 ✅ Mods ins Paket (Better Combat, Small Ships, Supplementaries, Via Romana, JourneyMap, Chunky) · 2 ✅ römisches Mauerset + Stadttor · 3 ✅ Triumphbogen · 4 ✅ Aquädukt · 5 ✅ Brücke · 6 ✅ Markthalle · 7 ✅ Villa rustica · 8 ✅ Limes-Wachturm + Legionslager · 9 ✅ Theater · 10 ✅ Amphitheater · 11 ✅ Circus · 12 ✅ Pantheon · 13 ✅ Leuchtturm + Hafen (mit Small Ships) · 14 ✅ Boni-System (Prachtbauten → Vorteile) · 15 Features aus IDEEN.md (Ämter, Römerstraßen/Via Romana, Aquila, Karawanen, Aufträge, Banditen, Überfälle, Karte, Chronik-Buch, Triumphzug, Feldlager). Jedes Gebäude: Generator → Galerie im echten Client → nachbessern bis MineColonies-Niveau → Structurize-Paket „Roma“. |
| **M8** | Feinschliff „ein Paket“ | Imperium-Bildschirm mit Chronik, Quests/Leitfaden, Rezeptabgleich, Balancing, Performance | Fühlt sich wie ein Spiel an |
| M9 | (optional) Mythologie | Mythische Gegner, Tempel-Segen | Extra |
