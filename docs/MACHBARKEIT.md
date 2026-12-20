# Machbarkeitsanalyse (20.12.2026)

## Gesamturteil
**Machbar.** Etwa 60 % der Grundfunktionen existieren bereits in gepflegten Mods für NeoForge 1.21.1.
Unser eigener Mod ist der **Klebstoff und das Gehirn**: Er verbindet Stadt (MineColonies) mit Armee und
Diplomatie (Recruits), erzeugt die fremden Siedlungen samt Wachstum und sorgt für natürliches Terrain.
Genau diese eigenen Teile sind die anspruchsvollsten – und gleichzeitig die, die das Paket einzigartig machen.

## Abgleich Wunsch ↔ vorhandene Basis
| Wunsch | Abgedeckt durch | Eigenanteil | Aufwand | Risiko |
|---|---|---|---|---|
| Römischer Baustil in der eigenen Stadt | MineColonies + Byzantine/Stylecolonies; später eigener „Roma“-Stil | Stilpaket bauen (Blueprints, viel Bauarbeit, kaum Code) | mittel | niedrig |
| NPCs bauen, sammeln Ressourcen | MineColonies (Bauarbeiter, Holzfäller, Minenarbeiter, Bauern, Lager …) | nichts | – | niedrig |
| NPCs kämpfen | MineColonies-Wachen (Verteidigung) + Recruits (Feldarmee) | Brücke: Rekrutierung aus der Kaserne, Bezahlung aus dem Stadtlager | mittel | mittel |
| Dorf → Stadt → Großstadt → Imperium | MineColonies-Gebäudestufen | Eigenes Stufensystem + Provinzen + Freischaltungen | mittel | niedrig |
| Römische/griechische Waffen & Rüstung | Epic Knights + Antique Legacy | Loadouts je Kultur/Einheit (JSON) | klein | niedrig |
| Fremde Dörfer/Städte in eigenem Stil | Blueprints vorhanden (Ancient Athens, Gaulish …); **kein** Mod erzeugt kulturspezifische, wachsende KI-Städte passend zu unserem Stack | **Siedlungsgenerator + Simulation (Herzstück)** | groß | hoch |
| Handel mit fremden Siedlungen | Recruits: Embargo/Verträge; MineColonies: Lager | Handelssystem (Händler, Karawanen, Preise, Ruf) | mittel | mittel |
| Krieg gegen Siedlungen | Recruits: Diplomatie-Status, Claims, Belagerung; Siegeworks | KI-Kriegsführung der Fraktionen, Kriegsziele, Eroberung → Provinz | groß | mittel |
| Natürlich eingefügte Gebäude | Vanilla-„terrain_adaptation“ & StructBlend nur für Worldgen | **Eigener TerrainFitter** für Worldgen *und* nachträgliches Bauen (KI-Wachstum + Spieler-Gebäude) | groß | hoch |
| Individueller Loot, Gegner | Lootr, Vanilla-Loot-Tables | Kultur-Loot, Anführer/Elite-Gegner, einzigartige Gegenstände | mittel | niedrig |
| Mythologie (optional) | Greek Fantasy Port, Mythika | Thematisch einbinden (Spawns, Tempel-Ruinen) | klein | niedrig |
| Fühlt sich wie EIN Paket an | – | Einheitliche Währung (Denar), ein „Imperium“-Bildschirm, angepasste Rezepte, Quests | mittel | mittel |

## Technische Prüfungen, die schon gemacht wurden
- **MineColonies-API** (Jar 1.1.1448 analysiert): Es gibt einen Event-Bus mit u. a.
  `BuildingConstructionModEvent`, `BuildingAddedModEvent`, `ColonyCreatedModEvent`, `CitizenAddedModEvent`.
  → Wir können nach jedem fertigen Bau einen Terrain-Durchgang starten und Stadtstufen live berechnen.
  Raider-Typen sind über `RaiderType` / `AbstractEntityMinecoloniesRaider` erreichbar.
