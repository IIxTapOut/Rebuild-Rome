# Probespiel – Anleitung für Finn

**Paket:** `RebuildRome-0.1.0.mrpack` (wird von der KI mit `python3 tools/build_mrpack.py` gebaut und im Chat geschickt)

## Installation (Modrinth App)
1. Modrinth App öffnen → links **„+“ (Instanz erstellen)** → **„Aus Datei importieren“** → die `.mrpack` wählen.
2. In den Instanz-Einstellungen **Arbeitsspeicher auf 6–8 GB** stellen.
3. Starten. Der erste Start dauert etwas länger.

## Erste Welt
- **Neue Welt → Weltoptionen: „Cheats erlauben: AN“** (für die Testbefehle). Welttyp normal lassen – Tectonic und
  Nature's Spirit sind automatisch aktiv (mit unserem Rebuild-Rome-Profil).
- Normale Minecraft-Dörfer und Plünderer-Außenposten gibt es absichtlich nicht.

## Was du ausprobieren kannst
1. **Griechisches Dorf direkt ansehen:** `/rebuildrome settlement found greek 2` – baut ein Dorf ca. 90 Blöcke vor dir
   (Blickrichtung). Dauert ein paar Sekunden. `/rebuildrome settlement list` zeigt alle Siedlungen.
2. **Erkunden:** In Zypressenfeldern, Chaparral, Strauchland, an Küsten und in Savannen entstehen griechische Dörfer von
   selbst, sobald du auf ca. 150 Blöcke herankommst (nicht im Umkreis von 400 Blöcken um den Spawn). Im Chat erscheint dann
   „… ist in der Nähe entstanden“.
3. **Auf der Agora:** Hopliten & Peltasten mit Antike-Rüstung (Recruits-Fraktion des Dorfs). Recruits-Menü → Fraktionen.
4. **Eigene Stadt (MineColonies):** Supply Camp/Ship → Rathaus setzen; im Build-Tool den Stil **„Byzantine“** wählen.
   Achte darauf, ob nach jedem fertigen Bau/Upgrade das **Gelände drumherum sanft angeglichen** wird.
5. **Gelände:** Fühlt sich die Welt mit Tectonic gut an? Zu viele/zu hohe Berge? Zu weite Wege?

## Worauf ich Feedback brauche
- Gefallen dir die Dörfer im echten Spiel (Größe, Dichte, Straßen, Agora)?
- Wirkt irgendetwas unnatürlich (schwebende Blöcke, Erdwände, abgeschnittene Bäume)? → Screenshot + Koordinaten (F3).
- Gelände/Biome: passt das Mittelmeer-Gefühl? Abstände ok?
- Performance (FPS) auf deinem PC.
- Abstürze: `crash-reports/` bzw. `logs/latest.log` aus dem Instanz-Ordner schicken.

## Bekannte Einschränkungen (0.1.0)
- Gebäude im Dorf sind noch nicht zur Straße ausgerichtet (Eingang kann hinten sein).
- Soldaten stehen nur auf der Agora (keine Patrouillen); keine Reiter.
- Dorf „wächst“ beim Annähern sichtbar in die Welt (wird später schon bei der Weltgenerierung gebaut).
- Gallier/Germanen haben noch keine Bauplan-Sammlung (M7) – nur Griechen entstehen.
- Siedlungen halten noch keinen Abstand zu deiner eigenen Kolonie (nur zum Spawn).
- Stadtstufen, Handel, Diplomatie mit dem Spieler: noch nicht (M4–M6).
