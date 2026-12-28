"""Names of the seas, rivers, mountains, islands and countries of the drawn world "Mare Nostrum" (docs/projekte/mare-nostrum.md).

    python3 tools/world/landmarks.py [picture.png]        writes mare/lands.json and the names in the language files

Every one: id, ancient name, German, English, points (lon, lat) that belong to it, how far from them it reaches in blocks, weight on the great map
(3 = always, 2 = from near, 1 = only told when one gets there), and where its name stands there (indices of the points; default the middle one).
"""
import json
import os
import re
import sys

import numpy as np

import mare_nostrum as m

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
OUT = os.path.join(ROOT, "src/main/resources/data/rebuildrome/rebuildrome/mare")

SEAS = [
    ("mare_nostrum", "Mare Nostrum", "Mittelmeer", "Mediterranean Sea", [(18.3, 35.0), (5.2, 38.4)], 0, 3, (0, 1)),                                     # told before its parts
    ("atlantic", "Oceanus Atlanticus", "Atlantischer Ozean", "Atlantic Ocean", [(-9.6, 42.5), (-9.6, 40), (-9.2, 36.4), (-8.4, 34.8), (-9.8, 38)], 1500, 3, (1,)),
    ("biscay", "Sinus Aquitanicus", "Golf von Biskaya", "Bay of Biscay", [(-4.5, 44.6), (-3.5, 45.8), (-6.5, 45)], 1200, 2, (0,)),
    ("channel", "Mare Britannicum", "Ärmelkanal", "English Channel", [(-1.5, 50.2), (-3.5, 49.6), (1, 50.5)], 700, 2, (0,)),
    ("north_sea", "Mare Germanicum", "Nordsee", "North Sea", [(4.5, 53.8), (3, 52.8), (7, 54.4)], 900, 3, (0,)),
    ("suebicum", "Mare Suebicum", "Ostsee", "Baltic Sea", [(18.6, 54.35), (15.6, 54.4), (21, 54.5)], 700, 3, (0,)),
    ("persicus", "Sinus Persicus", "Persischer Golf", "Persian Gulf", [(44.1, 30.4)], 500, 3, None),
    ("gades", "Fretum Gaditanum", "Säulen des Herakles", "Pillars of Hercules", [(-5.55, 35.95)], 210, 2, None),
    ("hibericum", "Mare Hibericum", "Alboránmeer", "Alboran Sea", [(-3.3, 36), (-1.6, 36.2)], 700, 2, (0,)),
    ("balearicum", "Mare Balearicum", "Balearenmeer", "Balearic Sea", [(1.6, 40.2), (4.3, 41), (0.8, 38.9)], 600, 2, (0,)),
    ("gallicus", "Sinus Gallicus", "Gallischer Golf", "Gulf of the Gauls", [(4.2, 42.6)], 420, 2, None),
    ("ligusticum", "Mare Ligusticum", "Ligurisches Meer", "Ligurian Sea", [(8.6, 43.6), (7.6, 43.1)], 420, 2, (0,)),
    ("sardoum", "Mare Sardoum", "Sardisches Meer", "Sea of Sardinia", [(6.6, 40.2), (6.4, 38.7), (3.5, 38)], 900, 2, (0,)),
    ("tyrrhenum", "Mare Tyrrhenum", "Tyrrhenisches Meer", "Tyrrhenian Sea", [(11.9, 39.7), (11, 41), (13.6, 39), (12.6, 40.6), (10.4, 38.6)], 800, 3, (0,)),
    ("adriaticum", "Mare Adriaticum", "Adria", "Adriatic Sea", [(13.4, 44.6), (14.9, 43.3), (16.6, 42.4), (18.2, 41.7), (18.9, 40.8)], 500, 3, (1,)),
    ("ionium", "Mare Ionium", "Ionisches Meer", "Ionian Sea", [(18.6, 38.2), (19.6, 36.8), (17.3, 37), (17.6, 39.5)], 800, 3, (0,)),
    ("africum", "Mare Africum", "Afrikanisches Meer", "African Sea", [(12.2, 36.6), (12.8, 35), (15.5, 35)], 700, 2, (1,)),
    ("syrtis_minor", "Syrtis Minor", "Kleine Syrte", "Lesser Syrtis", [(11, 34.1)], 420, 2, None),
    ("syrtis_maior", "Syrtis Maior", "Große Syrte", "Greater Syrtis", [(18, 32), (16.8, 32.8)], 700, 2, (0,)),
    ("libycum", "Mare Libycum", "Libysches Meer", "Libyan Sea", [(22.5, 33.6), (25.5, 32.7), (20.5, 34.6)], 900, 2, (0,)),
    ("aegyptium", "Mare Aegyptium", "Ägyptisches Meer", "Egyptian Sea", [(29.5, 32.6), (28, 33.3), (31.8, 32.6)], 700, 2, (0,)),
    ("phoenicium", "Mare Phoenicium", "Phönizisches Meer", "Phoenician Sea", [(34.2, 33.4), (33.6, 32.2)], 700, 2, (0,)),
    ("cilicium", "Mare Cilicium", "Kilikisches Meer", "Cilician Sea", [(33.6, 36), (31.4, 36.2)], 500, 2, (0,)),
    ("aegaeum", "Mare Aegaeum", "Ägäis", "Aegean Sea", [(25, 38.6), (25.1, 37.2), (24.6, 39.8), (26.4, 36.4), (24, 36.6)], 600, 3, (0,)),
    ("creticum", "Mare Creticum", "Kretisches Meer", "Sea of Crete", [(24.8, 35.8), (26.4, 35.4)], 330, 1, (0,)),
    ("propontis", "Propontis", "Marmarameer", "Sea of Marmara", [(28, 40.7), (29, 40.8)], 300, 2, (0,)),
    ("pontus", "Pontus Euxinus", "Schwarzes Meer", "Black Sea", [(33.5, 43), (29.5, 43.2), (37.5, 43.3), (31, 45), (40.5, 42)], 1500, 3, (0,)),
    ("maeotis", "Palus Maeotis", "Asowsches Meer", "Sea of Azov", [(36.8, 46.1), (36.2, 46)], 420, 2, (0,)),
    ("arabicus", "Sinus Arabicus", "Rotes Meer", "Red Sea", [(34.4, 27.2), (33.1, 28.9), (36, 26), (34.8, 28.7)], 700, 3, (0,)),
]
RIVERS = dict(nil=("Nilus", "Nil", "Nile", 3), tiber=("Tiberis", "Tiber", "Tiber", 3), padus=("Padus", "Po", "Po", 3), rhodanus=("Rhodanus", "Rhone", "Rhône", 2), rhenus=("Rhenus", "Rhein", "Rhine", 3),
              danuvius=("Danuvius", "Donau", "Danube", 3), albis=("Albis", "Elbe", "Elbe", 2), borysthenes=("Borysthenes", "Dnepr", "Dnieper", 2), tyras=("Tyras", "Dnister", "Dniester", 2), tanais=("Tanais", "Don", "Don", 2),
              iberus=("Iberus", "Ebro", "Ebro", 2), baetis=("Baetis", "Guadalquivir", "Guadalquivir", 2), liger=("Liger", "Loire", "Loire", 2), sequana=("Sequana", "Seine", "Seine", 2), garumna=("Garumna", "Garonne", "Garonne", 2),
              savus=("Savus", "Save", "Sava", 2), hebrus=("Hebrus", "Mariza", "Maritsa", 2), drilon=("Drilon", "Drin", "Drin", 2), bagradas=("Bagradas", "Medjerda", "Medjerda", 2), orontes=("Orontes", "Orontes", "Orontes", 2),
              tigris=("Tigris", "Tigris", "Tigris", 2), tagus=("Tagus", "Tajo", "Tagus", 2), durius=("Durius", "Duero", "Douro", 2), arnus=("Arnus", "Arno", "Arno", 2), axius=("Axius", "Axios", "Axios", 2),
              halys=("Halys", "Halys", "Halys", 2), maeander=("Maeander", "Mäander", "Maeander", 2), iordanes=("Iordanes", "Jordan", "Jordan", 2), viadrus=("Viadrus", "Oder", "Oder", 2), vistula=("Vistula", "Weichsel", "Vistula", 2),
              tamesis=("Tamesis", "Themse", "Thames", 2), hypanis=("Hypanis", "Südlicher Bug", "Southern Bug", 2), phasis=("Phasis", "Rioni", "Rioni", 2), tisia=("Tisia", "Theiß", "Tisza", 2), anas=("Anas", "Guadiana", "Guadiana", 2),
              euphrates=("Euphrates", "Euphrat", "Euphrates", 3))
