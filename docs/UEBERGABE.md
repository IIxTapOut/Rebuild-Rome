# Übergabe

**Stand:** 2026-12-22 (abends) · zuletzt bearbeitet von: Claude (Opus 5.6) · Version 0.6.0+

## Zuletzt erledigt
- **22.12. abends – Finns Liste von 19:48–19:54**, Reihenfolge: ✅ Fähigkeiten erweitert (`docs/systeme/faehigkeiten.md`) → ✅ Leibwächter +
  eigenes Pferd (`gefolge.md`) → ✅ Veteranen (`veteranen.md`) → ✅ eigener Marmor (`prachtbauten.md`) → Übungsplatz (21:55: ja, die anderen
  Vorschläge von 21:50 eher nicht) → Hilfstruppen → Gladiatorenkämpfe. Balance der Soldaten bleibt, wie sie ist (Römer am stärksten).
  Tempo (20:27–20:31): nichts soll ein Grind sein, siehe `balance.md` Abschnitt Tempo; gilt auch für alles Neue. Einstellungsmenü ist da.
  Berühmte Gegner nur als Idee (`IDEEN.md`), nicht bauen. Nach jedem fertigen Feature bekommt Finn eine kurze Zusammenfassung.
- **22.12. nachmittags – eigene Bauten der Germanen** (`tools/roma/peoples_germania.py`), Terrassenmauern bei den Griechen, Leuchter in
  allen Völkerbauten repariert, Einheitenübersicht `docs/systeme/einheiten.md`. Bilder an Finn: `Germanen-Bauten.jpg` → Feedback _offen_.
- **22.12. vormittags – Finns neue Wünsche** (Römerbauten, Balance, Fähigkeiten, Münzschmiede, sichere Dörfer), siehe unten.
- **22.12. morgens – Gesamt-Balance** (Punkt 5 der Liste), `docs/systeme/balance.md`. KI-Welt gemessen, Spielerseite gerechnet.
- **22.12. morgens – KI-Feldzüge** (Punkt 4 der Liste) fertig, `docs/systeme/feldzug.md`. Bild an Finn: `KI-Feldzuege.png`.
- **22.12. nachts – Reiter-KI** (Punkt 3 der Liste) fertig, `docs/systeme/reiterei.md`. Bild an Finn: `Reiter-KI.png`.
- **22.12. nachts – Bauten der neuen Völker** (Punkt 2 der Liste) fertig, `docs/systeme/siedlungen.md` (Abschnitt „Bauten
  der drei neuen Völker“). Bild an Finn: `Neue-Voelker-Bauten.png` → Feedback _offen_.
- **22.12. nachts – Taktiken** (Punkt 1 der Liste) fertig, dazu bemalte Schilde. `docs/systeme/taktiken.md`.
- **22.12. nachts – Straßen/Tore** (Finn 23:35 „ob unsere Wege zu den Dörfern funktionieren und ob in den Stadtmauern
  auch Tore entstehen“): beides war kaputt und ist repariert, siehe `docs/systeme/siedlungen.md` (Abschnitt Tore) und
  `strassen.md`.
- **21.12. nachts – drei neue Völker** (Thraker/Daker, Skythen, Illyrer) mit eigenen Bauplänen (`tools/roma/peoples.py`,
  danach `python3 tools/roma/peoples.py`), Einheiten, Biomen, Ringmauern. Im Client geprüft (Autotest
  `-Pscene=settlement -Pculture=thracian|scythian|illyrian -Ptier=3`).

## Für die nächste Session (Finn 23:07: „Session mit Opus 5.5 mit extra hohem Aufwand“)
Finn möchte die aufwendigen Dinge in einer eigenen Sitzung mit hohem Aufwand machen. **Reihenfolge von Finn bestätigt
(21.12. 23:32, Belagerungen ans Ende):**
1. ✅ **Taktiken** Testudo/Schildwall/Phalanx – Formation halten (eng, Ausrichtung), Schilde hoch/vorn, Steuerung im
   Legion-Menü (ggf. Tasten), KI nutzt sie selbst; Recruits-FormationUtils nur als Basis. In echter Schlacht testen
   (`-Pscene=battle`).
2. ✅ **Gebäude der neuen Völker** (thracia/scythia/illyria, `tools/roma/peoples_*.py`) auf MineColonies-Niveau: mehr
   Details, Innenräume, Gärten, Ausbaustufen 1–5 (Pool-Einträge `leveled`), je ein Prachtbau.
