from band import Note, throat, jawharp
from score import Piece

ALL = {}


def piece(f):
    ALL[f.__name__] = f; return f


# ------------------------------------------------------------------------------------------------------------------------------- Rome

@piece
def roman_hearth():
    """Am Herdfeuer: a kithara, later a pipe and a flute. For the first huts."""
    A = "5:2 6:1 5:2 4:1 | 3:3 2:2 3:1 | 4:2 5:1 4:2 2:1 | 1:6 | 5:2 6:1 7:2 6:1 | 5:2 4:1 5:3 | 3:2 4:1 2:2 7,:1 | 1:6"
    B = "1':3 7:2 6:1 | 5:2 6:1 7:3g | 6:2 5:1 4:2 3:1 | 2:6 | 3:2 4:1 5:2 6:1 | 7:2 6:1 5:3 | 4:2 3:1 2:2 3:1 | 1:6"
    ra, rb = "1 1 7, 1 1 1 7, 1", "1 3 4, 5, 1 3 7, 1"
    p = Piece("roman_hearth", 62, "dorian", 6, 168, 50, "court", 11, [(46, 1.0), (50, 0.72)])
    arp = ["0:1 4 7 9 7 4", "0:1 4 9 7 4 2"]
    p.pluck("arp", p.figure(arp, "1 7, 1 1 " + " ".join([ra, ra, rb, ra, rb]) + " 1 7, 1 1", 0, -1, 0.55) + p.figure("0+4+7:6", "1 1", 48, -1, 0.55), -25, -0.25, 0.35, ring=1.3)
    p.pluck("lead", p.tune(A, 4, 0, 0.8) + p.tune(A, 28, 0, 0.6) + p.tune("5:3 4:3 | 3:2 2:1 1:3 | 7,:3 2:3 | 1:6", 44, 0, 0.55), -21, 0.15, 0.35, ring=0.9)
    p.pluck("bass", p.figure("0:6", " ".join([ra, rb, ra, rb]) + " 1 7, 1 1", 12, -2, 0.6), -27, 0, 0.2, kind="bass", ring=0.4)
    p.blow("flute", p.tune(A.replace("3:3", "3:3m"), 12, 1, 0.62) + p.tune(B, 36, 1, 0.68), -21.5, 0.3, 0.45)
    p.blow("tibia", p.tune(B, 20, 0, 0.6) + p.tune(A, 28, 0, 0.62), -22, -0.2, 0.4)
    p.blow("tibia/2", p.tune(B, 36, 0, 0.5, shift=-2), -27, -0.35, 0.45)
    return p


@piece
def roman_market():
    """Markttag: water organ, pipes in thirds and the wooden clapper under the foot."""
    A = "5:1 6 5 4 3:2 1:2 | 2:1 3 4 2 3:2 5:2 | 6:1 7 6 5 4:2 6:2 | 5:1 4 3 2 1:4 | 5:1 6 5 4 3:2 5:2 | 6:1 5 4 3 4:2 6:2 | 7:1 1' 7 6 5:2 4:2 | 3:1 2 7, 2 1:4"
    B = "1':3m 7:1 6:2 5:2 | 7:3m 6:1 5:4 | 4:1 5 6 4 5:2 3:2 | 2:6 5:2 | 1':3 2':1 1':2 7:2 | 6:2 7:2 5:4 | 4:1 3 4 5 6:2 4:2 | 5:1 3 2 7, 1:4"
    ra, rb = "1 1 4, 1 1 4, 7, 1", "1 7, 4, 5, 1 4, 4, 1"
    p = Piece("roman_market", 55, "mixolydian", 8, 216, 48, "court", 12, [(44, 1.0), (48, 0.82)])
    chop = "0:1 7+9 4 7+9 0 7+9 4 7+11"
    everything = " ".join([ra, ra, rb, ra, rb])
    p.pluck("strum", p.figure(chop, "1 1 7, 1 " + everything + " 1 7, 1", 0, 0, 0.6), -25, -0.35, 0.25, ring=0.12)
    p.pluck("bass", p.figure("0:3 0:1 4:2 0:2", everything + " 1 7,", 4, -1, 0.7), -25, 0.05, 0.15, kind="bass", ring=0.1)
    p.pluck("lead", p.tune(A, 4, 1, 0.75) + p.tune(A, 28, 1, 0.55), -21, 0.2, 0.25, kind="lyra", ring=0.25)
    p.blow("tibia", p.tune(A, 12, 1, 0.68) + p.tune(B, 36, 1, 0.7), -21, 0.25, 0.35)
    p.blow("tibia/2", p.tune(A, 12, 1, 0.52, shift=-2) + p.tune(B, 36, 1, 0.55, shift=-2), -25.5, -0.3, 0.35)
    p.blow("organ", p.tune(B, 20, 1, 0.7, legato=0.88) + p.tune(A, 28, 1, 0.62, legato=0.85), -21.5, 0.1, 0.4)
    p.blow("organ/2", p.figure("0+4+7:3 0+4+7:3 0+4+7:2", " ".join([rb, ra]), 20, 0, 0.5, legato=0.8), -27.5, -0.1, 0.4, poly=True)
    p.strike("foot", p.beat("..W...W.", 2, 42, 0.7), -31, -0.1, 0.3)
    p.strike("drum", p.beat("D..tD.T.|D..tD.TT", 4, 8, 0.6) + p.beat("D.tTD.T.|D.tTDtTt", 20, 13, 0.75), -26, 0, 0.25)
    p.strike("cymbal", p.beat("Z.......", 20, 1, 0.5) + p.beat("....z...", 20, 26, 0.6), -36, 0.4, 0.4)
    p.blow("tibia/3", p.tune("5:1 4 3 2 1:4 | 1:8", 45, 1, 0.6), -23, 0.2, 0.4)
    p.pluck("end", p.figure("0+4+7+9:8", "1", 47, 0, 0.7), -26, 0, 0.35, ring=2)
    return p


