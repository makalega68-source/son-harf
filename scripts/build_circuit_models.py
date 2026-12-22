"""Original low-poly, articulated game models. No downloads or licensed stock assets.

Writes glTF 2.0 binary meshes with named rigid rigs and animation clips. Repeated geometry
shares vertex buffers. Run from the repository root with Python 3; no extra packages.
"""
from pathlib import Path
import json
import math
import struct


class Model:
    def __init__(self):
        self.doc = {"asset": {"version": "2.0", "generator": "Kelime Tahti original studio rig"},
                    "scene": 0, "scenes": [{"nodes": [0]}], "nodes": [{"name": "StudioRoot", "children": []}],
                    "meshes": [], "materials": [], "accessors": [], "bufferViews": [], "animations": []}
        self.data = bytearray()
        self.cache = {}
        self.triangles = 0

    def material(self, name, color, metal=0, rough=.35, glow=False):
        m = {"name": name, "pbrMetallicRoughness": {"baseColorFactor": [*color, 1],
             "metallicFactor": metal, "roughnessFactor": rough}, "doubleSided": False}
        if glow:
            m["emissiveFactor"] = [x * .3 for x in color]
        self.doc["materials"].append(m)
        return len(self.doc["materials"]) - 1

    def buffer(self, values, kind, width, extrema=False):
        while len(self.data) % 4:
            self.data.append(0)
        start = len(self.data)
        self.data.extend(struct.pack("<" + ("f" if kind == 5126 else "H") * len(values), *values))
        view = len(self.doc["bufferViews"])
        self.doc["bufferViews"].append({"buffer": 0, "byteOffset": start, "byteLength": len(self.data) - start})
        a = {"bufferView": view, "componentType": kind, "count": len(values) // width,
             "type": {1: "SCALAR", 3: "VEC3", 4: "VEC4"}[width]}
        if extrema:
            a["min"] = [min(values[j::width]) for j in range(width)]
            a["max"] = [max(values[j::width]) for j in range(width)]
        self.doc["accessors"].append(a)
        return len(self.doc["accessors"]) - 1

    def mesh(self, shape, material):
        key = shape, material
        if key in self.cache:
            return self.cache[key]
        verts, normals, indices = geometry(shape)
        primitive = {"attributes": {"POSITION": self.buffer(verts, 5126, 3, True),
                     "NORMAL": self.buffer(normals, 5126, 3)},
                     "indices": self.buffer(indices, 5123, 1), "material": material}
        self.doc["meshes"].append({"name": shape, "primitives": [primitive]})
        mesh = len(self.doc["meshes"]) - 1
        self.cache[key] = mesh
        self.triangles += len(indices) // 3
        return mesh

    def node(self, name, parent=0, position=(0, 0, 0), scale=(1, 1, 1), shape=None, material=0, rotation=None):
        n = {"name": name, "translation": list(position), "scale": list(scale)}
        if shape:
            n["mesh"] = self.mesh(shape, material)
        if rotation:
            n["rotation"] = rotation
        index = len(self.doc["nodes"])
        self.doc["nodes"].append(n)
        self.doc["nodes"][parent].setdefault("children", []).append(index)
        return index

    def clip(self, name, tracks):
        anim = {"name": name, "channels": [], "samplers": []}
        for node, path, keys in tracks:
            sampler = len(anim["samplers"])
            times = self.buffer([k[0] for k in keys], 5126, 1, True)
            values = self.buffer([x for _, v in keys for x in v], 5126, 4 if path == "rotation" else 3)
            anim["samplers"].append({"input": times, "output": values, "interpolation": "LINEAR"})
            anim["channels"].append({"sampler": sampler, "target": {"node": node, "path": path}})
        self.doc["animations"].append(anim)

    def write(self, path):
        self.doc["buffers"] = [{"byteLength": len(self.data)}]
        j = json.dumps(self.doc, separators=(",", ":")).encode()
        j += b" " * (-len(j) % 4)
        b = bytes(self.data) + b"\0" * (-len(self.data) % 4)
        out = struct.pack("<III", 0x46546C67, 2, 12 + 8 + len(j) + 8 + len(b))
        out += struct.pack("<II", len(j), 0x4E4F534A) + j
        out += struct.pack("<II", len(b), 0x004E4942) + b
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(out)
        print(path.name, len(out), "bytes;", len(self.doc["nodes"]), "rig nodes;", self.triangles, "shared mesh triangles")


