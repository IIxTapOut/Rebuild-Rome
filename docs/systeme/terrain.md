# System: Terrain-Integration (TerrainFitter)

**Ziel:** Jedes Gebäude – egal ob bei der Weltgenerierung, durch KI-Wachstum oder durch MineColonies-Bauarbeiter
entstanden – sieht aus, als hätte es schon immer dort gestanden.

## Verbotene Ergebnisse
- Luft unter Gebäuden / schwebende Ecken
- senkrechte Abbruchkanten in Hügeln („abgeschnittene Berge“)
- künstliche Erdplattformen mit geraden Kanten
- halbe Bäume, schwebende Blätter, Wasser, das in Baugruben läuft

## Ablauf
1. **Bauplatz bewerten (`SiteScorer`)** – Höhenkarte des Fußabdrucks + Rand. Kennzahlen: Höhenspanne,
   Erdbewegung in Blöcken, Wasseranteil. Über Grenzwert → Platz verwerfen (KI) bzw. Warnung (Spieler).
2. **Bodenhöhe wählen** – Höhe mit minimaler Summe aus Aufschüttung + Abtrag (gewichtet, Abtrag teurer,
   weil Abtrag sichtbarer ist). In der Praxis nahe dem Median.
3. **Fundament unter dem Gebäude** – Lücken bis zum Gelände füllen. Bis `maxFill` mit Erde/Stein,
   darüber mit **kulturtypischem Podium** (Römer: Opus-Quadratum-Stützmauer/Stylobat, Griechen: Stufen-Krepis,
   Gallier: Holzpfähle/Erdwall). Historisch passend und sieht gewollt aus.
4. **Abtrag über dem Boden** – im Fußabdruck freiräumen.
5. **Übergangszone (Böschung)** – um den Fußabdruck herum Breite `w` = f(Höhenunterschied), Zielhöhe per
   Smoothstep von Bodenhöhe zurück zur Original-Höhe; Steigung max. 1 Block pro Schritt (Spieler kann laufen).
   Aufschüttung mit biomgerechter Schichtung (Gras→Erde→Stein, Sand→Sandstein …), Abtrag legt die
   natürliche Schichtung frei statt Wände zu erzeugen.
6. **Aufräumen** – schwebende Blätter/Pflanzen, verwaiste Baumteile, ungestützte Überhänge entfernen;
   Wasserränder abdichten.

## Umsetzung
- `terrain/HeightGrid` – reines Höhenraster (keine Weltabhängigkeit).
- `terrain/TerrainFitter` – berechnet einen `TerrainPlan` (Zielhöhe pro Spalte + Art: Fundament/Böschung/
  unverändert). **Reine Logik, Unit-getestet.** Bereits als Prototyp im Repo.
- `terrain/TerrainApplier` (M2) – wendet den Plan in der Welt an, über `PlacementQueue` auf Ticks verteilt.
- Worldgen-Siedlungen: zusätzlich Vanilla-`terrain_adaptation: beard_thin` für den Kern; StructBlend im Paket
  als zweite Absicherung.
- Spieler-Stadt: ✅ Hook auf `BuildingConstructionModEvent` (MineColonies, feuert bei jedem Bau *und* Upgrade) →
  `BuildingTerrainPass`: Gebäude bleibt unangetastet, nur natürliches Gelände drumherum wird an die Bodenhöhe
  (Hüttenblock-Y − 1) angeglichen; Straßen/andere Gebäude (nicht-natürliche Oberflächen) sind geschützt.
  Optional später: Landschaftsgärtner-Beruf, der die Erdarbeiten sichtbar ausführt.

## Grenzwerte (Startwerte, in Config)
| Wert | Start |
|---|---|
| maxFill (normale Aufschüttung) | 3 |
| maxCut (Abtrag) | 6 |
| Böschungsbreite min/max | 2 / 12 |
| max. Steigung in Böschung | 1 Block/Schritt |
| Bauplatz verwerfen ab Höhenspanne | 10 |