@piece
def roman_eternal():
    """Roma aeterna: horns, organ and choir. For the city, and for Rome itself."""
    A = "1:3 5:1 5:4 | 6:2 5:1 4:1 5:4 | 1':3 7:1 6:2 5:2 | 4:2 5:2 2:4 | 1:3 5:1 5:4 | 6:2 7:2 1':4 | 7:2 6:1 5:1 4:2 2:2 | 1:8"
    B = "3:4 4:2 5:2 | 7:3 6:1 5:4 | 4:4 5:2 6:2 | 5:8 | 3:4 4:2 5:2 | 1':3 7:1 6:4 | 5:2 4:2 3:2 2:2 | 1:8"
    ra, rb = "1 1 6, 7, 1 6, 4, 1", "3, 7, 4, 1 3, 6, 7, 1"
    p = Piece("roman_eternal", 50, "aeolian", 8, 138, 44, "temple", 13, [(28, 1.0), (30, 1.05), (39, 1.0), (43, 0.72)], 6)
    p.pluck("arp", p.figure("0:1 4 7 9 11 9 7 4", " ".join([ra, rb, ra]), 12, 0, 0.6), -26, -0.3, 0.4, ring=1.2)
    p.sing("choir", p.drone("1, 1", 0, 12, 0, 0.5), -29, vowel="u", size=6, poly=True)
    p.sing("choir/2", p.tune(B, 20, 1, 0.75), -24, vowel="o", size=7)
    p.sing("choir/3", p.tune(B, 20, 0, 0.75), -26, vowel="o", size=5)
    p.sing("choir/4", p.figure("0+4+7:8", ra + " 1 7, 1 1", 28, 0, 0.7), -26, vowel="a", size=5, poly=True)
    p.blow("organ", p.figure("0+4+7:8", rb + " " + ra, 20, 0, 0.6, legato=0.99), -28, 0.1, 0.5, poly=True)
    p.blow("cornu", p.tune("-:4 1:3 5:1 | 5:8", 2, 1, 0.55) + p.tune(A, 4, 1, 0.68) + p.tune(A, 28, 1, 0.9), -20.5, -0.2, 0.5)
    p.blow("cornu/2", p.tune("1:4 5,:4 | 4,:2 5,:2 1:4 | 1:4 6,:4 | 7,:8 | 1:4 5:4 | 6,:4 6,:4 | 4,:4 4,:4 | 1:8", 28, 1, 0.75), -25, 0.25, 0.5)
    p.blow("tibia", p.tune(A, 12, 1, 0.62), -22, 0.25, 0.45)
    p.pluck("lead", p.tune(A, 12, 1, 0.6), -24, 0.1, 0.4, ring=0.8)
    p.blow("tuba", p.tune("-:8 | -:4 5:1 5 5:2 | 1':6 -:2 | -:8 | -:8 | -:2 6:1 6 1':4 | -:8 | 1':1 1' 1':2 5:4 | -:4 5:1 5 5:2 | 1':8", 28, 1, 0.75), -24, 0.35, 0.55)
    p.pluck("bass", p.figure("0:4 4:2 0:2", " ".join([ra, rb, ra]) + " 1 7,", 12, -1, 0.7), -26, 0, 0.25, kind="bass", ring=0.8)
    p.strike("great", p.beat("B.......|B.....b.", 0, 6, 0.6) + p.beat("B...b...|B...b.b.", 12, 8, 0.65) + p.beat("B..bB...|B..bB.bb", 28, 6, 0.95) + p.beat("B.......", 40, 3, 0.8), -25, 0, 0.45)
    p.strike("frame", p.beat("..t.T.t.|..t.T.tt", 20, 10, 0.6), -31, -0.25, 0.35)
    p.strike("cymbals", p.beat("C.......", 28, 1, 0.7) + p.beat("C.......", 36, 1, 0.6) + p.beat("C.......", 43, 1, 0.55), -33, 0.2, 0.5)
    p.blow("cornu/3", p.tune("5:3 4:1 5:4 | 4:2 5:1 4:1 2:4 | 1:8 | 1:8", 40, 1, 0.65), -23, -0.2, 0.55)
    return p


@piece
def roman_night():
    """Nacht am Tiber: played after dark."""
    A = "5:4 3:2 | 4:3 3:1 2:2 | 1:2 2:2 3:2 | 2:6 | 5:4 6:2 | 5:3 4:1 3:2 | 2:2 1:2 7,:2 | 1:6"
    B = "1':4 7:2 | 6:2 5:4 | 4:2 5:2 6:2 | 5:6 | 1':4 2':2 | 7:2 6:1 5:3 | 4:2 3:2 2:2 | 1:6"
    ra, rb = "1 4, 6, 5, 6, 3, 5, 1", "6, 1 4, 1 6, 3, 5, 1"
    p = Piece("roman_night", 57, "aeolian", 6, 126, 46, "hall", 14, [(42, 1.0), (46, 0.7)], 6)
    p.pluck("arp", p.figure(["0:1 4 7 9 11 9", "0:1 4 7 11 9 7"], "1 6, 1 1 " + " ".join([ra, rb, ra, rb, ra]) + " 6, 5, ", 0, 0, 0.45) + p.figure("0+4+7:6", "1", 45, 0, 0.45), -24, -0.2, 0.45, ring=1.8, soft=0.25)
    p.blow("ney", p.tune(A, 4, 1, 0.55) + p.tune(B, 28, 1, 0.6), -22.5, 0.25, 0.55)
    p.pluck("lead", p.tune(B, 12, 1, 0.55) + p.tune(A, 36, 1, 0.5), -22.5, 0.2, 0.45, kind="harp", ring=1.2)
    p.blow("tibia", p.tune(A, 20, 0, 0.42), -24.5, -0.15, 0.55, bright=-0.12)
    p.sing("choir", p.figure("0+4:6", " ".join([ra, rb]), 20, 0, 0.45, legato=1.0), -30, vowel="m", size=5, poly=True)
    p.pluck("bass", p.figure("0:6", " ".join([ra, rb, ra, rb, ra]), 4, -1, 0.5), -28, 0, 0.3, kind="bass", ring=1)
    return p


# ------------------------------------------------------------------------------------------------------------------------------- Greeks

@piece
def greek_village():
    """Hirten am Hang: pan pipes and a tortoise-shell lyre, falling tunes in the Dorian of the Greeks."""
    A = "1':3 7:2 6:1 | 5:6 | 4:2 5:1 6:2 5:1 | 4:3 3:3 | 4:2 3:1 2:3 | 3:2 4:1 5:3 | 4:2 3:1 2:2 3:1 | 1:6"
    B = "5:2 6:1 1':3 | 7:2 6:1 5:3 | 6:2 7:1 1':2 2':1 | 7:6 | 1':2 2':1 1':2 7:1 | 6:2 5:1 4:3 | 5:2 4:1 3:2 2:1 | 1:6"
    ra, rb = "6, 1 4, 6, 2, 1 2, 1", "1 3, 6, 7, 6, 4, 2, 1"
    p = Piece("greek_village", 64, "phrygian", 6, 156, 48, "open", 21, [(44, 1.0), (48, 0.7)])
    p.pluck("arp", p.figure(["0:2 4:1 7:2 4:1", "0:1 4 7 9:2 7:1"], "1 2, 1 1 " + " ".join([ra, rb, ra, rb, ra]) + " 2, 2, 1", 0, -1, 0.55) + p.figure("0+4+7:6", "1", 47, -1, 0.5), -24.5, -0.25, 0.3, kind="lyra", ring=1.1)
    p.blow("pan", p.tune(A, 4, 1, 0.65) + p.tune(B, 12, 1, 0.68) + p.tune(A, 36, 1, 0.6), -21.5, 0.25, 0.5)
    p.pluck("lead", p.tune(A.replace("5:6", "5:4 6:1 5"), 20, 1, 0.7) + p.tune("4:2 3:1 2:3 | 4:2 3:1 2:2 3:1 | 1:6 | 1:6", 44, 0, 0.5), -21.5, 0.1, 0.35, kind="lyra", ring=0.8)
    p.blow("aulos", p.tune(B, 28, 0, 0.5), -23, -0.2, 0.45, bright=-0.1)
    p.blow("aulos/2", p.figure("0:6", rb, 28, -1, 0.4, legato=0.99), -30, -0.3, 0.45, bright=-0.15)
    p.blow("pan/2", p.tune(B, 28, 1, 0.45, shift=2), -26, 0.35, 0.5)
    p.strike("bells", p.beat("..z...|......", 20, 12, 0.4), -39, 0.45, 0.5)
    return p


