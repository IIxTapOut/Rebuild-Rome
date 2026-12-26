# Die Leibwache und ihre Geschichten

Finn (25.12. 23:36/23:38): Namen legendärer Krieger und Gladiatoren, eine Geschichte dazu, die beiden Leibwächter erst in Rom treffen und dort anheuern, und für den Gladiator später eine richtig beeindruckende Rüstung.
Werte, Ränge und Bedienung stehen in `gefolge.md`. Code: `retinue/Legend.java` (wer es ist), `rome/figures/Oaths.java` (Weg zu ihnen), `OathRules.java` (Zahlen).

| Platz | Wer | Woher man ihn kennt |
|---|---|---|
| Schildwächter | **Cassius Scaeva** | Cäsars Zenturio: hielt bei Dyrrhachium das Tor gegen vier Legionen, verlor ein Auge, 120 Löcher im Schild (Caesar, Bürgerkrieg 3,53) |
| Schwertwächter | **Siccius Dentatus** | der „römische Achill“: 120 Schlachten, acht Zweikämpfe, 45 Narben, keine im Rücken (Gellius 2,11) |
| Freigelassener | je nach Kampfart | Murmillo **Spiculus**, Thraex **Spartacus**, Secutor **Flamma**, Retiarius **Hermes**, Provocator **Marcus Attilius** |

Die Geschichte steht im Gefolge (Taste K): auf das kleine Buch am Bild zeigen. Beim Gladiator steht dort auch, wie er früher hieß.

## Scaeva gewinnen
Morgens an den Thermen, ab Mittag in der Schenke bei Syrus.
1. Nach seinem Auge fragen, dann nach seinem Schild. Der hängt als Pfand bei Domitius Corvus.
2. Bei Corvus auslösen: 200 Denare, für Freunde (Verhältnis ab 40) 100.
3. Zurückbringen (Verhältnis +30). Ab Stadtstufe **Oppidum** kommt er mit, ohne weitere Kosten.

## Dentatus gewinnen
Morgens auf dem Übungsplatz, mittags am Castortempel, abends an den Thermen.
1. Fragen, ob es stimmt, was man erzählt, und wem er folgt.
2. **Der neunte Zweikampf** im Kolosseum, vor vollen Rängen, einer gegen einen. Niemand stirbt. Bei einer Niederlage geht es am nächsten Tag wieder, und er hält jedes Mal zehn Prozent mehr zurück (höchstens 40 %).
3. Ab Stadtstufe **Municipium** kommt er mit, für 300 Denare an die Witwen seiner Kohorte.

- Wer mitgeht, verschwindet aus den Straßen Roms.
- Die Karte im Gefolge zeigt, wie weit man ist. „In Rom suchen“ lässt ihn eine Minute leuchten oder nennt die Richtung nach Rom.
- **Ohne Rom** in der Welt oder mit abgeschaltetem `rome.figures` stellt man beide wie früher in der eigenen Stadt ein.
- **Alte Spielstände:** Schon angeheuerte Wächter behalten Rang und Punkte und bekommen beim Anmelden den neuen Namen, außer man hat sie selbst umbenannt.

## Rüstung des Gladiators
Drei Stufen wie bei den anderen (Rang 1, 5, 9), je Kampfart ein eigener Helm (`guard.styles` in `retinue/rudiarius.json`):
- **Rang 1:** Muskelpanzer, eiserne Armschiene und Schulterplatte (beim Retiarius links), Umhang.
- **Rang 5:** Bronzepanzer mit goldenen Fransen, Schild in deiner Farbe, geschmückter Helm (Greif beim Thraex, goldener Lorbeer beim Secutor).
- **Rang 9:** ganz in Gold: beide Arme gepanzert, hoher Helmbusch in deiner Farbe (beim Murmillo mit goldenem Löwen davor) und ein Wappen auf dem Schild (Löwe, Schlange, Sonne, Drache, Adler).

Alle Fassungen sind gleich viel wert (`legends_are_equal` prüft Rüstung und Schaden). Sein Gesicht behält er aus der Schule.

## Technik
- `Companion.legend`, `past` (früherer Name oder „oath“) und `face`. `RetinueService.christen` benennt alte Wächter um.
- `Guest.oath`, `tries`, `duel` in `FigureState`. `Gladiator.alone`: Dentatus tritt nur an, wenn man ihn fordert, nie in den Spielen.
- Gesichter: `tools/peoples.py` (`scaeva`, `dentatus`, `soldier`), Kleidung `Wardrobe.SOLDIER`.
- Tests: `OathRulesTest`, `RetinueGameTests.legends_are_equal`, `RomeSchool` (Schild auslösen, Zweikampf, beide kommen mit). Konsole: `people guards <Rang> <Abstand> <Legende> <Legende> …`, `retinuehover <Platz>/story`, `rome figure scaeva`.
