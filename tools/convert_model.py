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


# ───────── 멀리서(작게) 보일 때 쓰는 가벼운 모양 ─────────
# 점은 그대로 두고 삼각형만 합쳐서 줄인다. 원래 모양에서 벗어나는 거리(m)를 단계마다 정해 두고, 앱은 화면에서 1픽셀이 안 되는 단계를 골라 씀
STEPS = [.0006, .0012, .0019, .0030, .0045]
THIN = {"Skirt": 2.6, "Outline_2": 2.0, "Outline_1": 1.5}      # 얇은 끈이나 겹친 천이 있어서 조금만 어긋나도 티가 나는 것들은 차이를 더 크게 침
def _mo():
    import ctypes as C, meshoptimizer                   # pip install meshoptimizer
    from meshoptimizer import simplifier, optimizer
    P, Z = C.c_void_p, C.c_size_t; f = simplifier.lib.meshopt_simplifyWithAttributes; f.restype = Z; f.argtypes = [P, P, Z, P, Z, Z, P, Z, P, Z, P, Z, C.c_float, C.c_uint, P]
    c = optimizer.lib.meshopt_optimizeVertexCache; c.restype = None; c.argtypes = [P, P, Z, Z]; return f, c, meshoptimizer.SIMPLIFY_ERROR_ABSOLUTE | meshoptimizer.SIMPLIFY_PRUNE

def cached(I, V):                                       # 그래픽 칩이 같은 점을 다시 계산하지 않게 순서를 바꿈
    I = np.ascontiguousarray(I, np.uint32); o = np.zeros_like(I); _mo()[1](o.ctypes.data, I.ctypes.data, len(I), V); return o

def strings(P, I):                                      # 끈처럼 가늘고 긴 조각의 점들. 작게 볼 때 통째로 사라지기 쉬워서 줄이지 않음
    from scipy.sparse import coo_matrix; from scipy.sparse.csgraph import connected_components, dijkstra
    _, w = np.unique(np.round(P, 5), axis=0, return_inverse=True); w = w.reshape(-1); T = w[I].reshape(-1, 3); Q = np.zeros((w.max() + 1, 3)); Q[w] = P
    e = np.concatenate([T[:, [0, 1]], T[:, [1, 2]], T[:, [2, 0]]]); G = coo_matrix((np.linalg.norm(Q[e[:, 0]] - Q[e[:, 1]], axis=1) + 1e-7, (e[:, 0], e[:, 1])), shape=(len(Q),) * 2).tocsr(); G = G.maximum(G.T); n, c = connected_components(G, False)
    A = np.bincount(c[T[:, 0]], .5 * np.linalg.norm(np.cross(Q[T[:, 1]] - Q[T[:, 0]], Q[T[:, 2]] - Q[T[:, 0]]), axis=1), n); far = lambda i: np.where(np.isinf(d := dijkstra(G, indices=i)), -1, d); thin = np.zeros(n, bool)
    for k in range(n):
        if A[k] > .0002: L = far(int(far(int(np.argmax(c == k))).argmax())).max(); thin[k] = L > .10 and A[k] / L < (.012 if (c[T[:, 0]] == k).sum() > 80 else .045)     # 납작한 끈은 옆에서 보면 아주 얇음
    return thin[c][w]

def lods(q):
    if len(q["I"]) < 4500: return []                   # 1500개도 안 되는 작은 것은 줄여 봐야 이득이 없음
    simplify, _, opt = _mo(); P = q["P"]; V = len(P); n = len(q["I"]) - q["tail"]; I = np.ascontiguousarray(q["I"][:n], np.uint32); T = I.reshape(-1, 3); a, b, c = P[T[:, 0]], P[T[:, 1]], P[T[:, 2]]; u = q["uv"][T].astype(float); e1, e2 = u[:, 1] - u[:, 0], u[:, 2] - u[:, 0]
    A3 = np.linalg.norm(np.cross(b - a, c - a), axis=1).sum(); A2 = np.abs(e1[:, 0] * e2[:, 1] - e1[:, 1] * e2[:, 0]).sum(); R = np.random.default_rng(3).normal(size=(256, 6)); R /= np.linalg.norm(R, axis=1, keepdims=True)
    at = [q["N"], (R[q["j"]] * (q["w"] / 255.)[:, :, None]).sum(1)]; w = [.0016] * 3 + [.010] * 6                          # 빛 받는 방향과 따라 움직이는 뼈가 다른 점은 덜 합침
    if q["tex"] >= 0 and A2 > 1e-9: at.append(q["uv"]); w += [.30 * np.sqrt(A3 / A2)] * 2                                 # 그림이 밀리지 않게
    at = np.ascontiguousarray(np.concatenate(at, 1), np.float32); w = np.array(w, np.float32); Pf = np.ascontiguousarray(P, np.float32); move = np.zeros(V)
    for ix, dp in q["tg"]: move[ix] = np.maximum(move[ix], np.linalg.norm(dp, axis=1))
    keep = np.zeros(V, bool) if q["name"].startswith(("Hair", "Outline")) else strings(P, I)
    if keep.any(): print("  끈", q["name"], int(keep[T].all(1).sum()), "개는 그대로")
    r = []; last = n
    for e in STEPS:
        lock = np.ascontiguousarray((move > max(.0004, e * .5)) | keep, np.uint8); o = np.zeros(n, np.uint32); re = np.zeros(1, np.float32)              # 표정으로 움직이는 점은 남김
        k = simplify(o.ctypes.data, I.ctypes.data, n, Pf.ctypes.data, V, 12, at.ctypes.data, at.shape[1] * 4, w.ctypes.data, len(w), lock.ctypes.data, 0, e, opt, re.ctypes.data)
        if k < 3 or k > last * .93: continue
        r.append((e * THIN.get(q["name"], 1), np.concatenate([cached(o[:k], V), q["I"][n:].astype(np.uint32)]))); last = k
    return r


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

    for q in meshes: n = len(q["I"]) - q["tail"]; q["lod"] = lods(q); q["I"] = np.concatenate([cached(q["I"][:n], len(q["P"])).astype(np.int64), q["I"][n:]])
    o = bytearray(b"CCH3"); o += struct.pack("<4I", len(bones), len(texs), len(meshes), len(MORPHS))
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
        o += struct.pack("<I", len(q["lod"]))
        for e, I in q["lod"]: o += struct.pack("<fI", e, len(I)) + I.astype("<u2").tobytes()
    open(os.path.join(out, "model.bin"), "wb").write(o)
    print(os.path.basename(out), "bones", sum(n in at for n in names), "tex", [(a, len(b)) for a, b in texs])
    for q in meshes: print("  %-16s v%6d t%6d tex%3d fl%3d col %s" % (q["name"], len(q["P"]), len(q["I"]) // 3, q["tex"], q["fl"], q["col"].round(2)))
    print("  삼각형", sum(len(q["I"]) // 3 for q in meshes), "작게 볼 때", {e: sum(len(([I for d, I in q["lod"] if d <= e] or [q["I"]])[-1]) // 3 for q in meshes) for e in STEPS}, "model.bin", len(o))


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