LAKES = [("lemannus", "Lacus Lemannus", "Genfer See", "Lake Geneva"), ("brigantinus", "Lacus Brigantinus", "Bodensee", "Lake Constance"), ("benacus", "Lacus Benacus", "Gardasee", "Lake Garda"), ("pelso", "Lacus Pelso", "Plattensee", "Lake Balaton"),
         ("volsiniensis", "Lacus Volsiniensis", "Bolsenasee", "Lake Bolsena"), ("lychnitis", "Lacus Lychnitis", "Ohridsee", "Lake Ohrid"), ("mortuum", "Mare Mortuum", "Totes Meer", "Dead Sea"), ("labeatis", "Lacus Labeatis", "Skutarisee", "Lake Skadar")]
# id, names, a point on its ridge (not a number in the list: ranges are added now and then), reach, weight
MOUNTAINS = [
    ("alpes", "Alpes", "Alpen", "Alps", (7.5, 46.0), 330, 3), ("apenninus", "Apenninus Mons", "Apennin", "Apennines", (13.2, 42.7), 210, 3), ("pyrenaei", "Pyrenaei Montes", "Pyrenäen", "Pyrenees", (0.4, 42.7), 240, 3),
    ("dinarici", "Montes Illyrici", "Illyrische Berge", "Illyrian Mountains", (18.4, 43.2), 260, 2), ("olympus", "Olympus", "Olymp", "Mount Olympus", (22.4, 40.0), 130, 2), ("haemus", "Haemus Mons", "Haimos", "Haemus Mountains", (24.8, 42.75), 220, 2),
    ("carpates", "Montes Carpatici", "Karpaten", "Carpathians", (24.0, 48.2), 300, 3), ("cebenna", "Mons Cebenna", "Cevennen", "Cévennes", (3.8, 44.4), 270, 2), ("vosegus", "Vosegus Mons", "Vogesen", "Vosges", (6.9, 47.6), 160, 2),
    ("hercynia", "Hercynia Silva", "Herkynischer Wald", "Hercynian Forest", (13.0, 50.4), 230, 2), ("abnoba", "Mons Abnoba", "Schwarzwald", "Black Forest", (8.2, 48.6), 190, 2), ("atlas", "Atlas Mons", "Atlas", "Atlas Mountains", (3.2, 35.0), 330, 3),
    ("carpetani", "Montes Carpetani", "Kastilische Berge", "Castilian Mountains", (-3.4, 41.0), 280, 2), ("solorius", "Mons Solorius", "Sierra Nevada", "Sierra Nevada", (-2.4, 37.3), 200, 2), ("cantabri", "Montes Cantabrici", "Kantabrische Berge", "Cantabrian Mountains", (-4.0, 43.1), 230, 2),
    ("taurus", "Taurus Mons", "Taurus", "Taurus Mountains", (35.0, 37.6), 300, 3), ("paryadres", "Paryadres Mons", "Pontische Berge", "Pontic Mountains", (35.5, 40.9), 240, 2), ("caucasus", "Caucasus Mons", "Kaukasus", "Caucasus", (43.0, 43.0), 300, 3),
    ("libanus", "Libanus Mons", "Libanon", "Mount Lebanon", (36.2, 34.6), 120, 2), ("sinai", "Mons Sinai", "Sinai", "Mount Sinai", (34.4, 29.4), 130, 2), ("ida", "Ida Mons", "Ida-Gebirge", "Mount Ida", (24.3, 34.75), 90, 1), ("troodos", "Olympus Cyprius", "Troodos", "Troodos", (33.1, 34.85), 90, 1), ("taygetus", "Taygetus Mons", "Taygetos", "Taygetus", (22.35, 36.6), 90, 2),
]
ISLANDS = [("sicilia", "Sicilia", "Sizilien", "Sicily", (14, 37.2), 480), ("sardinia", "Sardinia", "Sardinien", "Sardinia", (9.05, 39.9), 420), ("corsica", "Corsica", "Korsika", "Corsica", (9.1, 42.2), 270), ("creta", "Creta", "Kreta", "Crete", (24.2, 34.75), 380),
           ("cyprus", "Cyprus", "Zypern", "Cyprus", (33.1, 34.95), 330), ("baliares", "Baliares Insulae", "Balearen", "Balearic Islands", (2.95, 39.6), 210), ("melita", "Melita", "Malta", "Malta", (14.4, 35.9), 200), ("rhodus", "Rhodus", "Rhodos", "Rhodes", (27.95, 35.4), 330)]
