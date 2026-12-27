#!/usr/bin/env python3
"""model/*.glb -> 앱이 바로 읽는 형식(assets/<폴더>/model.bin + 텍스처)과 cpp/bones.h

사용법: python3 tools/convert_model.py
numpy 만 있으면 됩니다. 두 캐릭터가 같은 뼈 번호와 표정 번호를 쓰고, 한쪽에만 있는 뼈는 없는 것으로 적어 둡니다.
"""
import json, os, re, struct, sys
import numpy as np

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, "app", "src", "main", "assets")
HDR = os.path.join(ROOT, "app", "src", "main", "cpp", "bones.h")
CHARS = [("claudechan.glb", "chara"), ("gemchan.glb", "gem")]
# 엔진이 쓰는 표정: 이름, 모델 안의 표정 이름
MORPHS = [("SMILE", "활짝웃음"), ("ANNOYED", "짜증"), ("FLAT", "무표정"), ("SURPRISE", "놀람"), ("SHY", "부끄러움"), ("BLINK", "눈깜빡임"), ("WINK_L", "윙크_왼쪽"), ("WINK_R", "윙크_오른쪽"),
          ("A", "입_아"), ("I", "입_이"), ("U", "입_우"), ("E", "입_에"), ("O", "입_오"), ("CHU", "뽀뽀"), ("GLARE", "매섭게_째려봄"), ("SMIRK", "비웃음"), ("SPARK", "번뜩임"), ("FLUSTER", "당황")]
OWN = {"gem": {"FLAT": "시큰둥"}}   # 같은 자리에 다른 표정을 쓰는 캐릭터
ORDER = {"Body": 0, "Face_1": 1, "Sweater": 2, "Top": 2, "Skirt": 3, "Tights": 4, "Shoes": 5, "Feet": 6, "Jacket": 7, "Hair_2": 8, "Hair_1": 9}
TYPES = {5120: np.int8, 5121: np.uint8, 5122: np.int16, 5123: np.uint16, 5125: np.uint32, 5126: np.float32}
NC = {"SCALAR": 1, "VEC2": 2, "VEC3": 3, "VEC4": 4, "MAT4": 16}


class Glb:
    def __init__(self, path):
        d = open(path, "rb").read(); n = struct.unpack("<I", d[12:16])[0]
        self.J = json.loads(d[20:20 + n]); self.B = d[20 + n + 8:]; self.N = self.J["nodes"]
        self.parent = {c: i for i, q in enumerate(self.N) for c in q.get("children", [])}; self.W = {}
        # 뼈: 모든 스킨에 나오는 것을 모아서 부모부터
        js = []
        for s in self.J["skins"]:
            for q in s["joints"]:
                if q not in js: js.append(q)
        order = {q: k for k, q in enumerate(js)}; js.sort(key=lambda i: (self.depth(i), order[i])); self.joints = js

    def depth(self, i): return 0 if i not in self.parent else 1 + self.depth(self.parent[i])

    def acc(self, i):
        J, B = self.J, self.B; a = J["accessors"][i]; t = TYPES[a["componentType"]]; c = NC[a["type"]]; cnt = a["count"]
        if "bufferView" in a:
            v = J["bufferViews"][a["bufferView"]]; off = v.get("byteOffset", 0) + a.get("byteOffset", 0); st = v.get("byteStride", 0); sz = np.dtype(t).itemsize * c
            r = np.stack([np.frombuffer(B, t, c, off + k * st) for k in range(cnt)]) if st and st != sz else np.frombuffer(B, t, cnt * c, off).reshape(cnt, c)
        else: r = np.zeros((cnt, c), t)
        r = r.copy()
        if "sparse" in a:
            s = a["sparse"]; v = J["bufferViews"]; iv, vv = v[s["indices"]["bufferView"]], v[s["values"]["bufferView"]]
            idx = np.frombuffer(B, TYPES[s["indices"]["componentType"]], s["count"], iv.get("byteOffset", 0) + s["indices"].get("byteOffset", 0))
            r[idx] = np.frombuffer(B, t, s["count"] * c, vv.get("byteOffset", 0) + s["values"].get("byteOffset", 0)).reshape(-1, c)
        return r.astype(np.float32) / np.iinfo(t).max if a.get("normalized") else r

    def local(self, nd):
        if "matrix" in nd: return np.array(nd["matrix"], float).reshape(4, 4).T
        t = nd.get("translation", [0, 0, 0]); x, y, z, w = nd.get("rotation", [0, 0, 0, 1]); s = nd.get("scale", [1, 1, 1])
        R = np.array([[1 - 2 * (y * y + z * z), 2 * (x * y - z * w), 2 * (x * z + y * w)],
                      [2 * (x * y + z * w), 1 - 2 * (x * x + z * z), 2 * (y * z - x * w)],
                      [2 * (x * z - y * w), 2 * (y * z + x * w), 1 - 2 * (x * x + y * y)]])
        M = np.eye(4); M[:3, :3] = R * np.array(s); M[:3, 3] = t; return M

    def world(self, i):
        if i not in self.W: self.W[i] = (self.world(self.parent[i]) if i in self.parent else np.eye(4)) @ self.local(self.N[i])
        return self.W[i]


