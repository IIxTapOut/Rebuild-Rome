# Stadtplaner für die eigene Stadt (Konzept, noch nicht gebaut)

Finn (23.12. 00:20): „Ja, bau das gerne, der muss aber extrem gut funktionieren, das Gelände muss sinnvoll geebnet werden, Straßen und Gebäude natürlich
in die Welt gesetzt werden, genauso wie Mauern, das muss sehr gute Logik sein.“ Heute setzt er in seiner Kolonie jedes Gebäude selbst mit dem
Bauwerkzeug. Der Planer soll ihm die Stadt vorschlagen und das Gelände, die Straßen und die Mauer ordentlich hinbekommen. Gebaut wird weiter von den
Baumeistern der Kolonie.

## So soll es sich spielen
1. **Groma** (römisches Vermessungsgerät) aufstellen, wo das Forum hin soll. Die Mod vermisst die Umgebung im Hintergrund.
2. **Stadtplan-Karte** (eigener Bildschirm): Gelände, Straßen, Viertel, Parzellen, Mauerverlauf. Parzelle anklicken → Gebäude wählen, tauschen, sperren;
   Forum verschieben, Größe wählen, „neu vorschlagen“. In der Welt sieht man Umrisse der Parzellen.
3. **Annehmen** in Abschnitten: Gelände und Straßen entstehen sichtbar nach und nach, Gebäude gehen als Aufträge an die Baumeister, in sinnvoller
   Reihenfolge (Baumeister, Wohnhäuser, Lager, Bauernhof, …). Die Stadtmauer kommt, wenn der Ring dahinter steht.
4. Mit jeder Stadtstufe öffnet sich der nächste Ring. Nichts davon ist Pflicht: Er kann jederzeit selbst bauen, der Plan passt sich an.

## Anforderungen an die Logik
**Gelände:** Keine Platte in die Landschaft schneiden.
- Jede Insula (Häuserblock) bekommt eine eigene Höhe; Nachbarn unterscheiden sich um höchstens so viel, wie Straße oder Treppe dazwischen schafft.
- Höhen gemeinsam optimieren (wenig Erdbewegung, Abtrag und Auftrag ausgeglichen), nicht Haus für Haus. Steile Hänge werden Terrassen mit Stützmauern
  (`TerraceRules`), zu steile Stellen bleiben frei oder werden Garten. Übergänge zum Umland als sanfte Böschung (`TerrainFitter`).
- Nichts schwebt, keine senkrechten Schnitte, kein ausgelaufenes Wasser, keine halben Bäume. Flüsse und Küsten bleiben, Hafen und Brücke nutzen sie.

**Straßen:** Cardo und Decumanus vom Forum aus, Nebenstraßen als Raster, das sich an Gelände und Wasser anpasst (Blockgrößen je nach Gebäude, das hinein
soll). Jede Straße begehbar (höchstens 1 Block je Schritt, Stufen an steilen Stücken), keine Sackgassen, Anschluss an die Überlandstraßen (`road/`).

**Gebäude:** Eingang immer zur Straße, Fluchten und Abstände stimmen. Lage nach Sinn: Tempel, Basilika und Markt ans Forum, Thermen und Theater nahe,
Handwerk zum Rand, Rohstoffbetriebe und Circus vor die Mauer, Marmor- und Steinbruch an einen Hang, Hafen ans Wasser. Parzelle so groß wie die größte
Ausbaustufe.

**Mauer:** geschlossener Ring aus den vorhandenen Teilen (`walls/`), folgt dem Gelände (Höhensprünge an Türmen, nie mitten in einer Kurtine), Tore genau
dort, wo Straßen hinausführen, Türme in regelmäßigem Abstand und an Ecken. Verlauf bevorzugt Höhenrücken und Ufer.

**Bestand:** Was in der Kolonie oder von Hand gebaut ist, wird erkannt und nie abgerissen oder verschüttet. Der Plan baut darum herum und nutzt
vorhandene Wege.

## Was es schon gibt
- `settlement/plan/GridPlanner` (Raster der Griechen: Platz, Haupt- und Nebenstraßen, Parzellen, Eingänge), `MainStreets`, `TerraceRules`, `Rect`,
  `SettlementPlan` – reine Logik mit Tests. Kennt nur eine feste Blockgröße und runde Städte.
- `terrain/` (Sampler, Fitter, Applier), `SettlementBuilder` (Höhenprofil der Straßen, Böschungen, Terrassenmauern, Aufräumen von Bäumen),
  `PlacementQueue` (verteilt Arbeit auf Ticks), `road/` (Netz, Brücken).
- `MineColoniesIntegration.addBuildingForTest` setzt einen Hüttenblock auf demselben Weg wie das Bauwerkzeug (Paket, Bauplan, Drehung, `setPlacedBy`);
  `orderUpgrade` legt Dekorationsaufträge an (`WorkOrderDecoration.create`). Neubau geht genauso mit `WorkOrderType.BUILD`, für Hütten gibt es
  `WorkOrderBuilding.create(type, building)`. Zu prüfen: Kosten des Hüttenblocks, Koloniegrenze, Höchstzahlen, Forschung, Stufe des Baumeisters.

## Vorgehen
1. Planer als reine Logik (`city/plan/`): Eignungskarte → Forum und Achsen → Insulae → gemeinsame Höhen → Parzellen → Mauer. Unit-Tests.
2. **Messen, bevor es schön aussieht:** Prüfstand mit vielen Geländen (künstliche und echte Höhenkarten aus der Weltgenerierung, siehe
   `WorldgenPreviewTests`). Kennzahlen: jeder Eingang zu Fuß vom Forum erreichbar, Mauer geschlossen, Erdbewegung je Parzelle, Anteil genutzter Fläche,
   keine Stufe über 1 auf Straßen, keine Parzelle über Wasser. Dazu Karten als Bilder und ansehen.
3. Ausführung in der Welt (Gelände, Straßen, Mauer), GameTests auf Ebene, Hügel, Küste; Bilder im Client.
4. Aufträge an die Baumeister, in einer echten Test-Kolonie bis zum fertigen Haus.
5. Groma und Karte, Umrisse in der Welt, Texte.
6. Bestand erkennen, Wachstum mit der Stadtstufe.
