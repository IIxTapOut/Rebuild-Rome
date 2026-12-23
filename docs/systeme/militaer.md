# System: Militär & Einheiten

## Finns Wünsche 21.12.2026 abends (jetzt umsetzen, Reihenfolge Militär-Überarbeitung)
1. **Mods suchen** (1.21.1 NeoForge): Rüstungen/Waffen/Schilde für die alten Nationen; prüfen, ob weitere Nationen
   enthalten sind, die man einbauen könnte (z. B. Ägypter, Karthager, Perser, Thraker…). Speere mit Reichweite über
   Better Combat (Kompatibilität Epic Knights / Antique Legacy prüfen).
2. **Jeder Typ vollständig und individuell ausgerüstet** (Helm, Körper, Beine, Füße, Waffe, Schild passend zur Rolle),
   2–3 Varianten je Typ, Offiziere (Centurio, Signifer, Aquilifer).
3. **Pferderüstung** für alle Reiter (Epic Knights: Kettenpanzer, Schabracke/Caparison, Barding). Epic Knights malt die
   Schabracke aus Grundfarbe + Bannermustern; die Angabe ist deshalb wie bei Schilden `rüstung@farbe;muster/farbe|…`
   (mehrere Bemalungen je Volk). Leichte Reiter tragen gefärbtes Lederzeug als Träger der Schabracke.
4. **Elite-Einheit je Nation**, deutlich stärker.
5. **Waffen und Rüstungen im Loot** verstreut (Räuberlager, Siedlungstruhen, Ruinen) und **wirklich stark**: nicht
   schwächer als Eisen/Diamant, sonst nimmt man einfach Diamant. → Werte von Antique Legacy prüfen und ggf. per
   Attribut-Anpassung (Datapack/Event) auf Diamant-/Netherit-Niveau heben, gestaffelt nach Qualität.
6. **Signature-Taktiken (später, aber vormerken):** Rom: Testudo (Schildkröte) und Schildwall; Sparta/Griechen:
   Phalanx-Wall; je Volk eine eigene. Gut steuerbar für den Spieler und auch von der KI genutzt.
7. Räuber mit zusammengewürfelter Beute-Ausrüstung.
8. **Elite-Fähigkeiten** (Finn 21:15): z. B. Prätorianer werfen Pila/Javelins, bis der Gegner in Nahkampfreichweite ist.
9. Rüstungen/Waffen dürfen aus **mehreren Mods** kommen; Werte dann passend angleichen (Finn 21:16).
10. **Reiter-Animationen** müssen gut aussehen (Finn 21:33) – in Bewegung/im Kampf prüfen (Kampf-Autotest).

## Stand 21.12. abends (Schritt 1 der Überarbeitung umgesetzt)
- **Mod-Recherche:** Für die Antike gibt es auf Modrinth (1.21.1 NeoForge) praktisch nur *Epic Knights: Antique
  Legacy* (schon im Paket) – sehr umfangreich: Römer, Griechen, Kelten, dazu Thraker/Daker (Rhomphaia, Sica,
  thrakischer Helm), Skythen (Schuppenhelme/-panzer), Illyrer, Phryger, Gladiatoren, **Verzierungen** (Helmbüsche,
  Federn, Umhänge, Chiton, Pteryges, Manikae, Hörner, Flügel) und ein Adler-Feldzeichen. Epic Knights selbst liefert
  **Pferderüstung** (Barding, Kettenpanzer) und Schabracken. Kandidaten für später: *Spartan Weaponry (unofficial)*
  (Wurfspeere/Javelins für Elite-Fähigkeiten), *Epic Knights BetterCombat Compatibility*, *Medieval Siege Machines*
  bzw. *Siegeworks* für Belagerungen. Antique Legacy bringt eigene Better-Combat-Waffendaten mit (Speer-Reichweite).
  Mögliche weitere Völker aus dem Material: **Thraker/Daker, Skythen (Reiterbogenschützen), Illyrer**.