@piece
def greek_city():
    """Paian: five beats to the bar like the hymns of Delphi, two pipes at once, a choir of men and small cymbals."""
    A = ("1:2 2:1 3:2 | 4:2 3:1 2:2 | 3:2 4:1 5:2 | 5:5 | 6:2 5:1 4:2 | 5:2 4:1 3:2 | 2:2 3:1 4:2 | 2:5 | "
         "1:2 2:1 3:2 | 4:2 3:1 2:2 | 3:2 4:1 5:2 | 7:5 | 6:2 7:1 6:2 | 5:2 4:1 3:2 | 2:2 3:1 7,:2 | 1:5")
    B = ("1':3 7:2 | 6:3 5:2 | 6:2 7:1 1':2 | 7:5 | 1':3 2':2 | 1':2 7:1 6:2 | 5:2 6:1 7:2 | 5:5 | "
         "4:3 5:2 | 6:3 5:2 | 4:2 3:1 2:2 | 3:5 | 4:2 5:1 6:2 | 5:2 4:1 3:2 | 2:2 3:1 7,:2 | 1:5")
    ra, rb = "1 7, 3, 1 4, 3, 7, 5, 1 7, 3, 7, 4, 3, 7, 1", "1 4, 4, 7, 1 4, 5, 1 4, 4, 7, 3, 4, 3, 7, 1"
    p = Piece("greek_city", 52, "dorian", 5, 216, 88, "temple", 22, [(82, 1.0), (87, 0.72)])
    p.pluck("strum", p.figure(["0+4+7:2 4:1 7+9:2", "0+4+7:1 7 4 7+9 7"], "1 1 7, 1 1 1 7, 1 " + " ".join([ra, rb, ra, rb, ra]), 0, 0, 0.6) , -25, -0.25, 0.3, ring=0.35)
    p.blow("aulos", p.tune(A, 8, 1, 0.65) + p.tune(A, 40, 1, 0.62) + p.tune(A, 72, 1, 0.72), -21.5, 0.25, 0.4)
    p.blow("aulos/2", p.drone("1", 8, 16, 0, 0.45, 4) + p.drone("1", 40, 16, 0, 0.45, 4) + p.drone("1", 72, 16, 0, 0.45, 4), -29, 0.35, 0.4, bright=-0.1)
    p.pluck("lead", p.tune(A, 40, 1, 0.6) + p.tune(B, 24, 1, 0.65) + p.tune(A, 72, 1, 0.55), -23, 0.05, 0.3, kind="lyra", ring=0.3)
    p.sing("men", p.tune(B, 24, 0, 0.6, plain=True) + p.tune(B, 56, 0, 0.8, plain=True), -22.5, vowel="a", size=8)
    p.sing("men/2", p.tune(B, 56, 0, 0.7, shift=-3, plain=True), -26.5, vowel="o", size=5)
    p.blow("pan", p.tune(B, 56, 2, 0.5), -27, -0.35, 0.5)
    p.pluck("bass", p.figure("0:3 4:2", " ".join([ra, rb, ra, rb, ra]), 8, -1, 0.65), -26, 0, 0.2, kind="bass", ring=0.3)
    p.strike("drum", p.beat("D.t.t|D.tT.", 8, 8, 0.55) + p.beat("D.tT.|D.tTt", 24, 32, 0.7) + p.beat("D.tT.", 72, 15, 0.7), -27, -0.05, 0.3)
    p.strike("cymbals", p.beat("Z....|...z.", 24, 32, 0.5) + p.beat("Z....", 72, 16, 0.5), -36, 0.35, 0.45)
    p.strike("great", p.beat("B....|.....", 56, 16, 0.6), -29, 0, 0.4)
    return p


# ------------------------------------------------------------------------------------------------------------------------------- Carthaginians

@piece
def carthaginian_village():
    """Purpur und Zeder: a kinnor and a double flute by the sea."""
    A = "1:2 2:1 3:1 4:2 3:2 | 2:1 3 2 7, 1:4 | 3:2 4:1 5:1 6:2m 5:2 | 4:1 5 4 3 5:4 | 5:3 6:1 7:2 6:1 5:1 | 4:1 5 6 5 4:2 3:2 | 2:1 3 4 3 2:2 3:1 2:1 | 1:8"
    B = "1':3 7:1 6:2 5:2 | 6:1 7 6 5 4:4m | 5:1 6 5 4 3:2 4:2 | 5:8 | 1':2 2':1 1':1 7:2 6:2 | 5:1 6 7 6 5:4g | 4:1 5 4 3 2:2 3#:2 | 1:8"
    ra, rb = "1 7, 6, 1 3 4, 2 1", "4, 4, 1 1 6, 1 2 1"
    p = Piece("carthaginian_village", 62, "phrygian", 8, 152, 44, "bay", 31, [(40, 1.0), (44, 0.72)])
    p.pluck("arp", p.figure(["0:2 4:1 7:1 9:2 7:1 4:1", "0:1 4 7 9 7:2 4:2"], "1 2 1 1 " + " ".join([ra, rb, ra, rb]) + " 2 2 1", 0, -1, 0.55) + p.figure("0+4+7:8", "1", 39, -1, 0.5), -25, -0.3, 0.35, kind="harp", ring=1.0)
    p.pluck("lead", p.tune(A, 4, 0, 0.75) + p.tune(B, 28, 0, 0.6), -21.5, 0.15, 0.35, kind="kinnor", ring=0.7)
    p.blow("diple", p.tune(B, 12, 0, 0.55) , -22.5, 0.25, 0.45, bright=-0.1)
    p.blow("ney", p.tune(A, 20, 1, 0.6) + p.tune(B, 28, 1, 0.62) + p.tune("5:3 4:1 3:2 2:2 | 3:1 2 3 4 2:4t | 1:8", 36, 1, 0.55), -21.5, -0.1, 0.5)
    p.strike("hand", p.beat("D...D.t.|D..tD...", 12, 12, 0.45), -31, 0.1, 0.35)
    p.strike("jingle", p.beat("....r...".replace("r", "R"), 20, 16, 0.3), -38, 0.4, 0.4)
    p.blow("shell", p.tune("1:8 | 1:8", 1, 0, 0.6) + p.tune("1:8", 27, 0, 0.5) + p.tune("1:8", 39, 0, 0.5), -28, -0.4, 0.8)
    return p


@piece
def carthaginian_city():
    """Hafen der hundert Schiffe: hand drums, lute and reed over the noise of the quays."""
    A = "5:1 4 3 2 3:2 1:2 | 2:1 3 4 3 2:2 3:2 | 5:1 4 3 2 3:2 5:2 | 6:1 5 4 3 4:4 | 5:1 6 7 6 5:2 4:2 | 3:1 4 5 4 3:2 2:2 | 2:1 3 4 3 2:2 7,:2 | 1:6 -:2"
    B = "1':4 7:1 6:1 5:2 | 6:3 7:1 6:4g | 5:1 6 5 4 3:2 4:2 | 5:6 -:2 | 1':3 2':1 3':2 2':2 | 1':1 2' 1' 7 6:4 | 4:1 5 6 5 4:2 2:2 | 1:8"
    ra, rb = "1 2 1 4, 1 3, 7, 1", "1 6, 1 3 6, 4, 2 1"
    p = Piece("carthaginian_city", 52, "phrygian", 8, 204, 52, "court", 32, [(48, 1.0), (52, 0.8)])
    every = " ".join([ra, ra, rb, ra, rb])
    p.pluck("lute", p.figure(["0:1 7 4 7 0 7 4 7", "0:1 7 4 9 7 4 7 4"], "1 1 2 1 " + every + " 2 2 1", 0, 0, 0.62) + p.figure("0+4+7:8", "1", 47, 0, 0.7), -25, -0.3, 0.25, kind="lute", ring=0.25)
    p.pluck("bass", p.figure("0:3 0:1 4:2 0:2", every + " 2 2", 4, -1, 0.7), -25, 0, 0.15, kind="bass", ring=0.15)
    p.pluck("lead", p.tune(A, 4, 1, 0.7) + p.tune(A, 28, 1, 0.55), -21.5, 0.15, 0.3, kind="kinnor", ring=0.25)
    p.blow("aulos", p.tune(A.replace("4:4", "4:4t"), 12, 1, 0.65) + p.tune(B, 36, 1, 0.7), -21, 0.25, 0.35)
    p.blow("diple", p.tune(B, 20, 0, 0.6) + p.tune(A, 28, 0, 0.55), -22.5, -0.2, 0.35)
    p.sing("oars", p.figure("0+4:3 .:1 0+4:3 .:1", " ".join([rb, ra]), 20, 0, 0.6), -28, vowel="o", size=6, poly=True)
    p.sing("oars/2", p.tune(B, 36, 0, 0.7, plain=True), -26, vowel="a", size=6)
    p.strike("drum", p.beat("DT.TD.T.|DT.TD.Tt", 2, 5, 0.65) + p.beat("DT.TD.T.|DT.TDtTt", 12, 18, 0.75), -25.5, 0, 0.25)
    p.strike("jingle", p.beat("R.R.R.RR", 12, 36, 0.4), -34, 0.35, 0.3)
    p.strike("great", p.beat("B...b...", 20, 28, 0.6), -28, 0, 0.35)
    p.blow("shell", p.tune("1:8 | 5,:8", 2, 1, 0.7) + p.tune("1:8", 27, 1, 0.6) + p.tune("1:8", 47, 1, 0.6), -26, -0.35, 0.7)
    return p