3. ✅ **Reiter-KI**: Reiterbogenschützen umkreisen/weichen aus, Lanzenangriff mit Rückzug, Pferde nicht stehen lassen,
   Better-Combat-Animationen beritten.
4. ✅ **KI-Feldzüge**: echte Armeen marschieren über die Straßen, schlagen Feldlager auf.
5. ✅ **Gesamt-Balance** über viele Spieltage (Wirtschaft, Denare, Tribut, Stadtstufen, Armeegrößen, Ausrüstung).
6. ✅ Kleinkram: Schabrackenfarbe auf Pferderüstung, Roma-Wohnhäuser mit Stadtstufe ausbauen (`/domus`), eigene
   Gallier-Baupläne (`tools/roma/peoples_gallia.py`).
7. **Belagerungen** – von Finn am 22.12. 08:37 **zurückgestellt**: Rammbock/Leitern (evtl. Siegeworks), Mauern/Tore
   beschädigbar, Verteidiger auf Mauern.

**Wünsche von Finn vom 22.12. (08:37–10:24), alle umgesetzt, Rückmeldung nach dem Probespiel offen:**
1. ✅ **Römische Gebäude** (`tools/roma/urbs.py`, `civic.py`, `ornament.py`). Begehbarkeit prüft `check_ways.py`.
2. ✅ **Truppen-Balance**: Spieler gegen Soldaten, Völker gegeneinander, Formationsboni (`docs/systeme/balance.md`).
3. ✅ **Fähigkeiten** (`docs/systeme/faehigkeiten.md`).
4. ✅ **Wirtschaft**: Münzschmiede. Bergwerk und Holzfäller mit Nachpflanzen hat MineColonies schon.
5. ✅ **Dörfer**: Wachen gegen Monster und Creeper, Reparaturen.
6. ✅ **Spawnschutz** im Ort, ab 5 Blöcken vor der Mauer frei.

**Ideen und offene Punkte:**
- Mauern, die von Hand oder vor dem 22.12. gebaut wurden, kennt der Spawnschutz nicht (dort gilt die Hülle um die Gebäude).
- Ein Baumeister, der die neuen Bauten in einer laufenden Kolonie fertigstellt, ist noch nicht getestet.
- Griechen nutzen weiter „Ancient Athens“ (Finn 22.12. 14:28: Häuser behalten, nur die Hangwände verkleiden – erledigt).
- Danach: Belagerungen (zurückgestellt).

- **21.12. spät – Militär Teil 2:** Loot-Verteilung, mildes Konter-System, Elite-Fähigkeiten + Pilum, Reiter sitzen
  sofort auf (`Garrison.mount`), Kriegspferde 36 HP, Autotest `-Pscene=battle`. Finn hat **alle drei neuen Völker**
  gewählt (Thraker/Daker, Skythen, Illyrer) – nächste Aufgabe, siehe `docs/systeme/militaer.md`.
- **21.12. nachmittags (Finn: „mach weiter, wie du meinst“):** Nachbesserungen (Ansehen → Stadtstufen, Pilaster an
  Schrägfassaden, Gras-Erhalt per `blocksubstitution`, Supplementaries-Deko in alten Bauten, Small-Ships-Fehler geprüft
  = harmlos). Features: **JourneyMap-Wegpunkte** (`map/`, `integration/journeymap/`), **Chronik-Buch**
  (`chronicle/`), **Ämter/Titel** (`empire/OfficeService`, Stadtstufen-JSON `office`/`office_bonuses`),
  **Räuberlager** (`bandits/`), **Überfälle + KI-Eroberungen** (`military/raid/`), **Karawanen** (`trade/caravan/`,
  abstrakt unterwegs, echt erst in Spielernähe) und **Aufträge** (`quest/`). Bilder an Finn: JourneyMap-Wegpunkte,
  Chronik-Buch, Raeuberlager, Karawane, Roemerstrasse.
- **21.12. abends:** Römerstraßen (`road/`): KI-Netz + Spieler-Straßen, Planung im Hintergrund (Noise-Router-Schätzhöhen),
  Legen in 32er-Abschnitten mit echten Höhen. Tipp: `-ProadDebug` loggt jeden gelegten Abschnitt.
  Danach auf Finns Wunsch: Serpentinen, Laternen, große Wegweiser-Tafeln (Text-Display), Baumkronen weg.
