# ADR-0001: Minecraft 1.21.1 mit NeoForge

**Status:** angenommen · **Datum:** 2026-12-20

## Kontext
Das Konzept steht auf drei Säulen: MineColonies (Stadt), Villager Recruits (Armee/Diplomatie) und
Epic Knights + Antique Legacy (Ausrüstung). Wir brauchen eine Version, auf der alle offiziell gepflegt werden.

## Geprüfte Optionen (Stand Dez 2026)
| Version | MineColonies | Recruits | Epic Knights + Antique Legacy | Bewertung |
|---|---|---|---|---|
| **1.21.1 NeoForge** | ✅ offiziell, aktiv (1.1.1448) | ✅ 1.15.2 | ✅ | **alle Kern-Mods vorhanden** |
| 1.20.1 Forge | ✅ | ✅ (+ Villager Workers) | ✅ | älter, Forge stagniert, neuere Mods fehlen |
| 26.x NeoForge | ❌ nur inoffizieller Fabric-Port | ❌ | ✅ Epic Knights | Kern fehlt |

1.21.1 ist laut NeoForged die mit Abstand meistgenutzte NeoForge-Version (16 000+ Mods).

## Entscheidung
Minecraft **1.21.1**, **NeoForge 21.1.x**, **Java 21**, Build mit **ModDevGradle**.

## Folgen
- Kein Villager Workers (nur 1.20.1) – Wirtschaft macht MineColonies.
- Ein Umstieg auf 26.x ist erst sinnvoll, wenn MineColonies und Recruits offiziell portiert sind.