- **Balancing:** `tools/balance_gear.py` → `pack/config/antiquelegacy/*.json5` (im Modpack, per gradle
  `syncPackConfig` auch in Dev/Tests). Stufen LEICHT (Leinen, Tuniken) / MITTEL (Bronze, Kettenhemd ≈ Eisen+) /
  SCHWER (Eisenhelme, Segmentata, Muskelpanzer ≈ Diamant) / ELITE (vergoldet, Offizier ≈ Netherit); Waffen +1,5
  Schaden (Gladius 7,7 > Diamantschwert 7), Schilde halten deutlich mehr. GameTest `ancient_gear_is_worth_wearing`.
- **Ausrüstung als Text** (`military/gear/GearSpec`): `item[#Farbe][+Verzierung[#Farbe]]…`, angewendet über die
  Epic-Knights-API (`integration/epicknights/EpicKnightsGear`), `UnitOutfitter` zieht je Soldat eine **Variante**
  (andere Büsche, Farben, Helme), setzt Elite-Werte und das Einheiten-Tag `rebuildrome_unit` (für das Konter-System).
- **Aufgebote:** Rom: Velites, Hastati, Principes, Triarii, Sagittarii, Equites (Barding), **Centurio** (Offizier,
  1 je 8, Querbusch), **Aquilifer** (1 je 24, Adler-Feldzeichen), **Prätorianer** (Elite). Griechen: Hopliten,
  Peltasten, Toxotai, **Phalangiten** (Sarissa, neue Rolle „pikeman“), Hippeis (Kettenpferd), **Spartiaten** (Elite,
  roter Umhang + hoher Busch). Gallier: Krieger, Schleuderer, Adlige Reiter, **Soldurii** (Elite). Germanen:
  Speerkämpfer, Speerwerfer, **Reiter** (neu), **Berserker** (Elite). Garnisonen/Überfälle mischen Offiziere und
  jede 5. Stelle Elite ein (`Garrison.pick`). Räuber: jedes Teil zufällig aus Beute-Pools, Hauptmann mit Rhomphaia.
- **Neu seit 23.12.:** **Auxiliar** (Stufe 2, Speer und ovaler Schild: billige Antwort auf Reiterei) und **Eques Singularis** (Stufe 5, Elite-Reiter
  mit Sturmangriff). Leben des Reiters auf 40 gesenkt (`max_health` 21), sonst hätte er Prätorianer 7,8 : 0,8 geschlagen; jetzt 4,0 : 1,3.
- **Erholung** (`military/recruit/Recovery`): Wer acht Sekunden weder schlägt noch getroffen wird und kein Ziel hat, wird alle zwei Sekunden etwas
  gesünder und ist nach `army.recoverySeconds` (60) ganz geheilt. Gilt für die eigene Armee, Leibwächter und die Pferde unter ihnen, nicht für KI-Garnisonen
  (deren Nachschub regelt `MusterRules`). Heilfähigkeiten und Heilfleisch kommen dazu. Es gibt bewusst keinen Feldarzt.
- Autotest `-Pscene=army`: alle Einheiten als Parade + Nahaufnahmen der Reiter.
- **Schritt 2 (erledigt):** Loot-Verteilung (`tools/gen_loot.py`), mildes Konter-System (`CounterRules`, nur
  0,85–1,25 – Finn 22:00: „Stein-Schere-Prinzip darf nicht übermächtig sein“), Elite-Fähigkeiten (`UnitAbilities`:
  Pilum-/Speerwurf mit Munition, Raserei, Sammeln, Adler), Reiter sitzen sofort auf, Kriegspferde 36 HP, Kampf im
  Client geprüft (`-Pscene=battle`: Pila fliegen sichtbar, Reiter greifen beritten an).