def quat(axis, angle):
    a = math.radians(angle) / 2
    return [axis[0] * math.sin(a), axis[1] * math.sin(a), axis[2] * math.sin(a), math.cos(a)]


def geometry(shape):
    v, n, ix = [], [], []
    if shape == "box":
        for normal, corners in [((0, 0, 1), [(-1,-1,1),(1,-1,1),(1,1,1),(-1,1,1)]),
                                ((0,0,-1), [(1,-1,-1),(-1,-1,-1),(-1,1,-1),(1,1,-1)]),
                                ((1,0,0), [(1,-1,1),(1,-1,-1),(1,1,-1),(1,1,1)]),
                                ((-1,0,0), [(-1,-1,-1),(-1,-1,1),(-1,1,1),(-1,1,-1)]),
                                ((0,1,0), [(-1,1,1),(1,1,1),(1,1,-1),(-1,1,-1)]),
                                ((0,-1,0), [(-1,-1,-1),(1,-1,-1),(1,-1,1),(-1,-1,1)])]:
            base = len(v) // 3
            v.extend(x for p in corners for x in p)
            n.extend(normal * 4)
            ix.extend(base + i for i in [0,1,2,0,2,3])
    elif shape in ("sphere", "gem"):
        slices, rings = (24, 14) if shape == "sphere" else (10, 6)
        for i in range(rings + 1):
            phi = math.pi * i / rings
            for j in range(slices + 1):
                theta = math.pi * 2 * j / slices
                p = (math.sin(phi) * math.cos(theta), math.cos(phi), math.sin(phi) * math.sin(theta))
                v.extend(p); n.extend(p)
        for i in range(rings):
            for j in range(slices):
                a = i * (slices + 1) + j; b = a + slices + 1
                ix.extend([a, a+1, b, a+1, b+1, b])
    else:
        # Closed cylinder or a cone, including correct flat end-cap normals.
        slices = 20
        top = 0 if shape == "cone" else 1
        slope = (1-top) / 2
        d = math.sqrt(1+slope*slope)
        for j in range(slices + 1):
            a = math.pi * 2 * j / slices; x, z = math.cos(a), math.sin(a)
            for y, r in [(-1,1),(1,top)]:
                v.extend((r*x,y,r*z)); n.extend((x/d,slope/d,z/d))
        for j in range(slices):
            a = j * 2; ix.extend([a,a+1,a+2,a+1,a+3,a+2])
        for y, radius, sign in [(-1,1,-1),(1,top,1)]:
            if radius == 0:
                continue
            center = len(v)//3; v.extend((0,y,0)); n.extend((0,sign,0))
            for j in range(slices+1):
                a=math.pi*2*j/slices; v.extend((radius*math.cos(a),y,radius*math.sin(a))); n.extend((0,sign,0))
            for j in range(slices):
                tri=[center,center+1+j,center+2+j]
                ix.extend(tri if sign<0 else tri[::-1])
    return v,n,ix


