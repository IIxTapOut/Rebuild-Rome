# Ideen-Sammlung (Stand 21.12.2026)

## Finns Entscheidung (21.12.2026)
- **Alle Bauwerke** der Liste kommen (Triumphbogen, Stadttor + Mauern, Aquädukt, Theater, Amphitheater, Circus,
  Legionslager, Limes-Wachturm, Leuchtturm, Hafen, Villa rustica, Pantheon, Markthalle, Brücke) – mit **Vorteilen**.
- **Alle Features** der Liste kommen.
- **Qualität vor Tempo:** nacheinander einbauen; jedes Gebäude einzeln bauen und prüfen. Maßstab: mindestens so gut
  wie die guten MineColonies-Gebäude.
- **Stadtmauer für Finns Basis** ist wichtig (eigenes römisches Mauerset; das Byzantine-Paket hat schon Mauern).
- **Mods rein:** Better Combat, Small Ships, Supplementaries, Via Romana, JourneyMap, Chunky. Ihre Blöcke für unsere
  Gebäude mitnutzen (v. a. Supplementaries-Deko für den römischen Stil).
- Caledonia (schottisch-mittelalterlich) für die Gallier – am 22.12. durch eigene Bauten ersetzt.
- Reihenfolge der Umsetzung: siehe `docs/ROADMAP.md` (M10 Prachtbauten & Boni).

Ursprüngliche Sammlung:
Mod-Verfügbarkeit für Minecraft 1.21.1 / NeoForge am 20.12.2026 über die Modrinth-API geprüft.

## Bauwerke (Roma-Prachtbauten)
| Bauwerk | Idee | Aufwand |
|---|---|---|
| Triumphbogen | Dreitoriger Bogen mit Relieffries, Quadriga (Gold) oben; Belohnung nach einem gewonnenen Krieg | klein |
| Stadttor + Mauerstücke | Servianische Mauer als modulare Teile (Gerade, Ecke, Turm, Tor) – auch für KI-Städte ab Stufe 4 | mittel |
| Aquädukt | Modulare Bogenreihe mit Wasserrinne oben, mehrere Höhen; Endstück „Castellum“ mit Brunnen | mittel |
| Theater | Halbrund mit Sitzstufen (cavea), Bühnenhaus (scaenae frons) mit Säulen | mittel |
| Amphitheater / Kolosseum | Ellipse, 2–3 Arkadenstockwerke, Arena mit Sand; später Gladiatoren-Events | groß |
| Circus | Lange Rennbahn mit Spina (Obelisk), Startboxen | groß |
| Castrum (Legionslager) | Rechteck mit Graben, Palisade/Mauer, 4 Toren, Principia, Baracken | mittel |
| Limes-Wachturm | Kleiner Steinturm mit Holzbrüstung, Signalfeuer | klein |
| Leuchtturm (Pharos) | Hoher, gestufter Turm mit Feuer oben, für Küstenstädte | mittel |
| Hafen | Kaimauer, Lagerhäuser (horrea), Anleger für Schiffe | mittel |
| Villa rustica | Landgut mit Wohnhaus, Hof, Feldern, Weinberg | mittel |
| Pantheon | Rundtempel mit Kuppel + Oculus und Säulenvorhalle | mittel |
| Macellum (Markthalle) | Hof mit Ständen und Rundbau (tholos) in der Mitte | klein |
| Brücke | Steinbogenbrücke in Segmenten | klein |
| Mausoleum, Meilensteine, Ehrensäulen, Statuen | Kleine Deko für Straßen und Plätze | klein |

## Features
**Aufbau & Stadt**
- Prachtbauten an Stadtstufen koppeln und **Boni** geben: Tempel → Ruf-Bonus, Forum → bessere Handelspreise,
  Thermen → Bürger zufriedener, Amphitheater → Spiele-Events, Castrum → größeres Armeelimit.
- ✅ **Ämter/Titel** nach Stadtstufe (Magister vici → Quaestor → Aedil → Praetor → Konsul → Imperator) mit Vorteilen und Titel im Chat.
- ✅ **Römerstraßen** (eigenes Straßennetz, `docs/systeme/strassen.md`): Basaltpflaster, Randsteine, Kies-Bankett,
  Steinbrücken, Meilensteine; Griechen Steinweg, Barbaren Erdwege mit Holzbrücken. Via Romana erkennt die Blöcke als
  Weg (Schnellreise). RoadWeaver geprüft und verworfen: laut eigener Seite inkompatibel mit Tectonic v3 (unser Paket),
  verbindet nur Weltgen-Strukturen (nicht unsere Laufzeit-Siedlungen/Kolonien) und baut nicht in geladenen Chunks.
  Später: Spieler gibt Straßen selbst in Auftrag (Kosten), Wegweiser (Supplementaries) an Kreuzungen.