- **M10 Schritte 3–14 (0.6.0):** Alle von Finn gewählten Prachtbauten im Roma-Paket, jeweils im echten Client geprüft
  und nachgebessert: Triumphbogen, Aquädukt (+ Wasserschloss), Brücke (+ Rampe), Markthalle, Villa rustica,
  Limes-Turm, Palisade, Kastell, Theater, Amphitheater, Circus, Pantheon, Leuchtturm, Kaimauer, Hafenspeicher, Kran.
  Bilder an Finn: Triumphbogen, Aquaedukt, Bruecke, Markthalle, Villa-Rustica, Kastell-und-Limes, Theater,
  Amphitheater, Circus, Pantheon, Leuchtturm-und-Hafen. **Vorteile-System** (`monument/`, Doku
  `docs/systeme/prachtbauten.md`): fertige Roma-Bauten erkannt über Bauaufträge + Blockzählung, Vorteile auf Legion,
  Werbegeld, Händlerpreise, Rationen, Ruf, Ansehen. Paket `build/pack/RebuildRome-0.6.0.mrpack` mit allen neuen Mods.
- **M10 Prachtbauten – Schritt 1+2:** Wunsch-Mods im Paket (siehe CHANGELOG). **Römisches Mauerset** im Roma-Paket
  (`tools/roma/walls.py`): `walls/murus` (8 lang, Mauerachse = Anker, Arkaden innen, Zinnen außen), `murus_scalae`
  (Treppe innen), `turris` (11×11, Wehrgang läuft durch, Wachstube, flaches Ziegeldach), `turris_angularis` (Mauern von
  W und N), `porta` (Porta-Appia-Vorbild: halbrunde Türme, 5 breiter Torbogen, Fallgitter, Galerie, Weihetafel).
  Alle Teile haben dieselbe Mauerachse: in einer Reihe auf gleicher Höhe gesetzt schließen sie nahtlos an. Vorschau aller
  Teile zusammen: `rebuildrome/dev/walls_preview` (nur für die Galerie). Bild an Finn: `Roemische-Stadtmauer.png`.
  Supplementaries-Blöcke darin: Steinfliesen, Wandleuchter, Säcke, Urne.
- Client-Autotest: Galerie wartet auf geladene Chunks, Abstand nach Bauplangröße, „preview“-Baupläne auch von innen.
- **M7 Teil 1 (0.5.0):** Gallier = MineColonies-Stil `caledonia`, Germanen = `nordic`. Neuer `OrganicPlanner`: Dorfplatz
  (15×15 bzw. 13×13), vier gerade Hauptwege N/O/S/W (damit Tore/Wachen wie bei Rasterstädten funktionieren), Häuser in
  Ringen mit Tür zur Mitte + Trampelpfad, Germanen mit mehr Abstand (Gehöfte). Gallier: Palisade aus Fichtenstämmen
  mit Toren an den Hauptwegen. Dorfplatz wird im SettlementState gespeichert. Garnison-Reiterrunden beginnen am
  Platzrand (vorher standen Reiter auf dem Laternenmast in der Mitte).
- **M6 Teil 1 (0.4.0):** Ruf −100…100 je Fraktionspaar, Status Krieg/feindselig/neutral/Handel/Bündnis, gekoppelt an
  Recruits (Krieg = ENEMY, Bündnis = ALLY). Eigene Spieler-Fraktion „Imperium <Name>“ (oder vorhandene Recruits-Fraktion).
  Aktionen im Reiter „Reiche“: Geschenk (10 D, +8, 3/Tag), Handelsvertrag (≥25), Bündnis (≥60), Krieg (−60, gleiche Kultur
  −15), Frieden anbieten (≥−40) / kaufen (20 D × Stufe). Händler (NoAI-Wanderhändler) auf jeder Agora, Waren aus
  `market_sell`/`market_buy` der Kultur, Preise nach Status, Handel +1 Ruf (max 10/Tag). Eroberung: Krieg + Garnison tot
  + Spieler auf der Agora → Provinz (Garnison neu, in Spielerfraktion), Tribut 3 D × Stufe pro Tag. KI-Kriege täglich
  (WarRules), Plünderung, Frieden; feindselige KI erklärt dem Spieler Krieg. Chronik in Reiter + Chat.
