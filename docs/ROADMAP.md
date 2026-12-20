# Roadmap

Jeder Meilenstein endet mit einem **spielbaren Stand** und einer Spieltest-Checkliste in STATUS.md.
Reihenfolge bewusst so gewählt, dass die riskanten Kernsysteme (Terrain, Siedlungen) früh geprüft werden.

| M | Titel | Inhalt | Ergebnis |
|---|---|---|---|
| **M0** | Fundament | Repo-Struktur, Doku-System, Gradle-Build mit MineColonies/Recruits als Abhängigkeit, Kultur-JSON + Loader, TerrainFitter-Prototyp mit Tests, Paket-Grundstock | ✅ Build grün, Paket startet *(Spieltest offen)* |
| **M1** | Technik-Spikes | Testclient mit allen Kern-Mods; prüfen: KI-Fraktion in Recruits ohne Spieler-Anführer, MineColonies-Bau-Event, Structurize-Blueprint aus Code platzieren | Gewissheit über die 3 Integrationspunkte |
| **M2** | Terrain in der Welt | TerrainApplier + PlacementQueue; Spieler-Stadt: Böschungs-Pass nach jedem MineColonies-Bau; GameTest „Hang“ | Spieler-Gebäude sehen natürlich aus |
| **M3** | Erste Fremdkultur | Griechen: Standortwahl, Masterplan, Kern bei Worldgen, Recruits-Fraktion, Soldaten mit Antique-Legacy-Ausrüstung | Griechische Dörfer in der Welt |
| **M4** | Stadtstufen & Armee-Brücke | Vicus→Caput Imperii, Anwerbung aus Kaserne, Kosten aus Lager, Armee-Limits, Denar | Aufbau hat spürbare Belohnungen |
| **M5** | Wachstum & Roma-Stil | Siedlungs-Simulation + Wachstum; erster eigener römischer Stil (Kerngebäude) | Welt verändert sich über Zeit |
| **M6** | Diplomatie, Handel, Krieg | Ruf, Verträge, Händler/Karawanen, KI-Kriegsentscheidungen, Eroberung → Provinz | Kompletter Kern-Loop |
| **M7** | Weitere Kulturen & Loot | Gallier, Germanen; Anführer, einzigartiger Loot; optional Mythologie | Abwechslungsreiche Welt |
| **M8** | Feinschliff „ein Paket“ | Imperium-Bildschirm, Quests/Leitfaden, Rezeptabgleich, Balancing, Performance | Fühlt sich wie ein Spiel an |