**Militär**
- Schere-Stein-Papier + Elite-Einheiten (siehe `docs/systeme/militaer.md`).
- ✅ **Feldzeichen (Aquila)**: Standartenträger in der Legion gibt Moral-Bonus; geht er verloren, sinkt die Moral.
- **Belagerungen**: Mauern, Tore, Belagerungswaffen; KI-Städte ab Stufe 4 mit Mauer.
- ✅ **Feldlager**: Legion schlägt unterwegs ein kleines Castrum auf (Schnellreise-/Heilpunkt).
- ✅ **Triumphzug** nach einem Sieg: Legion marschiert durch die Stadt, Ruf bei allen steigt.

**Welt & Erkundung**
- ✅ **Banditenlager/Räubernester** als Gegner mit Beute.
- ✅ **Karawanen** zwischen Siedlungen: echte Händlerzüge mit Eskorte, die überfallen werden können
  (oder die du eskortierst → Ruf + Denare).
- ✅ **Aufträge der Siedlungen**: Ware liefern, Banditen vertreiben, Karawane begleiten (verschollener Händler: später).
- ✅ **Barbaren-Überfälle** auf deine Kolonie (eigene Überfälle mit Einheiten der Angreifer-Kultur) + KI-Eroberungen.
- ✅ **Karte**: Siedlungen automatisch als Wegpunkte auf JourneyMap (mit Status-Farbe). Xaero bei Bedarf später.
- ✅ **Chronik als Buch** (Item), das sich selbst fortschreibt.

**Berühmte Gegner** (Idee, Finn 22.12. 19:50: „erstmal raus lassen, aber als Idee aufnehmen“ – nicht bauen, bis er es sagt)
- Je Volk ein Anführer: Vercingetorix (Gallier), Arminius (Germanen), Decebalus (Daker), Pyrrhos (Griechen), Teuta (Illyrer), Ateas (Skythen).
- Taucht erst auf, wenn die Stadt groß genug ist und mit seinem Volk Krieg herrscht (Meldung + Chronik); zieht mit eigener Armee und
  Leibgarde über die Straßen, abfangbar oder zu Hause zu erwarten.
- Eigener Trick: Hinterhalt im Wald (Arminius), Kampfrausch (Vercingetorix), Umkreisen mit Reiterbogenschützen (Ateas).
- Name und Lebensleiste; beim ersten Mal flieht er verletzt und kommt stärker zurück, erst der zweite Sieg zählt endgültig.
- Belohnung: einzigartige Waffe, Titel, viel Ruhm, läuft beim Triumphzug gefesselt mit.

**Mehr Tiefe für Soldaten und Stadt** (Vorschläge vom 22.12. 21:50; Finn 21:55: **Übungsplatz ja, der Rest eher nicht** – nicht bauen)
- Soldaten: Lazarett (ein Teil der Gefallenen kommt verwundet zurück), Legionen mit Namen, Zeichen und Ehrentiteln, Übungsplatz mit Schwerpunkt,
  Waffenkammer (Truppenarten in Stufen aufrüsten), Moral und Sold.
- Stadt: Brot und Spiele (Volksstimmung aus Wasser, Essen, Thermen, Tempel, Spielen), Schutzgott mit Opfern und Festtagen, Senat mit
  Entscheidungen, Ereignisse mit Wahl, Provinzen mit Statthalter und Garnison, Luxuswaren (Wein, Öl, Marmor).

**Zwanzig Ideen vom 22.12. 22:55, Auswahl von Finn (22:58)**
- **Ja, in dieser Reihenfolge:** Rohstoffgebäude (auf jeden Fall) und günstigere Bauten → Hilfstruppen, Gladiatoren → legendäre Waffen und Rüstungen,
  alte Gräber → Großwildjagd, Gefangene, Späher → Karthager, Ägypter, Kriegselefanten (nach einer Mod als Grundlage suchen) → Feldherren-KI,
  große Schlachten optimieren.
- **Nicht gewählt** (nicht bauen): Duell der Anführer, wachsende Kaiserrüstung, Adler, Hund/Wolf, Streitwagen, nächtliche Überfälle, Signalfeuer,
  Seeschlachten, Minotaurus/Hydra/Zyklop, Weltwunder, Legionäre als Bauhelfer, Statuen, Kaiserpalast.