- Ideen-Sammlung für Bauwerke/Features/Mods: `docs/IDEEN.md` (Finn wählt aus).
- M4 Teil 1: Stadtstufen (JSON-Leiter, Auswertung alle 10 s, Aufstiegs-Titel), Denar, Rekrutierungstafel + Menü
  (Rom-Optik, Einheiten mit Helm/Waffe, Kosten grün/rot, gesperrte Knöpfe nennen die Bedingung), Bezahlung aus dem
  MineColonies-Lager + Inventar, Recruits-`hire()` macht den Soldaten zum eigenen, Armeelimit je Stufe. Version 0.2.0.
- M0: Recherche, ADRs, Doku, Gradle-Gerüst, Kulturen, TerrainFitter.
- Probespiel-Vorbereitung: Client-Autotest mit echten Screenshots (fand Erdwand an der Agora und schwebendes Laub → behoben:
  Stützmauern, Landmarken auf Agora-Höhe, Laub-Aufräumen), Vanilla-Dörfer aus, `.mrpack`-Builder, Anleitung.
- M3 (Teil 2): Persistenz, Gründung mit Name/Fraktion/Garnison (Antique-Legacy-Ausrüstung), Laufzeit-Weltgenerierung
  mit Biom-Kulturwahl, Debug-Befehl, Nature's Spirit + Tectonic (Profil) integriert, Weltgen-Vorschau.
- M3 (Teil 1): Bauplan-Pools, GridPlanner (Agora, Straßenraster, Parzellen, Füller), SettlementBuilder; komplettes
  griechisches Dorf auf Hügeln gebaut und gerendert.
- M2: PlacementQueue, schrittweises Platzieren, Terrain-Pass für Spieler-Gebäude (MineColonies-Bauevent), Stilpfade.
- M1 komplett von der KI selbst getestet: kopfloser GameTest-Server mit MineColonies + Recruits + Byzantine,
  Recruits-KI-Fraktionen (Krieg/Bündnis bewiesen), TerrainSampler/Applier, eigener Blueprint-Leser/-Platzierer,
  SceneExporter + `tools/render_scene.py` (Bilder von Szenen und Bauplänen).

## Nächste Aufgaben, in dieser Reihenfolge
1. ✅ Probespiel-Paket 0.1.0 + `docs/PROBESPIEL.md` – **warten auf Finns Feedback**, dann Fehler zuerst beheben.
2. ✅ Eingänge zeigen zur Straße/Agora (Tür im Bauplan je Ausbaustufe, Planer + `SettlementBuilder.orient`).
3. ✅ Garnison: Torwachen paarweise an den Straßenenden, Bogenschützen an den Agora-Ecken, Plänkler laufen um die Agora,
   Reiter (ab Stufe 3) patrouillieren beritten die Hauptstraßen. Dienst steht in den Entity-Daten (`military/Duty`).
   Recruits ohne Besitzer: Follow-State 2 + HoldPos (per GameTest ermittelt, Recruits nicht dekompiliert – ARR).
4. ✅ Vanilla-Dörfer/Außenposten abgeschaltet.
5. ✅ Mindestabstand KI-Siedlung ↔ Spieler-Kolonie (`settlements.minColonyDistance`, Standard 300).
6. 🟡 **M4: Stadtstufen & Armee-Brücke** – Teil 1 fertig (siehe oben). Rest von M4:
   - Stadtstufen-Belohnungen über das Armeelimit hinaus (z. B. Handelsrouten-Slots, Diplomatie-Aktionen – mit M6).
   - ✅ Armee-Übersicht im Reiter „Legion“ + Befehle Antreten / Mir folgen / Stillgestanden.
   - ✅ Recruits-Sold geprüft (standardmäßig aus); Upkeep-Kisten gehen nicht mit dem Warenhaus → eigene Annona
     (Rationen aus dem Lager alle 5 min, Meldung bei leerem Lager).
   - Offen: optional eigener Sold in Denaren aus dem Lager (mit Handel/M6 sinnvoll).