# ------------------------------------------------------------------------------------------------------------------------------- Egyptians

@piece
def egyptian_village():
    """Im Schilf: a great harp and a reed flute that takes its time."""
    A = "5:6 4:1 3:1 | 4:2 3:1 2:1 1:4 | 1:2 2:1 3:1 4:3 3:1 | 2:8 | 5:5 6:1 5:1 4:1 | 7:3 6:1 5:4 | 4:2 5:1 4:1 3:2 2:2 | 1:8"
    B = "1':5 2':1 1':1 7:1 | 6:3 5:1 6:4 | 5:2 6:1 7:1 6:2 5:2 | 4:3 3:1 4:4 | 3:2 4:1 5:1 6:3 5:1 | 4:2 5:1 4:1 3:4 | 2:3 3:1 4:2 2:2 | 1:8"
    ra, rb = "1 1 4, 2 1 7, 4, 1", "1 6, 4, 4, 1 1 2 1"
    p = Piece("egyptian_village", 62, "hijaz", 8, 126, 38, "open", 41, [(34, 1.0), (38, 0.72)], 5.5)
    p.pluck("harp", p.figure(["0:1 4 7 4 9 7 4 7", "0:1 4 7 11 9 7 4:2"], "1 1 2 1 " + " ".join([ra, rb, ra]) + " 2 1", 0, -2 + 1, 0.6) + p.figure("0:1 2 4 7 9 11 14:2 | ".strip(" |"), "1", 30, -1, 0.6) + p.figure("0+4+7:8", "1", 31, -1, 0.5), -24, -0.2, 0.4, kind="harp", ring=1.6)
    p.blow("ney", p.tune(A.replace("5:6 4", "5:6s 4").replace("2:8", "2:8f"), 4, 1, 0.62) + p.tune(B, 12, 1, 0.66) + p.tune("5:5 4:1 3:1 2:1 | 1:8", 28, 1, 0.55), -21, 0.2, 0.55)
    p.pluck("lead", p.tune(A, 20, 0, 0.65), -22, 0.15, 0.4, kind="lyra", ring=0.9)
    p.blow("diple", p.tune(A, 20, 0, 0.42), -25.5, -0.25, 0.5, bright=-0.15)
    p.pluck("bass", p.figure("0:8", " ".join([rb, ra]), 12, -2, 0.6), -28, 0, 0.3, kind="bass", ring=0.8)
    p.strike("sistrum", p.beat("....s...|....s.s.", 12, 8, 0.4), -39, 0.4, 0.45)
    p.strike("drum", p.beat("D.....d.", 12, 16, 0.4), -33, 0, 0.4)
    p.bars = 33; return p


@piece
def egyptian_city():
    """Zug zum Tempel: great drum, sistra, trumpets and a low choir."""
    A = "1:3 2:1 3:2 4:2 | 5:6 4:1 3:1 | 2:2 3:2 4:2 3:2 | 1:8 | 5:3 6:1 7:2 6:2 | 5:4 4:2 3:2 | 2:3 3:1 4:1 3:1 2:2 | 1:8"
    B = "1':8 | 7:4 6:4 | 5:6 4:2 | 5:8 | 1':4 2':2 1':2 | 7:3 6:1 5:4 | 4:3 3:1 2:2 3:1 2:1 | 1:8"
    ra, rb = "1 1 2 1 4, 1 2 1", "4, 7, 1 1 4, 4, 2 1"
    p = Piece("egyptian_city", 50, "hijaz", 8, 156, 46, "temple", 42, [(41, 1.0), (45, 0.75)], 6)
    every = " ".join([ra, ra, rb, ra, rb])
    p.pluck("harp", p.figure(["0:1 4 7 4 0 4 9 7", "0:1 4 7 9 7 4 7 4"], "1 1 1 1 " + every + " 1", 0, 0, 0.6), -25.5, -0.25, 0.35, kind="harp", ring=0.7)
    p.blow("ney", p.tune(A, 4, 1, 0.65) + p.tune(A, 12, 1, 0.6) + p.tune(B, 36, 2 - 1, 0.7), -22, 0.25, 0.45)
    p.blow("tibia", p.tune(A, 12, 1, 0.6) + p.tune(A, 28, 1, 0.65), -23, 0.05, 0.4)
    p.sing("priests", p.tune(B, 20, 0, 0.7, plain=True) + p.tune(B, 36, 0, 0.8, plain=True), -23, vowel="o", size=8)
    p.sing("priests/2", p.figure("0+4:8", ra, 28, 0, 0.6, legato=1), -27, vowel="u", size=6, poly=True)
    p.sing("women", p.tune(B, 36, 1, 0.6, plain=True), -25.5, vowel="a", size=6, women=True)
    p.blow("tuba", p.tune("-:8 | 1:2 1:1 1 5:4 | -:8 | 1:1 1 1:2 1':4", 0, 1, 0.65) + p.tune("5:1 5 5:2 1':4 | -:8 | -:8 | 1:1 1 1:2 5:4 | -:8 | -:8 | -:8 | 5:1 5 5:2 1':4", 36, 1, 0.75), -25, 0.4, 0.6)
    p.pluck("bass", p.figure("0:3 0:1 0:2 4:2", every + " 1", 4, -1, 0.7), -26, 0, 0.2, kind="bass", ring=0.4)
    p.strike("great", p.beat("B..bB...", 0, 20, 0.7) + p.beat("B..bB.b.|B..bB.bb", 20, 12, 0.85) + p.beat("B.......", 44, 1, 0.8), -25, 0, 0.45)
    p.strike("sistra", p.beat("..S...S.|..S...Ss", 4, 20, 0.5), -33, 0.35, 0.35)
    p.strike("hands", p.beat("..P...P.", 12, 8, 0.6) + p.beat("..P...PP", 28, 16, 0.65), -30, -0.3, 0.4)
    p.strike("frame", p.beat("t.T.t.TT|t.TtT.T.", 28, 8, 0.5), -31, -0.15, 0.3)
    p.pluck("end", p.figure("0+4+7+9+11:8", "1", 44, 0, 0.7), -26, 0, 0.45, kind="harp", ring=3)
    return p


# ------------------------------------------------------------------------------------------------------------------------------- Gauls

@piece
def gallic_village():
    """Rauch über den Dächern: bronze strings and a whistle."""
    A = "1:2 3:1 5:3 | 6:2g 5:1 4:2 3:1 | 2:2 3:1 4:2 2:1 | 7,:3 1:3 | 1:2 3:1 5:3 | 6:2 1':1 7:2 6:1 | 5:2 3:1 2:2g 3:1 | 1:6"
    B = "1':3 7:2 6:1 | 5:2 6:1 5:2 3:1 | 4:2g 5:1 6:2 4:1 | 5:6 | 1':2 2':1 1':2 6:1 | 7:2 6:1 5:3 | 4:2 3:1 2:2g 3:1 | 1:6"
    ra, rb = "1 4, 7, 7, 1 4, 1 1", "4, 1 4, 5, 4, 7, 2, 1"
    p = Piece("gallic_village", 62, "mixolydian", 6, 150, 44, "forest", 51, [(40, 1.0), (44, 0.7)])
    p.pluck("arp", p.figure(["0:1 4 7 9 7 4", "0:1 4 9 7 4:2"], "1 7, 4, 1 " + " ".join([ra, rb, ra, rb]) + " 4, 7, 1", 0, -1, 0.5) + p.figure("0+4+7+9:6", "1", 39, -1, 0.5), -25, -0.25, 0.35, kind="bronze", ring=1.0)
    p.blow("flute", p.tune(A, 4, 1, 0.6) + p.tune(B, 12, 1, 0.65) + p.tune(B, 28, 1, 0.65) + p.tune("5:2 3:1 2:2g 3:1 | 2:3 7,:3 | 1:6", 36, 1, 0.55), -21, 0.2, 0.5)
    p.pluck("lead", p.tune(A, 20, 1, 0.6), -22, 0.15, 0.35, kind="bronze", ring=0.6)
    p.blow("fiddle", p.tune(B, 28, 0, 0.45), -25.5, -0.25, 0.5, bright=-0.15)
    p.sing("hum", p.figure("0+4:6", " ".join([ra, rb]), 20, -1, 0.45, legato=1), -30, vowel="m", size=5, poly=True)
    p.strike("drum", p.beat("D..t..", 20, 16, 0.4), -33, 0, 0.35)
    p.bars = 40; return p