**Finn 23.12. 14:17: Hauptstädte und Weltwunder** (ersetzt das „nicht gewählt“ bei Weltwundern vom 22.12.)
- Je Volk eine Hauptstadt auf höchster Stufe, von Anfang an fertig, sauber ins Gelände geplant „wie unsere Basis“ (Stadtplaner), Sitz des Herrschers.
  Stark, aber nicht übermächtig. Handel, Krieg und Diplomatie müssen möglich sein.
- In ihrer Nähe je ein Weltwunder, „wirklich groß und beeindruckend“. Vorschlag: Ägypten Pyramide mit Sphinx, Griechen Koloss, Karthago Kothon,
  Gallier Steinkreis, Skythen Königskurgan, Daker Sonnenheiligtum, Germanen und Illyrer offen (keine Zeichen, die Extremisten nutzen).
- Vorgeschlagene Reihenfolge: erst Keil, Gruppen, KI, Karthager, Ägypter, Elefanten; dann ein Volk ganz als Probe (Vorschlag Ägypten), danach die anderen.
  Vorschlag zur Stärke: 45 Mann Garnison, 30 im Heer; Finn 14:43: „einen Tick schwächer“ → **36 Mann Garnison** (22 Fußvolk, 8 Reiter, 6 Palastwache), **Heer 24**,
  Hilfe je treuem Dorf bis 15, Nachschub 4 am Tag, je verlorenem Dorf −10 % (höchstens −40 %).
  Finn 14:34: „Nein das klingt gut so mach das so.“ → **beschlossen, Ägypten zuerst** (Memphis am Fluss, Pyramide mit Sphinx).

**Finn 23.12. 16:58: Palast für Rom** (ersetzt das „nicht gewählt“ beim Kaiserpalast vom 22.12.)
- „hätte ich ganz gerne auch für Rom einen Palast, wo ich dann später drin residieren kann … sehr hochwertig, von innen und von außen“. Er gehört in den
  Stadtplaner und steht an einer sinnvollen Stelle: eigene Insula am Forum (wie der Palast in Memphis), hohe Stadtstufe.
- Zugesagt: rund 50 × 50 Blöcke; Säulenfront, Freitreppe, Innenhof mit Becken und Garten; Thronsaal, Speisesaal, Arbeitszimmer mit Karte, Bad, Schlafgemach,
  Schatzkammer, Räume der Leibwache; eigenes Bett, Thron, Lager; Leibwachen auf Posten; auch in schon bestehenden Städten, wenn Platz ist.
- Reihenfolge: nach Pferden, Elefant und Memphis.

**Später (Mythologie, M9)**: Opfer im Tempel → Segen (Ernte, Sieg, Wetter); Orakel in Delphi.

## Mods, die passen würden (alle für 1.21.1 NeoForge verfügbar)
| Mod | Wofür | Bemerkung |
|---|---|---|
| **Better Combat** (2.4.0) | Speere mit echter Reichweite, Schwert-Kombos – passt zu Finns Wunsch nach langen Speeren | Epic Knights unterstützt Better Combat; **Empfehlung** |
| **Small Ships** | Segelschiffe/Galeeren, Seegefechte, Truppentransport | vom Recruits-Autor, Recruits können Schiffe nutzen; ARR (privat ok) |
| **[Let's Do] Vinery** | Weinbau, Wein als Handelsware von Griechen/Römern | sehr populär |
| **Farmer's Delight** | Mehr Gerichte → Annona/Handel abwechslungsreicher | |
| **Supplementaries** + **Amendments** | Deko: Krüge, Fahnen, Wegweiser, Hängeschilder für Prachtbauten | braucht Moonlight Lib |
| **Macaw's Roofs** | Schönere Dachformen | nur sinnvoll, wenn unsere Baupläne sie nutzen |
| **Via Romana** | Schnellreise über verbundene Straßen-Wegweiser – passt perfekt zum Thema | eigene Quell-Lizenz (privat ok) |
| **Medieval Siege Machines** / **Ballista** | Katapult, Ballista, Rammbock für Belagerungen | Zusammenspiel mit Recruits prüfen |
| **JourneyMap** oder **Xaero's Minimap** | Karte + Wegpunkte; Siedlungen als Marker | eine von beiden |
| **Chunky** | Welt vorab generieren → flüssigeres Spielen | nur Werkzeug |

**Eher nicht:** Create (Industrie-Look passt nicht zu Rom), Ancient Warfare 3 (doppelt sich mit MineColonies/Recruits),
Distant Horizons (zu schwer für Finns GTX 1080 zusammen mit MineColonies).