LANDS = [
    ("latium", "Latium", "Latium", "Latium", [(12.9, 41.75)], 330), ("etruria", "Etruria", "Etrurien", "Etruria", [(11.3, 43)], 300), ("campania", "Campania", "Kampanien", "Campania", [(14.5, 40.9)], 280), ("apulia", "Apulia", "Apulien", "Apulia", [(16.4, 40.9), (17.7, 40.5)], 260),
    ("bruttium", "Bruttium", "Kalabrien", "Calabria", [(16.4, 39.2), (16.1, 38.3)], 220), ("cisalpina", "Gallia Cisalpina", "Poebene", "Po Valley", [(8.6, 45.2), (10.6, 45.1), (12.1, 45.3)], 300),
    ("baetica", "Hispania Baetica", "Andalusien", "Andalusia", [(-5.4, 37.6)], 420), ("celtiberia", "Celtiberia", "Keltiberien", "Celtiberia", [(-2.2, 41.2), (-3.6, 39.4)], 520), ("lusitania", "Lusitania", "Lusitanien", "Lusitania", [(-7.8, 39.6), (-7.9, 41.6)], 500),
    ("tarraconensis", "Hispania Tarraconensis", "Tarraconensis", "Tarraconensis", [(0.6, 41.3), (-0.6, 39.2)], 330), ("narbonensis", "Gallia Narbonensis", "Provence", "Provence", [(5.6, 43.7), (3, 43.5)], 330), ("aquitania", "Aquitania", "Aquitanien", "Aquitaine", [(0.2, 44.4), (0, 46)], 420),
    ("gallia", "Gallia Celtica", "Gallien", "Gaul", [(3, 47.2), (4.6, 46.8), (0.2, 48)], 560), ("belgica", "Gallia Belgica", "Belgien", "Belgica", [(3.6, 50), (5.6, 49.8)], 420), ("britannia", "Britannia", "Britannien", "Britannia", [(-0.5, 51.8), (-2.5, 51.8), (-3.5, 53)], 600),
    ("germania", "Germania Magna", "Germanien", "Germania", [(9.8, 51), (12, 52), (9, 52.6)], 640), ("raetia", "Raetia", "Rätien", "Raetia", [(10.6, 48.1)], 330), ("noricum", "Noricum", "Noricum", "Noricum", [(14.2, 48)], 330), ("pannonia", "Pannonia", "Pannonien", "Pannonia", [(17.4, 46.6), (18.6, 47.4), (20.3, 46.8)], 420),
    ("dalmatia", "Dalmatia", "Dalmatien", "Dalmatia", [(16.2, 43.8), (18.8, 42.4)], 260), ("illyricum", "Illyricum", "Illyrien", "Illyria", [(17.6, 44.6), (20, 43.8)], 380), ("dacia", "Dacia", "Dakien", "Dacia", [(23.6, 46.6), (24.6, 44.6)], 480),
    ("thracia", "Thracia", "Thrakien", "Thrace", [(25.4, 42), (27.4, 41.4)], 420), ("macedonia", "Macedonia", "Makedonien", "Macedonia", [(22.3, 41), (23.6, 40.8)], 280), ("thessalia", "Thessalia", "Thessalien", "Thessaly", [(22.2, 39.5)], 220), ("epirus", "Epirus", "Epirus", "Epirus", [(20.6, 39.6)], 220),
    ("attica", "Attica", "Attika", "Attica", [(23.8, 38)], 260), ("peloponnesus", "Peloponnesus", "Peloponnes", "Peloponnese", [(22.2, 37.5)], 330), ("ionia", "Ionia", "Ionien", "Ionia", [(28, 38.2)], 330), ("phrygia", "Phrygia", "Phrygien", "Phrygia", [(30.6, 38.8)], 330),
    ("bithynia", "Bithynia", "Bithynien", "Bithynia", [(30.2, 40.4)], 300), ("lycia", "Lycia", "Lykien", "Lycia", [(29.8, 36.8)], 200), ("galatia", "Galatia", "Galatien", "Galatia", [(33, 39.7)], 340), ("cappadocia", "Cappadocia", "Kappadokien", "Cappadocia", [(35.6, 38.9)], 420), ("cilicia", "Cilicia", "Kilikien", "Cilicia", [(35.2, 37)], 220),
    ("syria", "Syria", "Syrien", "Syria", [(37, 35.6), (38.5, 34.5)], 420), ("phoenice", "Phoenice", "Phönizien", "Phoenicia", [(35.7, 33.9)], 200), ("iudaea", "Iudaea", "Judäa", "Judaea", [(35, 31.8)], 250), ("arabia", "Arabia Deserta", "Arabische Wüste", "Arabian Desert", [(38, 30.5), (41, 32), (37, 28)], 700),
    ("delta", "Delta Aegypti", "Nildelta", "Nile Delta", [(31.1, 31)], 280), ("aegyptus", "Aegyptus Superior", "Oberägypten", "Upper Egypt", [(31.2, 28.6), (31.2, 26.8)], 330), ("libycum_desertum", "Desertum Libycum", "Libysche Wüste", "Libyan Desert", [(27, 28.6), (23, 29), (28.5, 30.2)], 760),
    ("cyrenaica", "Cyrenaica", "Kyrenaika", "Cyrenaica", [(21.6, 32.5)], 360), ("tripolitana", "Tripolitana", "Tripolitanien", "Tripolitania", [(13.4, 32.4)], 380), ("africa", "Africa Proconsularis", "Africa", "Africa", [(9.8, 36), (10, 36.9)], 380), ("numidia", "Numidia", "Numidien", "Numidia", [(6.4, 36.4)], 380),
    ("mauretania", "Mauretania", "Mauretanien", "Mauretania", [(1, 35.8), (-3, 34.8), (-6, 34)], 460), ("sahara", "Desertum Africae", "Sahara", "Sahara", [(3, 31), (9, 30.6), (15, 29.6), (-2, 31)], 900), ("scythia", "Scythia", "Skythien", "Scythia", [(33, 47.4), (36, 48.2), (30, 47.4)], 620),
    ("sarmatia", "Sarmatia", "Sarmatien", "Sarmatia", [(41, 47.6), (42, 50), (40, 45.6)], 700), ("taurica", "Chersonesus Taurica", "Krim", "Crimea", [(34.2, 45.3)], 280), ("colchis", "Colchis", "Kolchis", "Colchis", [(42, 42.2)], 260),
]
VOLCANOES = [("vesuvius", "Vesuvius Mons", "Vesuv", "Vesuvius"), ("aetna", "Aetna Mons", "Ätna", "Etna"), ("strongyle", "Strongyle", "Stromboli", "Stromboli")]
ROCKS = [("calpe", "Calpe Mons", "Fels von Gibraltar", "Rock of Gibraltar"), ("abila", "Abila Mons", "Dschebel Musa", "Jebel Musa"), ("meteora", "Meteora", "Meteora", "Meteora")]
GORGES = [("porta_ferrea", "Porta Ferrea", "Eisernes Tor", "Iron Gates"), ("vallis_rheni", "Vallis Rheni", "Rheinschlucht", "Rhine Gorge")]
OASES = [("ammonium", "Ammonium", "Oase Siwa", "Siwa Oasis")]          # the first of those on the map