7. 🟡 **M5: Wachstum & Roma-Stil** – Teil 1 ✅ Wachstum (Ringe von innen nach außen, Wohlstand pro Ingame-Tag,
   Ausbau wenn Spieler nah, Straßen neu angeglichen, Garnison aufgefüllt, `/rebuildrome settlement grow`).
   Rest von M5:
   - Bestehende Gebäude auf höhere Ausbaustufen umbauen (Abriss im Bauplan-Volumen + neue Stufe).
   - ✅ Umbau bestehender Gebäude beim Wachstum (Fundamenthöhe je Parzelle gespeichert, Abtragen + neue Stufe).
   - 🟡 **Eigener römischer Stil = Prachtbauten** (Finn 20.12.: „schöner und detaillierter, als Stil für Prachtbauten“).
     v2: Detail-Bibliothek `tools/roma/details.py` (Gesimse, Pilaster, Fenster mit Sturz/Bank/Läden, Markisen,
     Säulen mit Basis/Kapitell, Giebel mit Relief + Akroterion, Brunnen ohne Überlauf, Kuppel), Randstreifen für
     Überstände; Ringhallentempel, Forum (Portiken, Ehrensäule, Brunnen, Statuensockel), Basilika (Apsis,
     Lichtgaden, Vorhalle), Thermen (Palaestra, Kalt-/Warmbad, Kuppel), Domus 1–5 (tiefer, größerer Säulengarten),
     Insula 1–5. Structurize erkennt das Paket „Roma“ (GameTest `roma_pack_readable_by_structurize`).
     Nächste Ideen: Triumphbogen, Theater/Amphitheater, Aquädukt-Stücke, Stadttor; Prachtbauten an Stadtstufen koppeln.
     Erster Entwurf (alt): Generator `tools/roma/gen_roma.py` → Structurize-Baupläne in
     `src/main/resources/blueprints/rebuildrome/roma/` (Domus 1–5 mit Atrium/Impluvium/Peristyl, Insula 1–5 aus Ziegeln
     mit Läden + Loggia, Tempel auf Podium). Galerie im echten Client: `tools/autotest.sh -Pscene=gallery`.
     **Wartet auf Finns Urteil** (Bilder `Roma-Stil-Entwurf.png`, `Roma-Ausbaustufen.png`). Noch nicht im Spiel verwendet.
     Danach: Forum/Basilika, Thermen; Einsatz klären (Deko-Paket für Finns Baumeister und/oder KI).
   - Regelmäßiger Garnison-Nachschub (auch ohne Wachstum).

8. 🟡 **M6 Diplomatie/Handel/Krieg** – Teil 1 ✅. Rest: KI-Eroberungen (Besitzwechsel inkl. Garnison), echte Überfälle
   feindlicher Reiche auf die Kolonie (Recruits-Trupps marschieren), Karawanen, Sold in Denaren, Kriegsdauer speichern.
9. 🟡 M7 Barbaren – Teil 1 ✅ (Siedlungen). Rest: eigene Barbaren-Einheiten/Loot, Banditenlager, Überfälle auf die
   Kolonie; prüfen ob Caledonia „gallisch“ genug wirkt (Finn fragen), sonst eigene Gallier-Baupläne generieren.
10. 🟡 **M10 Prachtbauten & Boni**: Schritte 1–14 ✅. Schritt 15 = Features, Reihenfolge mit Finn (21.12.) abgestimmt:
    ✅ Karte, ✅ Chronik-Buch, ✅ Ämter, ✅ Räuberlager → ✅ Überfälle + KI-Eroberungen → ✅ Karawanen + Aufträge →
    ✅ Römerstraßen (eigenes Netz, `docs/systeme/strassen.md`; RoadWeaver verworfen) → ✅ Aquila/Feldlager/Triumphzug
    (`docs/systeme/feldzug.md`) → große Militär-Überarbeitung: Teil 1 ✅ (Ausrüstung, Varianten, Offiziere, Elite, Pferderüstung) → Teil 2 ✅ (Loot,
    Konter, Elite-Fähigkeiten, Pilum) → **als Nächstes: drei neue Völker (Thraker/Daker, Skythen, Illyrer), dann Taktiken** (`docs/systeme/militaer.md`), Aquila/Feldlager/Triumphzug, Soldatenkonzept
    (`docs/systeme/militaer.md`), Belagerungen, danach M8 Feinschliff. Restliche Ideen aus `docs/IDEEN.md`
    (Ämter/Titel, Römerstraßen mit Via Romana, Aquila, Karawanen, Aufträge, Banditen, Überfälle, Karten-Wegpunkte für
    JourneyMap, Chronik-Buch, Triumphzug, Feldlager) – jeweils einzeln und gründlich. Außerdem: Finns Urteil zu den
    Bauten abwarten; Ansehen an Stadtstufen koppeln (z. B. Caput Imperii braucht Ansehen); Supplementaries-Deko in
    älteren Roma-Bauten (Domus/Insula/Forum) nachrüsten; Theater-Schrägfassaden noch schlicht.
    Offen beim Mauerset: Luftzellen in Schicht 0 räumen das Gras weg (Erde sichtbar) – mit Structurize-Platzhalter
    (`structurize:blocksubstitution`) füllen, wenn der eigene Platzierer das unterstützt.