def obi(path):
    m = Model()
    navy = m.material("Midnight enamel", (.045,.13,.27), .38, .19)
    cyan = m.material("Azure porcelain", (.07,.57,.78), .24, .23)
    gold = m.material("Brushed champagne gold", (.92,.64,.22), .80, .24)
    white = m.material("Warm pearl", (.96,.97,1), .12, .23)
    iris = m.material("Turquoise iris", (.03,.74,.92), .35, .18)
    ink = m.material("Velvet ink", (.009,.017,.042), .02, .35)
    pink = m.material("Rose", (.88,.25,.39), .08, .32)
    paper = m.material("Ivory paper", (.99,.92,.73), 0, .65)
    body = m.node("BodyRig", position=(0,.03,0))
    m.node("ObiBody", body, scale=(.68,.64,.47), shape="sphere", material=navy)
    m.node("LowerBelly", body, position=(0,-.35,.22),scale=(.43,.26,.29),shape="sphere",material=cyan)
    for side in [-1,1]:
        eye = m.node("Eye"+str(side),body,position=(side*.235,.13,.408))
        m.node("Pearl",eye,scale=(.191,.232,.124),shape="sphere",material=white)
        m.node("Iris",eye,position=(-side*.016,-.01,.108),scale=(.09,.134,.046),shape="sphere",material=iris)
        m.node("Pupil",eye,position=(-side*.014,-.009,.143),scale=(.045,.078,.018),shape="sphere",material=ink)
        m.node("Catchlight",eye,position=(-.035,.038,.159),scale=(.021,.024,.012),shape="sphere",material=white)
        m.node("Brow"+str(side),body,position=(side*.235,.416,.39),scale=(.142,.024,.034),shape="sphere",material=gold,rotation=quat((0,0,1),side*-9))
        m.node("Cheek"+str(side),body,position=(side*.41,-.085,.359),scale=(.081,.032,.025),shape="sphere",material=pink)
        hand = m.node("Hand"+str(side),body,position=(side*.82,-.15,.15))
        m.node("Palm",hand,scale=(.14,.15,.12),shape="sphere",material=white)
        for j in range(3):
            m.node("Finger",hand,position=((j-1)*.063,.122,.01),scale=(.044,.075,.055),shape="sphere",material=white)
        m.node("Thumb",hand,position=(-side*.13,.01,.01),scale=(.066,.07,.057),shape="sphere",material=white)
        m.node("Cuff",hand,position=(0,-.115,0),scale=(.115,.036,.11),shape="cylinder",material=gold)
        m.node("Boot",body,position=(side*.275,-.59,.09),scale=(.19,.11,.26),shape="sphere",material=cyan)
    m.node("Mouth",body,position=(0,-.14,.478),scale=(.115,.042,.025),shape="sphere",material=ink)
    m.node("Smile",body,position=(0,-.156,.494),scale=(.072,.012,.009),shape="sphere",material=pink)
    crown = m.node("Crown",body,position=(0,.625,0),rotation=quat((0,0,1),-6))
    m.node("CrownBand",crown,scale=(.365,.055,.325),shape="cylinder",material=gold)
    for j in range(5):
        a = math.pi*2*j/5
        m.node("CrownPoint",crown,position=(math.cos(a)*.29,.16,math.sin(a)*.26),scale=(.09,.17,.08),shape="cone",material=gold)
        m.node("CrownGem",crown,position=(math.cos(a)*.29,.34,math.sin(a)*.26),scale=(.043,.043,.043),shape="gem",material=iris)
    book=m.node("MagicBook",body,position=(0,-.44,.65),rotation=quat((1,0,0),-22))
    for side in [-1,1]:
        page=m.node("PageRig",book,position=(side*.16,0,0),rotation=quat((0,0,1),side*12))
        m.node("LeatherCover",page,position=(0,-.025,0),scale=(.168,.025,.19),shape="box",material=navy)
        m.node("GiltPages",page,scale=(.154,.019,.174),shape="box",material=paper)
        for line in range(4):
            m.node("PageInk",page,position=(0,.021,-.09+line*.055),scale=(.10,.002,.004),shape="box",material=gold)
    names={n["name"]:i for i,n in enumerate(m.doc["nodes"])}
    for clip in ["Idle","Win","Lose","Surprise","Excited"]:
        tracks=[]
        times=[0,.25,.5,.85,1.2,1.65,2.2,3]
        amp={"Idle":.025,"Win":.17,"Lose":.005,"Surprise":.08,"Excited":.10}[clip]
        tracks.append((body,"translation",[(t,[0,.03+amp*math.sin(t*math.pi*(3 if clip in ("Win","Excited") else 1))-(.10 if clip=="Lose" else 0),0])for t in times]))
        for side in [-1,1]:
            tracks.append((names["Hand"+str(side)],"rotation",[(t,quat((0,0,1),side*(65 if clip=="Win" else 24 if clip=="Surprise" else -15 if clip=="Lose" else 10)*math.sin(t*math.pi*2)))for t in times]))
            tracks.append((names["Eye"+str(side)],"scale",[(0,[1,1,1]),(1.6,[1,1,1]),(1.68,[1,.08,1]),(1.8,[1,1,1]),(3,[1,1,1])]))
        mouth=m.doc["nodes"][names["Mouth"]]["scale"]
        tracks.append((names["Mouth"],"scale",[(0,mouth),(.3,[.10,.10 if clip=="Surprise" else .07 if clip=="Win" else .022 if clip=="Lose" else .042,.025]),(2.2,mouth),(3,mouth)]))
        tracks.append((body,"rotation",[(t,quat((0,0,1),(-7 if clip=="Lose" else math.sin(t*2)*3)))for t in times]))
        m.clip(clip,tracks)
    m.write(path)


