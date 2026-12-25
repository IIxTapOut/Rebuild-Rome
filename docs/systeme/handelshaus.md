# Handelshaus am Tiber

Ware kaufen, verkaufen und zwischen Rom und der eigenen Stadt verschicken (Konzept: `konzept/rom-und-reich.md`, Baustein 1). Herrin des Hauses ist Decima Aurelia (`roemer.md`).
Öffnen: Aurelia ansprechen, `/rom handel`, Knopf „Handel“ im Kalender, Knopf „Rom“ am eigenen Marktplatz oder Zeile in der Schreibstube. Es geht in Rom und in der eigenen Stadt.

## Preise
- 14 Waren, gehandelt in **Lasten** (`data/rebuildrome/rebuildrome/exchange/wares.json`: Gegenstand, Stück je Last, üblicher Preis, Unruhe, wofür gefragt, welche Völker liefern). Neue Waren brauchen nur einen Eintrag und `rebuildrome.trade.ware.<id>`.
- Preis = üblicher Preis × e^(Laune + Bedarf − Überfluss) (`TradeRules`):
  - **Laune** wandert täglich ein wenig und kehrt immer zurück.
  - **Bedarf** steigt bei Krieg mit einem Volk, das die Ware liefert, bei Kriegen überhaupt (Eisen, Leder, Kupfer), bei Hunger nach dem Ereignis mit dem Getreideschiff, vor Spielen und Rennen (Fisch, Honig, Beeren) und vor Opfern (Wachs).
  - **Überfluss** entsteht durch eigene Verkäufe: jede Last drückt den Preis um rund 5 %, jeden Tag verschwindet gut ein Viertel davon.
- Die Seite zeigt den Verlauf der letzten zwölf Tage und nennt den Grund für einen auffälligen Preis.
- Kaufen kostet 18 % Aufschlag, am Markttag 9 %, für Freunde Aurelias 5 % weniger. Sofort kaufen und verkaufen bringt nie Gewinn, und Ware vom eigenen Marktplatz lohnt sich an gewöhnlichen Tagen nicht (`TradeRulesTest`).

## Lager und Fracht
- Lager in Rom für 8 Lasten, durch Mieten 20, 40, 80.
- **Maultierzüge** mit bis zu 24 Lasten zwischen Rom und der eigenen Stadt, höchstens drei zugleich. Sie sind echte Karawanen (`trade/caravan`, Feld `owner`): Sie brauchen Zeit, nehmen fertige Straßen, erscheinen in der Nähe
  eines Spielers auf dem Weg und lassen sich begleiten.
- Ware kommt aus Staatsspeicher und Lagerhaus der Stadt und geht in den Staatsspeicher. Lagerhäuser in ungeladenen Gegenden werden dafür kurz geladen (`ColonyAccess.wake`).
- **Räuber** überfallen Züge nur an echten Lagern am Weg (45 % ohne Bewacher, jeder Bewacher senkt das um knapp die Hälfte, bis vier). Wer das Lager aushebt oder den Zug begleitet, ist sicher.
- Ist das Lager in Rom voll, verkauft der Schreiber den Rest sofort; die Denare gibt es beim nächsten Besuch.

## Aufträge
Bis zu drei Angebote (vier für Freunde Aurelias), alle zwei Tage neue. Kunden sind die Menschen mit Namen und das Getreideamt, jeder mit Waren, die zu ihm passen. Bezahlt wird 35 bis 65 % über dem üblichen Preis, dazu Ansehen beim Kunden
(beim Getreideamt Gunst der Popularen). Höchstens zwei zugleich; wer eine Frist verpasst, verliert Ansehen.

## Einstellungen
`rome.trade`: Verdienst, 0 schließt das Haus. Im Spiel: Einstellungen → „Rom und Senat …“. Der Preisregler wirkt mit, sonst ließe sich zwischen eigenem Markt und Rom im Kreis verdienen.

## Tests
Unit `TradeRulesTest` (Preise, Tagesverdienst, Marktplatz), GameTest `TradeGameTests` (Verkauf, Kauf, Räume, Züge hin und zurück, Speichern, Räuber, Kunde, 60 Tage Preise). Konsole: `rome trade`, `trade <Seite> <Ware> <Ladung>`, `trade act …`, `trade day`,
`trade city`.