def smooth_normals(P, I):
    key = np.round(P * 1e5).astype(np.int64); _, inv = np.unique(key, axis=0, return_inverse=True); inv = inv.reshape(-1)
    T = I.reshape(-1, 3); a, b, c = P[T[:, 0]], P[T[:, 1]], P[T[:, 2]]; fn = np.cross(b - a, c - a)
    acc_ = np.zeros((inv.max() + 1, 3))
    for k in range(3): np.add.at(acc_, inv[T[:, k]], fn)
    r = acc_[inv]; return r / np.maximum(np.linalg.norm(r, axis=1, keepdims=True), 1e-20)


def convert(g, names, out):
    J, B, N = g.J, g.B, g.N; own = OWN.get(os.path.basename(os.path.normpath(out)), {}); os.makedirs(out, exist_ok=True)
    for f in os.listdir(out): os.remove(os.path.join(out, f))
    at = {N[q]["name"]: q for q in g.joints}; bi = {q: names.index(N[q]["name"]) for q in g.joints}
    bones = [(bi.get(g.parent.get(at[n]), -1), g.world(at[n])[:3, 3]) if n in at else (-1, np.zeros(3)) for n in names]
    texs = []
    def tex(t):
        im = J["images"][J["textures"][t["index"]]["source"]]; v = J["bufferViews"][im["bufferView"]]; raw = B[v.get("byteOffset", 0):v.get("byteOffset", 0) + v["byteLength"]]
        for k, (nm, r) in enumerate(texs):
            if r == raw: return k
        nm = "t%d.%s" % (len(texs), "jpg" if raw[:2] == b"\xff\xd8" else "png"); texs.append((nm, raw)); open(os.path.join(out, nm), "wb").write(raw); return len(texs) - 1
    meshes = []
    for i, nd in enumerate(N):
        if "mesh" not in nd: continue
        m = J["meshes"][nd["mesh"]]; pr = m["primitives"][0]; A = pr["attributes"]; mat = J["materials"][pr["material"]]
        P = g.acc(A["POSITION"]).astype(np.float64); I = g.acc(pr["indices"]).reshape(-1).astype(np.int64); V = len(P)
        nm = nd["name"]; outline = "Outline" in nm or nm == "Face_3"; deco = nm.startswith("Curve001")
        if deco: nm = "Deco%d" % (sum(x["name"].startswith("Deco") for x in meshes) + 1)
        if "skin" in nd:
            jt = g.acc(A["JOINTS_0"]).astype(int); wt = g.acc(A["WEIGHTS_0"]).astype(float)
            sk = np.array([bi[q] for q in J["skins"][nd["skin"]]["joints"]]); jt = sk[jt]; jt[wt <= 0] = 0; nr = g.acc(A["NORMAL"]).astype(float) if "NORMAL" in A else None
        else:
            M = g.world(i); P = P @ M[:3, :3].T + M[:3, 3]; nr = g.acc(A["NORMAL"]).astype(float) @ np.linalg.inv(M[:3, :3]); nr /= np.linalg.norm(nr, axis=1, keepdims=True)
            jt = np.zeros((V, 4), int); jt[:, 0] = bi[g.parent[i]]; wt = np.zeros((V, 4)); wt[:, 0] = 1
        if outline: nr = -smooth_normals(P, I)      # 뒤집힌 껍질이라 바깥쪽은 반대 방향
        elif nr is None: nr = smooth_normals(P, I)
        uv = g.acc(A["TEXCOORD_0"]).astype(np.float32) if "TEXCOORD_0" in A else np.zeros((V, 2), np.float32)
        wt = wt / wt.sum(1, keepdims=True); w8 = np.floor(wt * 255 + .5).astype(int); w8[np.arange(V), wt.argmax(1)] += 255 - w8.sum(1)
        pm = mat["pbrMetallicRoughness"]; col = np.array(pm.get("baseColorFactor", [1, 1, 1, 1]), float); col[:3] = col[:3] ** (1 / 2.2)
        fl = (1 if mat.get("alphaMode") == "MASK" else 0) | (2 if mat.get("alphaMode") == "BLEND" else 0) | (4 if mat.get("doubleSided") else 0) | (8 if outline else 0) | (16 if deco else 0)
        t = tex(pm["baseColorTexture"]) if "baseColorTexture" in pm else -1; tg = []; ex = m.get("extras", {})
        if "targets" in pr:
            have = ex["targetNames"]
            for k, w in MORPHS:
                w = own.get(k, w)
                if w not in have: tg.append((np.zeros(0, int), np.zeros((0, 3), np.float32))); continue
                dp = g.acc(pr["targets"][have.index(w)]["POSITION"]).astype(np.float32); ix = np.where(np.abs(dp).max(1) > 1e-7)[0]; tg.append((ix, dp[ix]))
        meshes.append(dict(name=nm, P=P, N=nr, uv=uv, j=jt, w=w8, I=I, col=col, fl=fl, tex=t, tg=tg, tail=ex.get("brow", 0)))   # brow: 끝에 모아 둔 눈썹·속눈썹의 점 개수
    meshes.sort(key=lambda q: (q["fl"] & 2, q["fl"] & 8, ORDER.get(q["name"], 20)))

    o = bytearray(b"CCH2"); o += struct.pack("<4I", len(bones), len(texs), len(meshes), len(MORPHS))
    for p, r in bones: o += struct.pack("<i3f", p, *r)
    S = lambda s: struct.pack("<B", len(s.encode())) + s.encode()
    for nm, _ in texs: o += S(nm)
    for q in meshes:
        V = len(q["P"]); assert V < 65536
        o += S(q["name"]) + struct.pack("<iI4fIII", q["tex"], q["fl"], *q["col"], V, len(q["I"]), q["tail"])
        vb = np.zeros(V, dtype=[("p", "<f4", 3), ("n", "i1", 4), ("uv", "<f4", 2), ("j", "u1", 4), ("w", "u1", 4)])
        vb["p"] = q["P"]; vb["n"][:, :3] = np.clip(np.round(q["N"] * 127), -127, 127); vb["uv"] = q["uv"]; vb["j"] = q["j"]; vb["w"] = q["w"]
        o += vb.tobytes() + q["I"].astype("<u2").tobytes() + struct.pack("<I", len(q["tg"]))
        for ix, dp in q["tg"]: o += struct.pack("<I", len(ix)) + ix.astype("<u2").tobytes() + dp.astype("<f4").tobytes()
    open(os.path.join(out, "model.bin"), "wb").write(o)
    print(os.path.basename(out), "bones", sum(n in at for n in names), "tex", [(a, len(b)) for a, b in texs])
    for q in meshes: print("  %-16s v%6d t%6d tex%3d fl%3d col %s" % (q["name"], len(q["P"]), len(q["I"]) // 3, q["tex"], q["fl"], q["col"].round(2)))
    print("  삼각형", sum(len(q["I"]) // 3 for q in meshes), "model.bin", len(o))


def main(chars, hdr):
    gs = [Glb(p) for p, _ in chars]; names = []
    for g in gs: names += [n for n in (g.N[q]["name"] for q in g.joints) if n not in names]
    names.append("Prop")                                # 손에 쥐거나 튕기는 물건이 붙는 자리. 모델에는 없음
    assert len(names) < 256
    for g, (_, out) in zip(gs, chars): convert(g, names, out)
    def after(n):                                       # 같은 사슬의 다음 뼈: Skirt_F1 → Skirt_F2, Strap1_L → Strap2_L
        q = re.match(r"^(.*?)(\d)(_[LR])?$", n); nx = q and "%s%d%s" % (q[1], int(q[2]) + 1, q[3] or ""); return names.index(nx) if nx in names else -1
    h = "// tools/convert_model.py 가 만드는 파일. 직접 고치지 마세요.\n#pragma once\nenum Bone {\n" + "".join("  B_%s = %d,\n" % (s, k) for k, s in enumerate(names)) + "  BONE_COUNT = %d\n};\n" % len(names)
    h += "// 같은 사슬의 다음 뼈. 없으면 -1\nstatic const short BONE_NEXT[BONE_COUNT] = {" + ", ".join(str(after(n)) for n in names) + "};\n"
    h += "// 표정 순서: " + ", ".join(b for _, b in MORPHS) + "\nenum Morph { " + ", ".join("MF_" + a for a, _ in MORPHS) + ", MORPH_COUNT };\n"
    open(hdr, "w").write(h); print("뼈", len(names))


if __name__ == "__main__":
    if len(sys.argv) > 1: main([(sys.argv[k], sys.argv[k + 1]) for k in range(2, len(sys.argv) - 1, 2)], sys.argv[1])   # 시험용: 헤더, (모델, 폴더)…
    else: main([(os.path.join(ROOT, "model", a), os.path.join(ASSETS, b)) for a, b in CHARS], HDR)
