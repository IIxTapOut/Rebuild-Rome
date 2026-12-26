# Menschen mit Namen

Finn (25.12.2026, 10:43 und 11:01): Rom soll Tiefe haben und in die anderen Systeme greifen. Baustein A aus `../konzept/rom-und-reich.md`.

## Was der Spieler erlebt
Zwölf Römer haben Namen, Gesicht, Meinung und Gedächtnis (`rome/figures/Figure`). Man trifft sie morgens, mittags und abends an festen Orten, nachts sind sie zu Hause, während einer Sitzung in der Curia.
Der Name steht über dem Kopf. Rechtsklick öffnet ihre Seite, `/rom leute` (oder „Menschen“ im Kalender) zeigt alle. Klick auf jemanden in der Nähe lässt ihn eine Minute leuchten.

| Wer | Partei, Stimmen | Besonderes |
|---|---|---|
| Lucius Cornelius Varro, Feldherr | Militares, 16 | kann Rivale werden, Fürsprache |
| Quintus Fabius Rullus, alte Familie | Optimaten, 18 | Fürsprache |
| Titus Sempronius Gallus, Volkstribun | Popularen, 16 | kann Rivale werden, Fürsprache |
| Gnaeus Domitius Corvus, Geldverleiher | Optimaten, 10 | kann Rivale werden, Darlehen |
| Marcus Valerius Messalla, alter Konsul | Militares, 10 | Rat bringt Ruhm |
| Publius Tullius Naso, Anwalt | Popularen, 8 | Rede: 10 bis 14 Stimmen für die nächste Abstimmung |
| Livia Livilla, Gastgeberin | Optimaten, 8 | Gastmahl: alle Senatoren +4 |
| Decima Aurelia, Händlerin | – | billige Kiste vom Schiff, öffnet das Handelshaus (`handelshaus.md`) |
| Cassius Scaeva, Veteran | – | wird Schildwächter, wenn man seinen Schild auslöst (`leibwache.md`) |
| Siccius Dentatus, Sieger in 120 Schlachten | – | wird Schwertwächter, wenn man ihn im Kolosseum besiegt (`leibwache.md`) |
| Sextus Brocchus, Lanista | – | öffnet die Laufbahn als Gladiator, verkauft die Gladiatorenschule (`gladiatorenschule.md`) |
| Cornelia Maxima, Vestalin | – | Segen für einen Tag |
| Apollonios von Tralleis, Baumeister | – | Haus auf dem Palatin 10 oder 20 % billiger, setzt Denkmäler (`spuren.md`) |
| Syrus, Wirt | – | zeigt für Geld ein ungeöffnetes Grab, öffnet die Schenke (`orte.md`) |

- **Verhältnis** von −100 bis 100 (`FigureRules`): Freund ab 40, Feind ab −35. Plaudern +2 am Tag, Geldgeschenk alle zwei Tage, das Lieblingsgeschenk zählt mehr (was jemand mag, erfährt man beim Plaudern),
  Essen im eigenen Haus +17 (braucht den Speisesaal). Je besser man sich kennt, desto weniger bringt ein Geschenk.
- **Gedächtnis:** Die letzten vier Dinge stehen im Hinweis auf der Seite. Taten, die der Senat zählt, freuen oder ärgern auch sie.
- **Im Senat:** Freunde bringen Stimmen, Feinde kosten welche (alle zusammen höchstens etwa 60 von 300). Wer sein Wort gibt, stimmt mit allen Freunden. Die Zeile steht im Senatsmenü.
- **Plaudern** sagt immer etwas Wahres: Stand der Abstimmung, Stärke des Rivalen, was jemand mag, was morgen ist, Neues aus der Chronik.

## Der Rivale
Einer der drei Ehrgeizigen (nach dem Startwert der Welt) will dieselben Ämter. Er tritt bei Wahlen an und kostet Stimmen (`FigureRules.against`), steigt selbst auf, höchstens ein Amt über den Spieler, und verklagt ihn
(`ereignisse.md`). Man kann ihm den Verzicht abkaufen, ihn schwächen oder zum Freund machen. Sein Name ist rot. Ist es Varro, führt er im Bürgerkrieg seine Legion gegen dich (`buergerkrieg.md`).

## Technik
- `FigureState` (gespeichert je Spieler), `FigureService` (wo sie sind, Seiten, Stimmen, Tage), `Favours` (alles, was man auf einer Seite tun kann), `client/FigureScreen`, `client/Portrait`.
- In den Straßen führt sie `life/Regulars`: dieselben leichten Figuren wie die Passanten. `Place.regulars` liefert Name, Aussehen und Gebäude, sie suchen sich dort einen freien Platz und gehen zu Fuß zum nächsten.
- Texte: `rebuildrome.figure.<id>.*`, `rebuildrome.memory.*`.

## Einstellungen
`rome.figures` (Schalter „Menschen mit Namen“), `rome.rival` (Regler „Stärke des Rivalen“, 0 = keiner).

## Prüfen
Unit `AffairTest`, GameTest `FigureGameTests`. Konsole: `rome people`, `rome figure <id> [wahl]`.