@piece
def gallic_city():
    """Im Oppidum: a round dance, and between two rounds the war horns answer each other."""
    A = "1:1 2 3 5:2g 3:1 | 4:1 3 2 4:3 | 5:1 6 7 1':2 7:1 | 6:1 5 3 5:3m | 1':1 7 6 7:2 5:1 | 6:1 5 4 3:2 2:1 | 1:1 3 5 4 2 7, | 1:3 1:3"
    B = "5:1 5 5 7:2g 5:1 | 6:1 5 4 6:3m | 5:1 5 5 1':2 7:1 | 6:1 7 6 5:3 | 3':1 2' 1' 2':2g 7:1 | 1':1 7 6 5:2 4:1 | 3:1 4 5 4 2 7, | 1:3 1:3"
    ra, rb = "1 4, 7, 1 3, 4, 7, 1", "1 4, 1 1 3 4, 7, 1"
    p = Piece("gallic_city", 52, "dorian", 6, 318, 100, "court", 52, [(96, 1.0), (100, 0.8)])
    strum = ["0+4+7:2 7:1 0+4+7:1 4 7", "0+4+7:2 7:1 7+9:2 4:1"]
    p.pluck("strum", p.figure(strum, "1 1 1 1 7, 7, 1 1 " + " ".join([ra, ra, rb, rb, ra]), 0, 0, 0.6) + p.figure(strum, " ".join([ra, rb, ra]) + " 7, 7,", 60, 0, 0.62) + p.figure("0+4+7+9:6", "1", 86, 0, 0.7), -25.5, -0.3, 0.25, kind="bronze", ring=0.15)
    p.blow("flute", p.tune(A, 8, 2, 0.6) + p.tune(A, 16, 2, 0.62) + p.tune(A, 40, 2, 0.6) + p.tune(A, 60, 2, 0.65) + p.tune(A, 76, 2, 0.68), -21.5, 0.25, 0.35)
    p.blow("gaida", p.tune(B, 24, 1, 0.6) + p.tune(B, 32, 1, 0.62) + p.tune(B, 68, 1, 0.66) + p.tune(A, 76, 1, 0.6), -22, -0.1, 0.35)
    p.blow("gaida/2", p.drone("1 5", 24, 16, 0, 0.4, 4) + p.drone("1 5", 68, 16, 0, 0.4, 4), -31, -0.1, 0.35, poly=True)
    p.pluck("lead", p.tune(A, 16, 1, 0.6) + p.tune(A, 40, 1, 0.65) + p.tune(A, 60, 1, 0.6), -24, 0.1, 0.3, kind="bronze", ring=0.1)
    p.blow("carnyx", p.tune("1:6 | 5:6s | 4:3 3:3 | 1:6f", 48, 1, 0.8), -22.5, -0.45, 0.6, growl=0.35)
    p.blow("carnyx/2", p.tune("1:6s | 7:6s | 5:3 4:3 | 5:6f", 53, 1, 0.8), -22.5, 0.45, 0.6, growl=0.35)
    p.blow("carnyx/3", p.tune("1:6s | 1:6f", 85, 1, 0.8), -25, 0.3, 0.6, growl=0.3)
    p.pluck("bass", p.figure("0:3 4:3", " ".join([ra, ra, rb, rb, ra]), 8, -1, 0.7) + p.figure("0:3 4:3", " ".join([ra, rb, ra]), 60, -1, 0.7), -26.5, 0, 0.15, kind="bass", ring=0.1)
    p.strike("drum", p.beat("D.tT.t", 4, 12, 0.55) + p.beat("D.tT.t|D.tTtt", 16, 16, 0.7) + p.beat("D.tT.t|DttTtt", 60, 12, 0.8), -26, 0, 0.25)
    p.strike("great", p.beat("B.....|...b..", 24, 12, 0.6) + p.beat("B..B..|B.bB.b", 48, 6, 0.85) + p.beat("B..b..", 68, 16, 0.7) + p.beat("B.....", 86, 1, 0.8), -27, 0, 0.4)
    p.strike("hands", p.beat("...P..", 32, 16, 0.6) + p.beat("...P..", 68, 16, 0.65), -31, 0.3, 0.35)
    p.bars = 88; return p


# ------------------------------------------------------------------------------------------------------------------------------- Germans

@piece
def germanic_village():
    """Nebel zwischen den Stämmen: a six-stringed lyre, a flute of bone, low voices."""
    A = "1:3 3:1 4:4 | 5:3 4:1 3:4 | 4:2 3:2 1:2 7,:2 | 1:8 | 5:3 7:1 1':4 | 7:2 5:2 4:4 | 3:2 4:2 3:2 7,:2 | 1:8"
    B = "1':4 7:2 5:2 | 7:3 5:1 4:4 | 5:2 4:2 3:2 4:2 | 5:8 | 1':4 3':2 1':2 | 7:4 5:4 | 4:2 5:1 4:1 3:2 7,:2 | 1:8"
    ra, rb = "1 3, 7, 1 1 7, 3, 1", "6, 7, 7, 1 6, 3, 7, 1"
    p = Piece("germanic_village", 57, "aeolian", 8, 126, 38, "forest", 61, [(33, 1.0), (37, 0.72)], 6)
    p.pluck("arp", p.figure(["0:1 4 7 4 0 4 7 9", "0:2 4:1 7:1 4:2 7:2"], "1 1 7, 1 " + " ".join([ra, rb, ra]) + " 6, 7,", 0, 0, 0.5) + p.figure("0+4+7:8", "1", 30, 0, 0.5), -24.5, -0.2, 0.35, kind="gutlyre", ring=0.9)
    p.blow("bone", p.tune(A, 4, 1, 0.58) + p.tune(B, 12, 1, 0.62) + p.tune("5:4 4:4 | 3:4 7,:4 | 1:8", 28, 1, 0.5), -22, 0.25, 0.6)
    p.pluck("lead", p.tune(A, 20, 0, 0.7), -22, 0.1, 0.35, kind="gutlyre", ring=0.8)
    p.sing("men", p.drone("1,", 0, 4, 0, 0.5) + p.figure("0+4:8", " ".join([ra, rb, ra]), 4, -1, 0.5, legato=1.0), -27.5, vowel="m", size=6, poly=True)
    p.sing("men/2", p.tune(A, 20, -1, 0.6, plain=True), -26, vowel="u", size=5)
    p.blow("lur", p.tune("1:8 | 5:8", 2, 0, 0.45) + p.tune("5:4 1':4 | 5:8", 18, 0, 0.45), -28, -0.4, 0.8)
    p.strike("great", p.beat("B.......|....b...", 12, 9, 0.5), -30, 0, 0.5)
    p.bars = 31; return p


