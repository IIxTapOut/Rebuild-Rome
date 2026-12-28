"""The plans themselves, see towns.py. Each city has a thought of its own, written above it."""



def TOWNS(T, ACROPOLIS, PIRAEUS, COLOSSUS, PORTUS, ALEXANDRIA, SYRACUSE):
    return [
        # ------------------------------------------------------------------ Romans
        # A rich country town under the mountain: forum with temple and mint, two theatres in the south, the arena in the far corner, gardens behind every house.
        T("pompeji", "Pompeji", "roman", 95,
          """forum / exedra lacus exedra | temple +2 moneta / garden shrine garden
             thermae | domus domus""",
          """basilica curia / garden shrine garden | fountain / insula
             insula*3 / insula*3 | park / casa""",
          """theatre / nymphaeum roses | bar inn / baker*2
             insula*3 / casa*3 garden""",
          """domus*2 roses / garden lacus garden | school / casa
             arena | park / insula""",
          dict(insula=6, casa=8, casab=6, domus=2, smith=1), dict(lacus=3, shrine=4, garden=4), dict(villa=2, farm=1, kiln=1), along=3, style="rome", rich=True),
        # The harbour of Rome: granaries in long rows, the square of the shippers with its garden, tall tenements, baths for the dockers.
        T("ostia", "Ostia", "roman", 78,
          """forum | temple lacus
             store*2 / insula*3""",
          """mercatus / lacus exedra | thermae
             insula*2 bar / insula*2 baker | fountain""",
          """theatre | inn / garden
             insula*3 / casa*3 | roses / garden""",
          """castra bar / garden*3 | domus
             insula*3 / insula*3""",
          dict(insula=6, casa=6, casab=4, joiner=1), dict(lacus=2, shrine=3, garden=3), dict(quay=2, farm=1), along=3, style="rome", rich=True, wonder=PORTUS),
        # Gate to the Alps: soldiers in the west, scholars and a hospital in the east, the great market hall beside the forum.
        T("mediolanum", "Mediolanum", "roman", 82,
          """forum | curia / shrine lacus
             temple | library / garden shrine""",
          """basilica lacus | hospital / garden
             thermae | park / insula""",
          """castra*2 / store*2
             insula*3 / casa*3 garden""",
          """macellum | domus / exedra
             insula*2 bar / baker joiner insula""",
          dict(insula=5, casa=8, casab=6, smith=1, mason=1), dict(lacus=2, shrine=3, garden=4, roses=1), dict(farm=2, pasture=1), along=2, rich=True),
        # ------------------------------------------------------------------ Greeks
        # Mother of the arts: the agora with the painted stoa west of the crossing, from there the way of the procession up to the Acropolis, whose rock fills
        # the whole north-east; under it the theatre of Dionysos, behind the palace the grove of the Academy and the gymnasion.
        T("athenai", "Athenai", "greek", 172,
          """agora / exedra altar exedra | stoa / library villa
             hall grove | bath asklepieion / olive*3 krene olive*2
             house*4 / house*4""",
          """acropolis | palace / gym ; grove ; krene exedra""",
          """villa grove / villa*2 | tavern school / house*2
             house*2 / house*2 | olives / olives | house*2 / bakery smithy""",
          """theatre / olive*2 krene olive*2 | villa*2 / villa grove | house*2 / house*2
             house*2 / house*2 | pottery smithy mason / house*3 | vines*2 / vines*2""",
          dict(house=8, hut=6, oil_press=1, barracks=1, tower=2), dict(krene=3, herm=4, olive=6, exedra=2, altar=1), dict(vines=2, olives=3, cemetery=1), along=5, across=2, rich=True, wonder=ACROPOLIS),
        # Harbour of Athens, its streets as straight as Hippodamos drew them: stoa of the grain dealers, ship sheds, taverns; the basin of the triremes beside it.
        T("peiraieus", "Peiraieus", "greek", 50,
          """agora | tavern / hut
             house*2 / hut*3""",
          """sheds | temple / olive herm
             hut*4""",
          """stoa / olive krene olive altar
             house*2 / house*2""",
          """sheds | house / house
             hut*4""",
          dict(house=2, hut=4, bakery=1), dict(olive=4, herm=2), dict(olives=1), along=2, wonder=PIRAEUS),
        # No walls – its men are its walls. Barracks where others have temples, the running ground under plane trees, hardly any ornament.
        T("sparta", "Sparta", "greek", 78,
          """agora | barracks / herm altar herm
             barracks*2""",
          """gym | grove / krene herm
             house*3 / hut*3""",
          """temple altar | hall / herm olive herm
             house*3 / hut*3""",
          """theatre / olive*4 | olives / olives
             barracks smithy / olive*4""",
          dict(house=6, hut=8, pottery=1, bakery=1), dict(herm=2, olive=6, altar=1, krene=2), dict(olives=2, vines=1, cemetery=1), walls=False),
        # City of the sun god with his great temple, ship sheds in the south-west, the Colossus over the harbour.
        T("rhodos", "Rhodos", "greek", 88,
          """agora / exedra krene herm | stoa / library
             gym | villa""",
          """great | grove / villa
             house*3 / hut*3""",
          """theatre / olive krene olive herm | school / well
             sheds*2""",
          """hall / exedra altar | bath / herbs
             villa*2 | tavern / bakery""",
          dict(house=10, villa=1, hut=6, pottery=1, smithy=1), dict(krene=2, herm=2, olive=4, exedra=1), dict(vines=2, olives=2, cemetery=1), along=3, rich=True, wonder=COLOSSUS),
        # Rival of Carthage: the largest theatre of the west, the spring of Arethusa in its grove, a fortress in the south-west.
        T("syrakusai", "Syrakusai", "greek", 86,
          """agora | temple +2 altar
             villa*2 | grove / krene herm""",
          """theatre / altar olive*3 | bath / herbs
             house*3 / house*3""",
          """hall / exedra krene | library
             barracks | house*2 / house*2""",
          """stoa / villa olives | tavern / bakery
             house*2 pottery / hut*4""",
          dict(house=6, hut=6, smithy=1, oil_press=1, tower=2), dict(krene=2, herm=3, olive=4, altar=1), dict(vines=2, olives=2, cemetery=1), along=3, rich=True, wonder=SYRACUSE),
        # ------------------------------------------------------------------ Carthaginians
        # Queen of the sea: council palace and Eshmun's temple face each other over the main street, palm gardens in every quarter, elephants in the south-east.
        T("karthago", "Karthago", "carthaginian", 115,
          """agora / melqart cistern melqart | market / park | park / palms
             byrsa park | house*2 / house*2""",
          """palace | park / palms*2 | glassblower / dyer
             house*3 / house*3 | byrsa""",
          """great | park / park | house / house
             glassblower potter / dyer*2 | baal""",
          """barracks | elephants / elephants | shipwright / palms
             house*3 / hut*4 | tophet / well""",
          dict(house=12, hut=12, barracks=1, potter=1, watch=2), dict(cistern=3, stele=3, bench=4, melqart=1, oven=3, palms=2), dict(palms=3), along=5, across=2, rich=True),
        # Older than Carthage: temple and market close together, dyers and shipwrights by the river.
        T("utica", "Utica", "carthaginian", 74,
          """agora | baal
             house*3 / hut*4""",
          """market / melqart well melqart | park / bench
             byrsa | house / house""",
          """byrsa / palms*2 | house / house
             dyer potter / dyer glassblower""",
          """shipwright*2 / palms*3
             house*3 / hut*4""",
          dict(house=5, hut=8, watch=1), dict(cistern=2, stele=2, bench=3, oven=2, palms=1), dict(palms=2, tophet=1), along=2, rich=True),
        # Built on Spanish silver: barracks and elephants for the next war, smelters and potters, a garden for the governor.
        T("carthagonova", "Carthago Nova", "carthaginian", 78,
          """agora | byrsa / cistern stele cistern
             barracks | park / palms""",
          """baal | park / palms bench
             house*3 / house*3""",
          """elephants*2 / palms*3 | house / house
             barracks | potter / dyer""",
          """market / well melqart well | glassblower / potter
             house*3 / hut*4""",
          dict(house=4, hut=8, watch=2), dict(cistern=2, stele=2, bench=2, oven=2), dict(palms=2), along=2, rich=True),
        # ------------------------------------------------------------------ Egyptians
        # The white walls: Ptah's temple with sacred lake and a second pylon, the great palace opposite, date palms and obelisks along the way.
        T("memphis", "Memphis", "egyptian", 112,
          """agora / obelisk statue obelisk | bazaar / court | life / well statue
             house*3 / house*3 | nomarch""",
          """palace | court / court | lake / court
             nomarch court | house*2 / house*2""",
          """great | lake / court | pylon / chapel
             house*4 / hut*5""",
          """barracks*2 / granary*2 | dockyard / papyrus
             brewery weaver coppersmith / house*3""",
          dict(house=8, hut=12, granary=1, chapel=1, brewery=1, watch=2), dict(obelisk=2, well=3, statue=3, oven=3, shrine=3), dict(garden=4), along=5, rich=False),
        # A hundred gates: two temples joined by obelisks and rams, the houses small between them.
        T("thebai", "Thebai", "egyptian", 86,
          """agora | great_obelisk statue / court
             house*3 / hut*4""",
          """pylon | statue obelisk statue / court shrine | nomarch
             house*3 / house*3""",
          """great | lake / statue obelisk
             hut*5""",
          """life / obelisk statue | bazaar / court
             granary*2 / papyrus chapel | house / hut""",
          dict(house=5, hut=8, brewery=1, weaver=1, coppersmith=1, watch=1), dict(obelisk=1, well=2, statue=2, oven=2, shrine=3), dict(garden=3), along=4),
        # The new city at the mouth of the Nile: houses of learning, bazaar and docks, broad streets with trees.
        T("alexandreia", "Alexandreia", "egyptian", 86,
          """agora | life life / court lake
             house*3 / house*3""",
          """palace | court / lake
             papyrus life / court*2""",
          """dockyard*2 / granary*2 | bazaar / court
             house*3 / hut*4""",
          """pylon | bazaar / court | nomarch
             house*3 / hut*4""",
          dict(house=6, hut=6, brewery=1, weaver=1, watch=2), dict(obelisk=3, well=2, statue=3, shrine=2, oven=2), dict(garden=3), along=5, across=2, wonder=ALEXANDRIA),
        # ------------------------------------------------------------------ Gauls
        # Seat of the high king: his hall beside the great sanctuary, the druids behind the market, orchards between the houses.
        T("bibracte", "Bibracte", "gallic", 115,
          """agora / carved oak carved | market / orchard | menhir oak menhir
             druids orchard | house*2 / house*2""",
          """palace | orchard / orchard | house / house
             hall | house*3 / house*3""",
          """great / menhir carved menhir | orchard / nemeton | house / house
             warriors | smithy cooper / dyer smithy""",
          """warriors | hall / apples*2 | cooper / dyer
             house*3 / hut*4 | granary / granary""",
          dict(house=10, hut=12, tower=2, granary=1, smithy=1), dict(menhir=1, fire=4, well=3, carved=2, stacks=3, oak=1), dict(apples=3, pigs=2)),
        # Fortress on the hill: an oak where the chiefs meet, warriors at every gate, stores for a long siege.
        T("alesia", "Alesia", "gallic", 78,
          """agora | hall / oak well
             warriors | granary*2 / granary*2""",
          """great | orchard / menhir fire
             house*3 / hut*4""",
          """warriors / apples*3 | house / smithy
             house*3 / hut*4""",
          """druids | nemeton / carved fire
             smithy cooper / granary*2""",
          dict(house=5, hut=8, tower=3), dict(fire=3, well=2, carved=2, stacks=3, menhir=1), dict(apples=2, pigs=2)),
        # On its island in the river: a market for boats, coopers and dyers, gardens down to the water.
        T("lutetia", "Lutetia", "gallic", 74,
          """agora | market / apples*3
             house*2 cooper / dyer*2 cooper""",
          """hall / apples*2 | orchard / fire oak
             house*3 / hut*4""",
          """market / oak well oak | nemeton / carved
             house*3 / hut*4""",
          """orchard*2 / apples*3 | house / house
             smithy dyer / hut*3""",
          dict(house=5, hut=8, granary=2, tower=1), dict(fire=2, well=2, carved=2, stacks=2, menhir=1), dict(apples=2, pigs=2)),
        # ------------------------------------------------------------------ Germans
        # The king's hall under old trees, the thing place in the middle, pastures inside the palisade.
        T("marobudum", "Marobudum", "germanic", 115,
          """agora / stone thing stone | traders / paddock | thing / spring fire
             hall | house*2 / house*2""",
          """palace | paddock / paddock | hall
             house*3 / house*3""",
          """great / stone post stone | paddock / flax*2 | house / house
             retinue | smithy weavers / brewer weavers""",
          """retinue | paddock / flax cattle | house / house
             house*3 / hut*5 | granary / granary""",
          dict(house=8, hut=12, boatwright=1, granary=1, lookout=2, smithy=1, brewer=1), dict(stone=2, fire=4, spring=3, post=2, hives=3), dict(cattle=3, flax=3)),
        # Village grown great in the woods: mead halls, bog altar, bees and flax.
        T("mattium", "Mattium", "germanic", 76,
          """agora | hall / thing
             house*2 / hut*4""",
          """great | paddock / hives fire
             hall | bog / spring""",
          """retinue / flax*3 | house / hut
             house*2 / weavers brewer smithy""",
          """paddock*2 / cattle*4
             house*2 / hut*4""",
          dict(house=5, hut=8, granary=2, lookout=2), dict(stone=2, fire=2, spring=1, post=2, hives=2), dict(cattle=2, flax=2)),
        # On the amber road: a hall for traders from everywhere, boat builders, a spring in the middle of the market.
        T("asciburgium", "Asciburgium", "germanic", 76,
          """agora / spring stone spring | traders / hives*3
             house*2 / hut*4""",
          """traders | paddock / fire post
             house*2 / weavers smithy brewer""",
          """hall / flax*2 | boatwright / boatwright
             house*2 / hut*4""",
          """retinue | paddock / thing
             house*2 / hut*4""",
          dict(house=4, hut=8, granary=2, lookout=2), dict(stone=2, fire=2, post=2, hives=2), dict(cattle=2, flax=2)),
        # ------------------------------------------------------------------ Illyrians
        # Castle over the lake: towers of the chiefs, the tombs of the kings, olives on every terrace.
        T("skodra", "Skodra", "illyrian", 115,
          """agora / serpent cistern serpent | market / olives | olives / bench
             hall olives | house*2 / house*2""",
          """palace | olives / olives | house / house
             hall | house*3 / house*3""",
          """great / bench serpent bench | olives / shrine | house / house
             ships | fisher smithy / sabaia fisher""",
          """shields | shields | grove / grove
             house*3 / hut*4 | herder / hut""",
          dict(house=10, hut=12, watchtower=2, shrine=1, fisher=1), dict(serpent=1, cistern=3, beacon=3, bench=2, boat=2), dict(grove=3)),
        # Pirate harbour: ship sheds and beacons, fishermen round the market.
        T("salona", "Salona", "illyrian", 78,
          """agora | ships / boat beacon boat
             fisher*2 / house*2 | hall""",
          """market / cistern bench cistern | olives / shrine
             house*3 / hut*4""",
          """ships | fisher / boat
             house*3 / hut*4""",
          """hall / grove*2 | olives / serpent bench
             sabaia smithy / house*2""",
          dict(house=5, hut=8, watchtower=2, fisher=1), dict(serpent=2, cistern=2, beacon=3, bench=2, boat=2), dict(grove=2)),
        # Fortress between two rivers: shield houses behind the wall, herds and smiths.
        T("segestica", "Segestica", "illyrian", 78,
          """agora | shields / grove*2
             hall | smithy / smithy""",
          """shields | olives / cistern bench
             house*3 / hut*4""",
          """hall / shrine serpent | olives / bench
             house*3 / hut*4""",
          """herder*2 / olives
             sabaia smithy / house*2""",
          dict(house=5, hut=8, watchtower=3), dict(serpent=2, cistern=2, beacon=2, bench=2), dict(grove=2)),
        # ------------------------------------------------------------------ Thracians and Dacians
        # Holy city of the Dacians: the sun stone beside the king's house, pillared sanctuaries, vines up to the walls.
        T("sarmizegetusa", "Sarmizegetusa", "thracian", 115,
          """agora / sun dragon sun | sanctuary / disc pillars | vines / basin
             hall vines | house*2 / house*2""",
          """palace | vines / vines | house / house
             hall | house*3 / house*3""",
          """great / pillars disc pillars | sanctuary / vines | house / house
             falx | smithy granary / smithy granary""",
          """market / vineyard*2 | falx | vineyard / vineyard
             house*3 / hut*4 | granary / hut""",
          dict(house=10, hut=12, tower=2, smithy=1), dict(sun=1, fire=4, basin=3, dragon=3, pillars=2), dict(vineyard=3, orchard=2)),
        # City of the rose valley: a Greek order in a Thracian land, orchards and basins, the king's tomb outside.
        T("seuthopolis", "Seuthopolis", "thracian", 78,
          """agora | sanctuary / basin sun
             hall | house / house""",
          """market / basin dragon basin | vines / orchard
             house*3 / hut*4""",
          """falx | vines / fire pillars
             house*3 / hut*4""",
          """hall / vineyard*2 | vines / orchard
             smithy granary / house*2""",
          dict(house=5, hut=8, tower=2), dict(fire=2, basin=2, dragon=2, pillars=2, sun=1), dict(vineyard=2, orchard=2)),
        # Harbour on the Black Sea: market halls, wine for the whole coast.
        T("tomis", "Tomis", "thracian", 76,
          """agora | market / vineyard*2
             granary*3 / house*3""",
          """market | vines / basin fire
             house*3 / hut*4""",
          """hall / orchard*2 | sanctuary / disc
             house*3 / hut*4""",
          """vines*2 / vineyard*3
             smithy granary / house*2""",
          dict(house=5, hut=8, tower=2), dict(fire=2, basin=2, dragon=2, pillars=2, sun=1), dict(vineyard=2, orchard=1)),
        # ------------------------------------------------------------------ Scythians
        # A city of tents: the royal court, pastures between the yurts, wagons drawn up in rows, riders at every gate.
        T("gelonos", "Gelonos", "scythian", 115,
          """agora / warrior fire warrior | market / pasture | wagons*2 / wagons*2
             hall | yurt*2 / yurt*2""",
          """palace | pasture / pasture | yurt / yurt
             hall | yurt*3 / yurt*3""",
          """great / standards warrior standards | pasture / altar | yurt / yurt
             riders | smith hide_racks / smith hide_racks""",
          """riders | pasture / corral | yurt / yurt
             yurt*3 / tent*4 | wagons / wagons""",
          dict(yurt=8, tent=14, lookout=2, smith=1), dict(warrior=2, fire=4, well=3, standards=3, wagon=3, stones=1), dict(corral=2, kurgan=2)),
        # Where steppe and sea meet: a stone market of the Greeks among yurts.
        T("neapolis", "Neapolis Skythika", "scythian", 78,
          """agora | market / fire standards fire
             yurt*3 / tent*4""",
          """hall / stones*2 | pasture / well warrior
             riders | yurt / yurt""",
          """market / well*3 | altar / warrior
             yurt*3 / tent*4""",
          """pasture | corral / wagons
             smith hide_racks yurt / yurt*2""",
          dict(yurt=5, tent=9, lookout=2), dict(warrior=2, fire=2, well=1, standards=2, wagon=2), dict(corral=2, kurgan=2)),
        # Last city before the endless grass: herds, wagons, a mound for the sword of the war god.
        T("tanais", "Tanais", "scythian", 78,
          """agora | pasture / wagon warrior
             riders | corral / corral""",
          """great | hall / fire stones
             yurt*3 / tent*4""",
          """riders / wagon*3 | yurt / tent
             yurt*3 / tent*4""",
          """pasture | corral / wagons
             smith hide_racks yurt / yurt*2""",
          dict(yurt=5, tent=9, lookout=2), dict(warrior=2, fire=3, well=2, standards=2, wagon=2), dict(corral=2, kurgan=2)),
    ]