## Was Finn sich ansehen soll (nur Optik/Spielen)
- `Screenshot-Reiche.png` (Reiter „Reiche“) und `docs/IDEEN.md` → Auswahl der nächsten Bauwerke/Features/Mods _offen_
- Rekrutierungsmenü (`Screenshot-Rekrutierung.png` im Chat) und Tafel in der Welt → Feedback _offen_
- ✅ Byzantine-Galerie: gefällt Finn (20.12.2026).
- ✅ Ancient Athens für die Griechen: gefällt Finn.
- ✅ Erstes griechisches Dorf: Größe passt für ein Dorf (Finn, 20.12.).
- `Tectonic-Vergleich.png` (im Chat geschickt): Standard vs. Rebuild-Rome-Profil → Feedback _offen_
- **Probespiel 0.1.0** (`RebuildRome-0.1.0.mrpack`, Anleitung `docs/PROBESPIEL.md`) → Feedback _offen_
- Später: Renders der ersten griechischen Siedlung (M3).

## Entscheidungen von Finn (20.12.2026)
- **Nur Einzelspieler.** Kein Multiplayer-Aufwand (siehe ADR-0005).
- **Mythologie: später**, nicht vor dem Kern-Loop (frühestens nach M8).
- **Griechen sind die erste Fremdkultur** (M3).
- **Kulturen insgesamt: Römer, Griechen, Barbaren** – mehr braucht es nicht. Barbaren = eine Kulturfamilie mit
  zwei regionalen Varianten (gallisch: Wälder/Hügel, germanisch: Taiga) über die vorhandenen JSONs.
- **KI-Fraktionen bekriegen sich auch untereinander**, aber als **Hintergrundsimulation**: nicht sichtbar, nur
  Meldungen/Chronik; Folgen (Besitzerwechsel, Ruinen, Grenzen) sieht man beim Besuch (ADR-0005).

- **Römer nutzen zunächst den Byzantine-Stil**; eigener Roma-Stil frühestens M5.
- **Biome:** Nature's Spirit fest im Paket; **Tectonic optional** mit kompaktem Profil (Finn: Gelände schöner, aber
  nicht so weitläufig, dass man stundenlang zwischen Bergen läuft).
- **Soldaten (für später, noch nicht bauen):** verschiedene Typen pro Reich, Schere-Stein-Papier-Konter, Elite-Einheiten,
  eigene passende Rüstungen/Waffen mit guten Texturen (z. B. Hopliten mit langen Speeren), ggf. weitere Waffen-/Rüstungsmods.
  Details: `docs/systeme/militaer.md`.
- **Probespiel:** Finn hat sich notiert, was er testen will; er möchte vorher noch mehr Features.
- **21.12.: Alle Bauwerke + Features aus `docs/IDEEN.md` kommen, nacheinander und hochwertig** (Maßstab: gute
  MineColonies-Gebäude). Mods: Better Combat, Small Ships, Supplementaries, Via Romana, JourneyMap, Chunky (Blöcke der
  Mods in unseren Gebäuden nutzen). Caledonia bleibt. Stadtmauer für die eigene Basis ist wichtig. Plan: ROADMAP M10.
- **Straßennetz** wird bei der Gründung komplett angelegt (auch wenn Parzellen erst später bebaut werden) – Finn: „gut so“ (20.12.).
- **Finn testet nicht selbst** – die KI testet alles Prüfbare (GameTests, Renders); Finn schaut nur Optik/Menüs an und spielt.

## Offene Fragen an Finn
- Keine.

## Blocker
Keine.