@piece
def germanic_city():
    """Volksversammlung: lurs over the drums, the men strike their shields and sing."""
    A = "1:2 1:1 3:1 4:2 5:2 | 4:3 3:1 1:4 | 7,:2 1:1 3:1 4:2 3:2 | 1:8 | 5:2 5:1 7:1 1':2 7:2 | 5:3 4:1 5:4 | 4:2 3:1 4:1 3:2 7,:2 | 1:8"
    B = "1:4 5:4 | 4:2 5:2 7:4 | 1':4 7:2 5:2 | 4:4 5:4 | 1:4 5:4 | 7:2 1':2 3':4 | 1':2 7:2 5:2 4:2 | 5:8"
    ra, rb = "1 1 7, 1 3 1 7, 1", "1 7, 1 7, 1 3 7, 1"
    p = Piece("germanic_city", 50, "aeolian", 8, 174, 52, "forest", 62, [(47, 1.0), (51, 0.78)], 6)
    every = " ".join([ra, ra, rb, ra, rb])
    p.pluck("lyre", p.figure(["0:1 0 7 4 0 7 4 7", "0:1 0 7 4 0 4 7 4"], "1 1 1 1 " + every, 0, 1, 0.6) , -26, -0.25, 0.3, kind="gutlyre", ring=0.25)
    p.pluck("lead", p.tune(A, 4, 1, 0.7) + p.tune(A, 12, 1, 0.6), -22.5, 0.15, 0.3, kind="gutlyre", ring=0.4)
    p.blow("bone", p.tune(A, 12, 2, 0.55) + p.tune(A, 28, 2, 0.6), -23.5, 0.3, 0.45)
    p.blow("lur", p.tune(B, 20, 1, 0.7) + p.tune(B, 36, 1, 0.8), -21.5, -0.25, 0.55)
    p.blow("lur/2", p.tune(B, 36, 1, 0.7, shift=-3), -25, 0.35, 0.55)
    p.sing("men", p.tune(A, 28, 0, 0.8, plain=True), -22.5, vowel="o", size=9)
    p.sing("men/2", p.figure("0+4+7:8", " ".join([rb]), 36, 0, 0.7, legato=1), -26, vowel="a", size=6, poly=True)
    p.sing("men/3", p.drone("1", 0, 4, 0, 0.6) + p.drone("1", 20, 8, 0, 0.6), -28, vowel="u", size=6, poly=True)
    p.pluck("bass", p.figure("0:2 0:2 0:2 0:1 4:1", every, 4, -1, 0.7), -26.5, 0, 0.2, kind="bass", ring=0.2)
    p.strike("great", p.beat("B...B.b.", 0, 12, 0.65) + p.beat("B...B.b.|B..bB.bb", 12, 16, 0.85) + p.beat("B.......", 44, 3, 0.8), -24.5, 0, 0.45)
    p.strike("frame", p.beat("..T...T.|..T.t.Tt", 12, 16, 0.55), -30, -0.2, 0.35)
    p.strike("shields", p.beat("..W...WW", 28, 16, 0.6), -31, 0.3, 0.45)
    p.blow("lur/3", p.tune("5:4 1':4 | 1':8", 44, 1, 0.6), -24, -0.2, 0.7)
    p.bars = 47; return p


# ------------------------------------------------------------------------------------------------------------------------------- Thracians

@piece
def thracian_village():
    """Lied des Orpheus: seven slow beats, a lyre, a long flute, and women who sing close together."""
    A = "5:2 4:2 3:3 | 4:2 3:2 2:3 | 1:2 2:2 3:3 | 2:7 | 5:2 6:2 5:3m | 4:2 5:2 3:3 | 2:2 1:2 7,:3 | 1:7"
    B = "1':4 7:3 | 6:2m 5:5 | 4:2 5:2 6:3 | 5:7 | 1':2 2':2 1':3m | 7:2 6:2 5:3 | 4:2 3:2 2:3 | 1:7"
    ra, rb = "1 4, 1 5, 1 1 5, 1", "1 1 4, 5, 4, 5, 4, 1"
    p = Piece("thracian_village", 57, "harmonic", 7, 164, 48, "hall", 71, [(43, 1.0), (47, 0.7)], 5.5)
    p.pluck("arp", p.figure(["0:1 4 7 4 9 7 4", "0:1 4 7 9 7 4 7"], "1 1 5, 1 " + " ".join([ra, rb, ra, rb]), 0, 0, 0.5) + p.figure(["0:1 4 7 4 9 7 4"], "4, 5,", 36, 0, 0.5) + p.figure("0+4+7:7", "1", 38, 0, 0.5), -24, -0.25, 0.4, kind="lyra", ring=1.4)
    p.pluck("lead", p.tune(A, 4, 1, 0.7), -21.5, 0.15, 0.4, ring=0.9)
    p.blow("ney", p.tune(B.replace("5:7", "5:7f"), 12, 1, 0.6) + p.tune(A, 20, 1, 0.55) + p.tune("4:2 3:2 2:3t | 2:2 1:2 7,:3 | 1:7", 36, 1, 0.5), -21.5, 0.2, 0.5)
    p.sing("women", p.tune(B, 28, 1, 0.65, plain=True), -22.5, vowel="a", size=5, women=True)
    p.sing("women/2", p.tune("1':4 5:3 | 1':2 1':5 | 1':2 1':2 1':3 | 7:7 | 6:2 6:2 6:3 | 5:2 5:2 5:3 | 2:2 2:2 7,:3 | 1:7", 28, 1, 0.55), -26, vowel="a", size=4, women=True)
    p.sing("hum", p.figure("0:7", " ".join([ra, rb]), 20, 0, 0.45, legato=1), -29, vowel="m", size=5, poly=True)
    p.pluck("bass", p.figure("0:4 4:3", " ".join([ra, rb]), 20, -1, 0.55), -28, 0, 0.3, kind="bass", ring=0.8)
    p.bars = 39; return p


@piece
def thracian_city():
    """Reitertanz: two, two and three, bagpipe and double drum."""
    A = "5:2 4#:1 3:1 4#:3 | 3:1 2 3 4# 5:3m | 6:2g 5:1 4#:1 5:3 | 3:2g 2:2 1:3 | 5:2 4#:1 3:1 4#:3 | 5:1 6 7 6 5:3m | 4:1 3 2 3 4 2 7, | 1:4 1:3"
    B = "1':2 1':2g 7:1 6 5 | 6:2 7:2 5:3 | 6:1 5 4 5 6:3m | 5:4 5:3 | 1':2 2':2 1':1 7 6 | 5:1 6 7 6 5:3m | 4:1 3 2 3 4 3 2 | 1:4 1:3"
    ra, rb = "1 1 1 1 1 1 7, 1", "1 4, 4, 1 4, 1 7, 1"
    p = Piece("thracian_city", 50, "dorian", 7, 400, 104, "court", 72, [(98, 1.0), (102, 0.8)])
    lute = ["0+7:1 7 4+7 7 0+7 7 4", "0+7:1 7 4+7 7 0+4 7 7"]
    p.pluck("lute", p.figure(lute, "1 1 1 1 1 1 7, 1 " + " ".join([ra, ra, rb, rb, ra]) + " 1 1 1 1 1 1 1 1 " + " ".join([ra, rb, rb, ra]) , 0, 0, 0.6) + p.figure("0+4+7:7", "1", 88, 0, 0.7), -25.5, -0.3, 0.2, kind="lute", ring=0.1)
    p.blow("gaida", p.tune(A, 8, 1, 0.65) + p.tune(A, 16, 1, 0.65) + p.tune(A, 40, 1, 0.66) + p.tune(B, 64, 1, 0.68) + p.tune(A, 80, 1, 0.7), -21.5, 0.15, 0.3)
    p.blow("gaida/2", p.drone("1", 8, 16, 0, 0.45, 8) + p.drone("1", 40, 8, 0, 0.45, 8) + p.drone("1", 64, 24, 0, 0.45, 8), -30, 0.15, 0.3)
    p.blow("ney", p.tune(B, 24, 1, 0.65) + p.tune(B, 32, 1, 0.65) + p.tune(A, 56, 1, 0.62) + p.tune(B, 72, 1, 0.65), -22, -0.2, 0.35)
    p.pluck("lead", p.tune(B, 32, 1, 0.6) + p.tune(A, 56, 1, 0.6) + p.tune(B, 72, 1, 0.6), -23.5, 0.3, 0.25, kind="lyra", ring=0.1)
    p.sing("women", p.tune("5:7 | 5:4 4:3 | 3:7 | 2:4 3:3 | 5:7 | 7:4 6:3 | 5:7 | 5:7", 48, 1, 0.75), -22.5, vowel="a", size=6, women=True)
    p.sing("women/2", p.tune("1:7 | 1:4 1:3 | 2:7 | 1:4 1:3 | 4:7 | 5:4 4:3 | 4:7 | 5:7", 48, 1, 0.7), -24.5, vowel="a", size=5, women=True)
    p.pluck("bass", p.figure("0:2 4:2 0:3", " ".join([ra, ra, rb, rb, ra]), 8, -1, 0.7) + p.figure("0:2 4:2 0:3", " ".join([ra, rb, rb, ra]), 56, -1, 0.7), -26, 0, 0.12, kind="bass", ring=0.05)
    p.strike("tapan", p.beat("O.k.O.k", 4, 12, 0.6) + p.beat("O.k.OkK|O.kkOkK", 16, 16, 0.75) + p.beat("O......", 48, 7, 0.6) + p.beat("O.k.OkK|OkkkOkK", 56, 16, 0.8) + p.beat("O......", 88, 1, 0.9), -25.5, 0, 0.25)
    p.strike("jingle", p.beat("..R...R", 24, 16, 0.4) + p.beat("..R...R", 64, 24, 0.45), -34, 0.35, 0.3)
    p.bars = 89; return p