def at(p):
    return int(round(float(m.bx(p[0])))) - m.ORIGIN[0], int(round(float(m.bz(p[1])))) - m.ORIGIN[1]


def course(line, every=70):
    """Points along a line, close enough together that the nearest of them tells how far away the line is."""
    out = [line[0]]
    for a, b in zip(line, line[1:]):
        (x0, z0), (x1, z1) = at(a), at(b)
        n = max(1, int(np.hypot(x1 - x0, z1 - z0) / every))
        out += [(a[0] + (b[0] - a[0]) * k / n, a[1] + (b[1] - a[1]) * k / n) for k in range(1, n + 1)]
    return out


def lands():
    out = []

    def add(id_, kind, latin, pts, reach, weight, labels=None):
        xz = [at(p) for p in pts]
        inside = [i for i, (x, z) in enumerate(xz) if -m.ORIGIN[0] + 60 < x < m.W * m.PX - m.ORIGIN[0] - 60 and -m.ORIGIN[1] + 60 < z < m.H * m.PX - m.ORIGIN[1] - 60]
        labels = [i for i in (labels if labels is not None else (len(pts) // 2,)) if i in inside] or inside[len(inside) // 2:len(inside) // 2 + 1]
        out.append(dict(id=id_, kind=kind, latin=latin, reach=reach, weight=weight, at=[v for p in xz for v in p], labels=labels))

    for id_, latin, _, _, pts, reach, weight, labels in SEAS:
        add(id_, "sea", latin, pts, reach, weight, labels)
    for id_, (latin, _, _, weight) in RIVERS.items():
        pts, labels = [], []
        for n, _, line in m.RIVERS:
            if n == id_:
                c = course(line)
                if not pts:                                              # the name stands along its first arm, on long rivers more than once
                    labels = [len(c) // 2] if len(c) < 22 else [len(c) // 4, 3 * len(c) // 4]
                pts += c
        add(id_, "river", latin, pts, 130, weight, labels)
    for (id_, latin, _, _), (lon, lat, a, b) in zip(LAKES, m.LAKES):
        add(id_, "lake", latin, [(lon, lat)], max(a, b) + 30, 2)
    for id_, latin, _, _, on, reach, weight in MOUNTAINS:
        ranges = [ridge for _, ridge in m.MOUNTAINS if on in ridge]
        assert len(ranges) == 1, id_
        c = course(ranges[0], 90)
        add(id_, "mountain", latin, c, reach, weight, [len(c) // 2] if len(c) < 20 or weight < 3 else [len(c) // 3, 4 * len(c) // 5])
    for (id_, latin, _, _), v in zip(VOLCANOES, m.VOLCANOES):
        add(id_, "volcano", latin, [(v[1], v[2])], v[4], 2)
    for id_, latin, _, _ in ROCKS:
        pts = [c for c in m.CRAGS if c[0] == id_]
        add(id_, "rock", latin, [(c[1], c[2]) for c in pts], max(max(c[4], c[5]) for c in pts) + 25, 2, (0,))
    known = {g["id"]: g for g in json.load(open(os.path.join(OUT, "places.json"), encoding="utf-8"))["gorges"]}
    for id_, latin, _, _ in GORGES:
        g = known[id_]
        out.append(dict(id=id_, kind="gorge", latin=latin, reach=g["half"], weight=2, at=[g["x"], g["z"]], labels=[0]))
    for (id_, latin, _, _), (lon, lat, r) in zip(OASES, m.OASES[:1]):
        add(id_, "oasis", latin, [(lon, lat)], r + 20, 2)
    for id_, latin, _, _, p, reach in ISLANDS:
        add(id_, "island", latin, [p], reach, 2)
    for id_, latin, _, _, pts, reach in LANDS:
        add(id_, "land", latin, pts, reach, 1)
    return out


def names():
    n = {}
    for id_, _, de, en, *_ in SEAS + LAKES + MOUNTAINS + VOLCANOES + ROCKS + GORGES + OASES + ISLANDS + LANDS:
        assert id_ not in n, id_
        n[id_] = de, en
    for id_, (_, de, en, _) in RIVERS.items():
        assert id_ not in n, id_
        n[id_] = de, en
    return n


def write_names():
    for f, k in (("de_de", 0), ("en_us", 1)):
        p = os.path.join(ROOT, f"src/main/resources/assets/rebuildrome/lang/{f}.json")
        s = open(p, encoding="utf-8").read()
        s = re.sub(r',\n  "rebuildrome\.mare\.land\.[a-z_]+": "[^"]*"', "", s)
        s = s.rstrip()[:-1].rstrip() + "".join(f',\n  "rebuildrome.mare.land.{i}": {json.dumps(v[k], ensure_ascii=False)}' for i, v in sorted(names().items())) + "\n}\n"
        json.loads(s)
        open(p, "w", encoding="utf-8").write(s)


if __name__ == "__main__":
    all_ = lands()
    with open(os.path.join(OUT, "lands.json"), "w", encoding="utf-8") as f:
        f.write("[\n " + ",\n ".join(json.dumps(x, ensure_ascii=False) for x in all_) + "\n]\n")
    write_names()
    print(len(all_), "names")