- **Recruits** (Jar 1.15.2 analysiert): Server-seitige Manager vorhanden –
  `RecruitsFactionManager`, `RecruitsDiplomacyManager`, `RecruitsTreatyManager`, `RecruitsClaimManager`,
  `RecruitsHireTradesRegistry`, plus Events `FactionEvent`, `DiplomacyEvent`, `ClaimEvent`.
  → KI-Fraktionen anlegen, Diplomatie-Status setzen und eigene Anwerbe-Angebote registrieren ist
  grundsätzlich möglich. **Zu verifizieren in M1:** ob Fraktionen ohne echten Spieler als Anführer
  stabil funktionieren.
- **Build-Erreichbarkeit:** MineColonies & Abhängigkeiten über LDTTeam-Maven, Recruits über
  Modrinth-Maven, NeoForge über NeoForged-Maven – alle aus der Build-Umgebung erreichbar.

## Die drei großen Risiken und wie wir sie entschärfen
### R1 – Natürliches Terrain bei nachträglichem Bauen (hoch)
Vanilla kann Terrain nur *während der Weltgenerierung* an Strukturen anpassen. Für Gebäude, die später
entstehen (KI-Wachstum, Spieler-Stadt), gibt es nichts Fertiges.
**Entschärfung:** eigener `TerrainFitter` als reine, testbare Logik (Höhenkarte rein → Plan raus):
Bodenhöhe mit minimalem Erdaushub wählen, Fundament/Podium unter dem Gebäude (römische Stützmauern
sind historisch korrekt!), weiche Böschungen (Smoothstep) mit max. 1 Block Höhenunterschied pro Schritt,
biomgerechte Oberflächenblöcke, schwebende Blätter/Überhänge entfernen. Prototyp mit Tests schon in M1.
Plus **Bauplatz-Bewertung**: zu steile Plätze werden gar nicht erst gewählt.

### R2 – Wachsende KI-Städte, die organisch aussehen (hoch)
**Entschärfung:** „Masterplan bei Gründung“. Beim Entstehen einer Siedlung wird der komplette
Stadtplan (Straßennetz, Parzellen, Mauerverlauf) passend zum Gelände berechnet und gespeichert, aber
nur der Kern gebaut. Wachstum füllt später nur noch reservierte Parzellen. So gibt es keine Kollisionen,
keine Gebäude mitten auf Straßen und die Stadt sieht in jeder Stufe geplant aus.
Simulation läuft abstrakt (Zahlenwerte pro Tag); Bauen passiert erst, wenn Chunks geladen sind.

### R3 – Zwei NPC-Systeme (MineColonies-Bürger vs. Recruits-Soldaten) (mittel)
**Entschärfung:** klare Rollenteilung (ADR-0003): MineColonies = Wirtschaft & Stadtverteidigung,
Recruits = Feldarmee & Diplomatie. Brücke: Soldaten werden in der Kaserne angeworben und aus dem
Stadtlager bezahlt/ausgerüstet; eine Kolonie ist automatisch eine Recruits-Fraktion. Der Spieler sieht
ein Reich, nicht zwei Mods.

## Weitere Risiken
| Risiko | Gegenmaßnahme |
|---|---|
| Performance (viele NPCs + Simulation) | Abstrakte Simulation außerhalb geladener Chunks; Soldaten-Obergrenzen je Stadtstufe; Bauen über Tick-Warteschlange |
| Updates der Fremd-Mods brechen die Brücke | Versionen gepinnt; Zugriffe nur in `integration/`; Integrationstests per Spieltest-Checkliste |
| Recruits ist ARR | Nur Abhängigkeit, keine Code-Übernahme; privates Projekt |
| Blueprints fremder Stilpakete enthalten MineColonies-Hüttenblöcke | Beim Platzieren für KI-Siedlungen werden Hüttenblöcke durch Deko ersetzt (Processor), sonst entstünden ungewollte Kolonien |
| Umfang wächst ins Unendliche | Strikte Meilensteine (ROADMAP.md); jedes Meilenstein-Ende = spielbarer Stand |

## Fazit
- **Sofort umsetzbar:** Paket-Grundstock (Version, Kern-Mods, Römer-Ausrüstung, Byzantine-Stil, Armee).
- **Mittelfristig:** Brücke Stadt ↔ Armee ↔ Diplomatie, Stadtstufen, Handel.
- **Herzstück mit Forschungsanteil:** Siedlungsgenerator + TerrainFitter. Deshalb kommen diese früh
  (M1/M2) als Prototyp, damit wir schnell sehen, ob die Optik stimmt.