# ------------------------------------------------------------------------------------------------------------------------------- Scythians

def _overtones(p, bars):
    """The tunes of the deep voice: harmonics 6 to 12 above the held ground. (bar, length in bars, [(unit, harmonic)…])"""
    return [(p.at(b * p.bar), p.at((b + l) * p.bar) - p.at(b * p.bar) + 0.3, [(p.at(b * p.bar + u) - p.at(b * p.bar), 0, h) for u, h in mel]) for b, l, mel in bars]


@piece
def scythian_village():
    """Zelte im Wind: a deep throat, a fiddle with horsehair strings, a jaw harp."""
    A = "1:4s 3:1 4:1 5:2 | 5:6 4:1 3:1 | 4:3 5:1 7:2 5:2 | 4:8 | 5:3s 7:1 1':4 | 7:2 5:1 4:1 5:4 | 4:2 3:2 1:2 7,:2 | 1:8f"
    B = "1':5s 7:1 5:2 | 7:3 1':1 3':4 | 1':2 7:2 5:2 4:2 | 5:8 | 3':3s 1':1 7:4 | 1':2 7:1 5:1 4:4 | 5:1 4 3 1 3:2 7,:2 | 1:8f"
    p = Piece("scythian_village", 50, "aeolian", 8, 132, 36, "steppe", 81, [(31, 1.0), (35, 0.75)], 5.5)
    f0 = 440 * 2 ** ((38 - 69) / 12)
    p.desk.add("throat", throat(p.n, f0, _overtones(p, [(0, 2, []), (2, 2, [(0, 8), (4, 9), (6, 10), (8, 9), (10, 8), (12, 6)]), (4, 4, []), (8, 4, []), (12, 2, [(0, 12), (3, 10), (4, 9), (8, 8), (10, 9), (12, 8), (14, 6)]), (14, 2, [(0, 8), (2, 9), (4, 10), (6, 12), (8, 10), (10, 9), (12, 8)]),
                                                         (16, 4, []), (20, 4, []), (24, 4, []), (28, 3, [(0, 9), (4, 10), (8, 9), (12, 8), (16, 6), (18, 8)])]), p.r, 0.8), -24.5, -0.15, 0.35)
    p.blow("fiddle", p.tune(A, 4, 1, 0.65) + p.tune(B, 16, 1, 0.68), -21, 0.2, 0.45)
    p.blow("fiddle/2", p.drone("1", 4, 8, 0, 0.45, 2) + p.drone("1 5", 16, 8, 0, 0.45, 2), -29, 0.25, 0.4, poly=True)
    p.pluck("lute", p.figure(["0:1 7 4 7 0:2 7:2", "0:1 7 4 7 4:2 7:2"], "1 1 1 1 1 1 7, 1", 8 + 4, 0, 0.5) + p.figure(["0:1 7 4 7 0:2 7:2"], "1 3, 7, 1 3, 7, 7, 1 1 1 7, 1 1", 16, 0, 0.55), -25, -0.3, 0.25, kind="lute", ring=0.5)
    p.blow("bone", p.tune(A, 24, 2, 0.55), -22.5, 0.1, 0.6)
    beats = [(p.at(b * 8 + u), v, 600 + 180 * ((b + k) % 4), 1500 - 260 * (k % 3)) for b in range(10, 28) for k, (u, v) in enumerate(((0, 0.9), (2, 0.5), (3, 0.6), (4, 0.8), (6, 0.6)))]
    p.desk.add("jaw", jawharp(beats, p.n, f0 * 1.0, p.r), -29, 0.4, 0.3)
    p.strike("drum", p.beat("D...t...|D...t.t.", 16, 6, 0.45), -31, 0, 0.35)
    p.bars = 31; return p


@piece
def scythian_city():
    """Goldene Steppe: the horses run, and everybody else tries to keep up."""
    A = "1:3 3:3 4:3 5:3 | 5:5 4:1 3:3 1:3 | 4:3 5:3 7:3 5:3 | 4:9 -:3 | 5:3 7:3 1':5 7:1 | 5:3 4:3 5:6 | 4:5 3:1 1:3 7,:3 | 1:9 -:3"
    B = "1':6s 3':3 1':3 | 7:5 5:1 7:6 | 1':3 7:3 5:3 4:3 | 5:12 | 1':6s 3':3 4':3 | 3':5 1':1 7:6 | 5:3 7:1 5 4 3:3 1:3 | 1:12"
    ra, rb = "1 1 7, 7, 3 1 7, 1", "1 7, 1 1 1 3 7, 1"
    p = Piece("scythian_city", 50, "aeolian", 12, 396, 60, "steppe", 82, [(55, 1.0), (59, 0.8)])
    f0 = 440 * 2 ** ((38 - 69) / 12); every = " ".join([ra, ra, rb, ra, rb, ra])
    gallop = ["0+7:2 7:1 4+7:2 7:1 0+7:2 7:1 4+7:1 7 7", "0+7:2 7:1 4+7:1 7 7 0+7:2 7:1 4+7:2 7:1"]
    p.pluck("lute", p.figure(gallop, "1 1 1 1 " + every, 0, 0, 0.62) + p.figure("0+4+7:12", "1", 52, 0, 0.7), -24.5, -0.25, 0.22, kind="lute", ring=0.1)
    p.blow("fiddle", p.tune(A, 4, 1, 0.65) + p.tune(A, 12, 1, 0.65) + p.tune(B, 36, 1, 0.72) + p.tune(A, 44, 1, 0.7), -21, 0.2, 0.35)
    p.blow("bone", p.tune(B, 20, 1, 0.6) + p.tune(A, 44, 2, 0.5), -22.5, -0.2, 0.45)
    p.desk.add("throat", throat(p.n, f0, _overtones(p, [(0, 4, []), (4, 8, []), (20, 8, []), (28, 2, [(0, 8), (6, 9), (12, 10), (18, 9)]), (30, 2, [(0, 8), (3, 9), (6, 10), (9, 12), (12, 10), (18, 9)]), (32, 2, [(0, 12), (6, 10), (12, 9), (18, 8)]), (34, 2, [(0, 9), (6, 10), (9, 9), (12, 8)]), (36, 8, []), (44, 8, [])]), p.r, 0.9), -23.5, -0.1, 0.3)
    p.sing("riders", p.tune(B, 36, 0, 0.7, plain=True), -25, vowel="a", size=7)
    p.pluck("bass", p.figure("0:3 0:3 0:3 4:3", every, 4, -1, 0.7), -26.5, 0, 0.12, kind="bass", ring=0.05)
    p.strike("hooves", p.beat("H.hH.hH.hHhh", 2, 50, 0.6), -31, 0.25, 0.25)
    p.strike("drum", p.beat("D..t..D..t..", 4, 8, 0.6) + p.beat("D.tT..D.tT.t", 12, 40, 0.75), -26, 0, 0.25)
    p.strike("great", p.beat("B.....b.....", 20, 8, 0.6) + p.beat("B.....B..b..", 36, 16, 0.8) + p.beat("B...........", 52, 1, 0.9), -27, 0, 0.35)
    beats = [(p.at(b * 12 + u), v, 700 + 150 * (b % 5), 1500 - 200 * (k % 3)) for b in range(28, 36) for k, (u, v) in enumerate(((0, 0.9), (2, 0.5), (3, 0.7), (6, 0.9), (8, 0.5), (9, 0.7), (11, 0.5)))]
    p.desk.add("jaw", jawharp(beats, p.n, f0, p.r), -27, 0.35, 0.25)
    p.bars = 53; return p