- **Finn 22:05: „Dann machen wir alle drei.“** → neue Völker **Thraker/Daker** (Hügel/Berge; Peltasten, Rhomphaia-
  Krieger als Elite, Falx-Infanterie, Reiter), **Skythen** (Steppe/Savanne/Ebene; Reiterbogenschützen als Hauptwaffe,
  schwere Schuppenreiter als Elite, Fußkämpfer), **Illyrer** (Küsten/Inseln; Krieger mit Sica + Rundschild,
  Speerkämpfer, schnelle Plünderer, später Piraten mit Small Ships).
- **Drei Völker: erster Stand fertig** (siehe CHANGELOG 21.12. nachts); Gebäude noch auf hohes Niveau bringen.
- **Offen:** Taktiken (Testudo/Schildwall/Phalanx, steuerbar + KI), Belagerungen.

---


Festgehalten am 20.12.2026 nach Finns Vorgaben. Umsetzung frühestens in M4/M6.

## Finns Anforderungen
1. **Verschiedene Soldatentypen** auf beiden Seiten (Spieler und KI-Reiche), jede Kultur mit eigenem Aufgebot.
2. **Schere-Stein-Papier-Prinzip:** Jeder Typ hat klare Stärken und Schwächen gegen andere Typen.
3. **Elite-Einheiten** zusätzlich zu den normalen Truppen.
4. **Eigene, gute Texturen:** Rüstungen und Waffen passend zum Reich, z. B. **Hopliten mit langen Speeren**.
5. Dafür bei Bedarf **weitere Waffen- und Rüstungsmods** ins Paket nehmen, die zum Stil passen.

## Entwurf Konter-System (zur Abstimmung)
| Typ | stark gegen | schwach gegen |
|---|---|---|
| Speerträger / Phalanx (Hopliten, Triarii, Speerkämpfer) | Reiterei | Fernkampf, Plänkler |
| Schwertkämpfer / Schildträger (Hastati, Principes, Krieger) | Speerträger | Reiterei (Flanke) |
| Fernkampf (Toxotes, Sagittarii, Schleuderer) | Speerträger, langsame Schwere | Reiterei, Plänkler |
| Plänkler (Peltasten, Velites, Speerwerfer) | Fernkampf | Schwertkämpfer |
| Reiterei (Hippeis, Equites, Adlige Reiter) | Fernkampf, Schwertkämpfer | Speerträger |
| Belagerung (Ballistarii, Siegeworks-Geräte) | Gebäude, Formationen | alles im Nahkampf |
Umsetzung: Schadensmultiplikatoren je Angreifer- und Zieltyp (JSON in `military/counters.json`), Reichweite über
Waffenattribute (lange Speere = mehr Reichweite), Rüstungswerte je Kultur-Ausrüstung.

## Elite-Einheiten (Entwurf)
- Je Kultur 1–2 Elite-Typen, erst ab hoher Stadtstufe bzw. für KI ab Siedlungsstufe 4–5: z. B. Spartanische Hopliten,
  Prätorianer, Gallische Adelsgarde, germanische Berserker/Gefolgschaft.
- Mehr Leben/Rüstung, eigene Ausrüstung (vergoldet/verziert), begrenzte Anzahl, teurer Unterhalt.

## Ausrüstungs-Basis (Ist-Stand)
- **Epic Knights: Antique Legacy** liefert schon viel: Doru, Sarissa (sehr lange Pike), Kopis, Xiphos, Gladius,
  Spatha, Triarii-Speer, Hoplon, Scuta, Pelta, korinthische/attische/chalkidische Helme, Muskelpanzer, Linothorax,
  Lorica Hamata/Segmentata/Squamata, keltische Helme/Tuniken u. v. m.
- Offene Recherche für später: weitere passende Waffen-/Rüstungsmods (1.21.1 NeoForge), ob Speere echte Reichweite
  bekommen (z. B. über Better Combat + Epic-Knights-Kompatibilität), eigene Texturen für Elite-Einheiten.