def castles(path):
    m=Model()
    stone=m.material("Sandstone",(.67,.72,.75),.12,.7)
    dark=m.material("Slate",(.11,.22,.31),.25,.4)
    gold=m.material("Brass",(.87,.63,.25),.65,.32)
    blue=m.material("Azure banners",(.05,.68,.83),.12,.45)
    red=m.material("Vermilion banners",(.92,.28,.22),.12,.45)
    earth=m.material("Island bedrock",(.09,.18,.21),.1,.9)
    m.node("Island",position=(0,-.68,0),scale=(2.8,.14,1.05),shape="sphere",material=earth)
    for slot in range(3):
        rig=m.node("Castle"+str(slot),position=((slot-1)*1.9,-.3,0))
        wall=m.node("Wall"+str(slot),rig)
        m.node("Curtain",wall,position=(0,-.04,0),scale=(.63,.31,.28),shape="box",material=stone)
        m.node("Gate",wall,position=(0,-.13,.294),scale=(.15,.21,.025),shape="box",material=dark)
        for x in [-.55,.55]:
            m.node("Tower",rig,position=(x,.05,0),scale=(.23,.43,.26),shape="cylinder",material=stone)
            m.node("TowerRim",rig,position=(x,.5,0),scale=(.255,.055,.28),shape="cylinder",material=gold)
            for j in [-1,0,1]:
                m.node("Battlement",rig,position=(x+j*.16,.60,0),scale=(.045,.065,.21),shape="box",material=stone)
        for j in [-2,-1,0,1,2]:
            m.node("WallTooth",wall,position=(j*.21,.31,.01),scale=(.06,.075,.28),shape="box",material=stone)
        m.node("Flagpole",rig,position=(0,.60,0),scale=(.018,.40,.018),shape="cylinder",material=gold)
        for side,material in [(-1,gold),(0,blue),(1,red)]:
            m.node(f"Flag{slot}_{side}",rig,position=(.21,.84,0),scale=(.20,.105,.014),shape="box",material=material)
    tracks=[]
    for side,material in [(-1,blue),(1,red)]:
        for j in range(4):
            p=(side*(1.9+j*.15),-.53,.60)
            rig=m.node("Soldier",position=p)
            m.node("Armor",rig,scale=(.045,.075,.04),shape="cylinder",material=material)
            m.node("Helmet",rig,position=(0,.1,0),scale=(.048,.046,.05),shape="sphere",material=gold)
            tracks.append((rig,"translation",[(0,p),(.5,[p[0]-side*.2,p[1]+.03,p[2]]),(1,[p[0]-side*.4,p[1],p[2]]),(2,p),(3,p)]))
    m.clip("Idle",tracks)
    m.write(path)


def press(path):
    m=Model()
    steel=m.material("Blue anodized steel",(.10,.22,.33),.75,.28)
    brass=m.material("Brushed brass",(.91,.65,.27),.8,.28)
    ivory=m.material("Ivory keycaps",(.97,.91,.72),.12,.31)
    rubber=m.material("Belt",(.019,.042,.064),.08,.75)
    m.node("Bed",position=(0,-.50,0),scale=(1.5,.13,.58),shape="box",material=steel)
    m.node("Conveyor",position=(0,-.33,.06),scale=(1.40,.04,.43),shape="box",material=rubber)
    for x in [-1.25,1.25]:
        m.node("Column",position=(x,.1,-.2),scale=(.09,.68,.10),shape="box",material=brass)
        m.node("Foot",position=(x,-.70,0),scale=(.25,.075,.45),shape="box",material=steel)
    m.node("Crosshead",position=(0,.82,-.2),scale=(1.43,.14,.23),shape="box",material=steel)
    ram=m.node("Ram",position=(0,.39,-.12))
    for x in [-.65,.65]:
        m.node("Piston",ram,position=(x,.13,0),scale=(.055,.22,.055),shape="cylinder",material=brass)
    m.node("PressDie",ram,position=(0,-.12,0),scale=(1.02,.11,.31),shape="box",material=brass)
    for j in range(7):
        m.node("LetterTile",position=((j-3)*.34,-.23,.2),scale=(.145,.075,.20),shape="box",material=ivory)
    m.clip("Idle",[(ram,"translation",[(0,[0,.39,-.12]),(1.5,[0,.415,-.12]),(3,[0,.39,-.12])])])
    m.clip("Press",[(ram,"translation",[(0,[0,.39,-.12]),(.18,[0,.0,-.12]),(.35,[0,.0,-.12]),(.7,[0,.39,-.12]),(1,[0,.39,-.12])])])
    m.write(path)


if __name__ == "__main__":
    root=Path("app/src/main/assets/models/circuit")
    obi(root/"obi.glb")
    castles(root/"castles.glb")
    press(root/"press.glb")