# ------------------------------------------------------------------------------------------------------------------------------- Illyrians

@piece
def illyrian_village():
    """Abend in der Bucht: men hold one note while one of them tells."""
    A = "1:2 2:2 3:2 | 3:3g 2:1 1:2 | 2:2 3:2 4:2 | 3:6 | 5:3 4:1 3:2 | 4:2 3:2 2:2 | 3:2 2:1 1:1 7,:2 | 1:6"
    B = "5:4 6:2 | 5:2 4:2 3:2 | 4:3g 5:1 4:2 | 3:6 | 5:4 7:2 | 6:2 5:1 4:1 5:2 | 3:2 2:2 7,:2 | 1:6"
    ra, rb = "1 1 7, 3, 1 7, 7, 1", "1 1 7, 3, 3, 4, 7, 1"
    p = Piece("illyrian_village", 62, "dorian", 6, 140, 46, "bay", 91, [(41, 1.0), (45, 0.72)], 5.5)
    p.pluck("arp", p.figure(["0:1 4 7 9 7 4", "0:2 7:1 4:1 7:2"], "1 7, 1 1 " + " ".join([ra, rb, ra, rb]) + " 7, 1", 0, -1, 0.5) + p.figure("0+4+7:6", "1", 38, -1, 0.5), -24.5, -0.3, 0.35, kind="lute", ring=1.0)
    p.sing("men", p.tune(B, 12, 0, 0.7) + p.tune(A, 20, 0, 0.7), -21.5, vowel="a", size=2, spread=5)
    p.sing("iso", p.drone("1,", 12, 16, 0, 0.6, 2) + p.drone("1, 5,", 28, 8, 0, 0.6, 2), -26, vowel="o", size=6, poly=True)
    p.blow("diple", p.tune(A, 4, 0, 0.58) + p.tune(B, 28, 0, 0.6), -22, 0.25, 0.45, bright=-0.1)
    p.blow("diple/2", p.tune(A, 4, 0, 0.45, shift=-2) + p.tune(B, 28, 0, 0.5, shift=-2), -25.5, 0.35, 0.45, bright=-0.1)
    p.pluck("lead", p.tune(A, 20, 1, 0.5) + p.tune("3:2 2:2 7,:2 | 2:3 7,:3 | 1:6", 36, 1, 0.5), -24, 0.1, 0.4, kind="kinnor", ring=0.7)
    p.pluck("bass", p.figure("0:4 4:2", " ".join([rb, ra, rb]), 12, -2, 0.55), -28, 0, 0.3, kind="bass", ring=0.6)
    p.strike("drum", p.beat("D...t.", 20, 16, 0.35), -34, 0, 0.35)
    p.bars = 39; return p


@piece
def illyrian_city():
    """Die schnellen Schiffe: nine beats, the oars, and a song that is a boast."""
    A = "1:2 3:2 4:2 5:3g | 4:2 3:1 2:1 3:2 1:3 | 7,:2 1:2 2:2 3:3g | 2:2 1:1 7,:1 2:2 1:3 | 5:2 6:2 5:2 7:3 | 6:2 5:1 4:1 5:2 3:3 | 4:2 3:2 2:1 3:1 2:3 | 1:6 -:3"
    B = "5:4 4:2 3:3 | 4:4 5:2 3:3 | 2:2 3:2 4:2 3:3 | 2:6 -:3 | 5:4 7:2 6:3 | 5:2 4:2 3:2 5:3 | 4:2 3:2 2:2 7,:3 | 1:6 -:3"
    ra, rb = "1 1 7, 7, 3 1 7, 1", "1 4, 7, 5, 4, 1 7, 1"
    p = Piece("illyrian_city", 52, "dorian", 9, 348, 68, "bay", 92, [(63, 1.0), (67, 0.8)])
    every = " ".join([ra, ra, rb, ra, rb, ra, rb])
    p.pluck("lute", p.figure(["0+7:1 7 4+7 7 0+7 7 4+7 7 7", "0+7:1 7 4+7 7 0+7 7 4+9 7 4"], "1 1 7, 1 " + every, 0, 0, 0.6) + p.figure("0+4+7:9", "1", 60, 0, 0.7), -25, -0.3, 0.2, kind="lute", ring=0.12)
    p.blow("diple", p.tune(A, 4, 1, 0.62) + p.tune(A, 28, 1, 0.62) + p.tune(A, 44, 1, 0.66), -21.5, 0.25, 0.3)
    p.blow("diple/2", p.tune(A, 12, 1, 0.55, shift=0) + p.tune(A, 28, 1, 0.5, shift=-2) + p.tune(A, 44, 1, 0.5, shift=-2), -24.5, 0.1, 0.3)
    p.pluck("lead", p.tune(A, 12, 1, 0.65), -23, -0.1, 0.25, kind="kinnor", ring=0.15)
    p.sing("men", p.tune(B, 20, 0, 0.75) + p.tune(B, 36, 0, 0.78) + p.tune(B, 52, 0, 0.82), -21.5, vowel="a", size=8)
    p.sing("men/2", p.tune(B, 36, 0, 0.65, shift=-2) + p.tune(B, 52, 0, 0.7, shift=-2), -25, vowel="o", size=5)
    p.sing("iso", p.drone("1", 20, 8, 0, 0.55, 2) + p.drone("1", 36, 8, 0, 0.55, 2) + p.drone("1", 52, 8, 0, 0.55, 2), -28, vowel="o", size=5, poly=True)
    p.blow("shell", p.tune("1:9 | 5:9", 2, 1, 0.65) + p.tune("5:4 1':5", 27, 1, 0.65) + p.tune("5:4 1':5", 51, 1, 0.65), -26, -0.4, 0.65)
    p.pluck("bass", p.figure("0:2 4:2 0:2 4:3", every, 4, -1, 0.7), -26, 0, 0.15, kind="bass", ring=0.08)
    p.strike("drum", p.beat("D.T.D.T.t", 4, 8, 0.6) + p.beat("D.T.D.TtT|D.TtD.TtT", 12, 24, 0.72), -26, 0, 0.25)
    p.strike("oars", p.beat("B...B....", 20, 40, 0.75) + p.beat("B........", 60, 1, 0.9), -27, 0, 0.4)
    p.strike("wood", p.beat("..w...w.w", 28, 32, 0.5), -34, 0.35, 0.3)
    p.bars = 61; return p
