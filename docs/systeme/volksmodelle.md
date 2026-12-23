# Volksmodelle: Gesichter, Haare und Kleidung

Finn (23.12.): „Kannst du die Soldaten auch mit den Modellen der jeweiligen Nationen ersetzen? Aktuell haben die ja die Standard-Villager-Modelle.“
und „Vergiss bei den neuen Figuren nicht meine Bodyguards.“

Alle Soldaten sind Menschen ihres Volks statt Dorfbewohner, dazu die Händler der Städte und Karawanen. Zwölf Gruppen mit je acht Gesichtern:

| Gruppe | Woran man sie erkennt |
|---|---|
| `roman` | rasiert, kurzes Haar, rote Tunika, Halstuch, Caligae |
| `greek` | gelockter Bart, Chiton mit Webkante, manche mit freier Schulter |
| `gallic` | langes helles Haar, hängender Schnurrbart, Karomuster, Torques, manche mit blauer Bemalung |
| `germanic` | Vollbart, Suebenknoten oder lange Haare, Fell um die Schultern, Wadenbinden |
| `thracian` | rötliches Haar, Fuchsfellmütze oder phrygische Mütze, Tätowierungen, Fellstiefel |
| `scythian` | Spitzmütze, Kaftan mit Goldplättchen, gemusterte Hosen |
| `illyrian` | runde Filzkappe, Tunika mit Fransen |
| `carthaginian` | gelockter Bart ohne Schnurrbart, Purpur und Ocker, Ohrringe; Numider mit Zöpfen |
| `egyptian` | Leinenschurz, breiter Halskragen, gestreiftes Kopftuch oder kahl, Kajal |
| `bandit` | geflickte Kleidung, Kapuze oder Kopftuch, Augenklappe |
| `gladiator` | Lendenschurz, breiter Gürtel, Narben |
| `guard` | Leibwache: weiße Tunika mit Gold und Purpur, Armreife |

- **Jeder behält sein Gesicht** (aus der UUID). Leibwächter haben ein festes Gesicht je Spieler und Aufgabe, auch nach einer Verwundung und im Gefolge-Menü.
- Rüstung, Waffen, Formationen und Banner bleiben, wie sie sind.

## Technik
- `people/People`: Volk aus den Marken, die jeder ohnehin trägt (Kultur der Einheit, Räuberlager, Händler, Gladiator, Leibwächter). Nach dem Erscheinen am
  Ende des Ticks bestimmt und als Attachment `rebuildrome:people` an die Clients geschickt, nichts wird gespeichert.
- `client/people/PersonModel`: normaler Menschenkörper (`HumanoidModel`, darum passen Rüstung und Haltungen) mit Tunika, Bart, langem Haar, Knoten, Mütze.
  Was die Textur leer lässt, ist unsichtbar. Mützen verschwinden unter einem Helm.
- `integration/recruits/client/SoldierRenderer`: erbt vom Menschen-Renderer der Rekruten-Mod und tauscht Modell und Texturen. Unsere Mod lädt danach, also gilt
  unsere Anmeldung. Die Einstellung „look like villagers“ der Rekruten-Mod spielt keine Rolle mehr.
- `client/people/MerchantRenderer`: nur Händler dieser Mod; gewöhnliche fahrende Händler bleiben.
- Texturen: `python3 tools/peoples.py --sheet vorschau.png` (128×64, alles selbst gezeichnet).

**Neues Volk:** Funktion in `tools/peoples.py`, Name in `PEOPLES` und in `People.LOOKS`. Ohne eigene Gesichter sieht es römisch aus.

**Prüfen:** GameTest `everybody_has_the_face_of_his_people`; Konsole `people faces|units|traders <gruppe> [abstand]`.
