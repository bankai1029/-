#!/usr/bin/env python3
"""model/claudechan.glb -> 앱이 바로 읽는 형식(assets/chara/model.bin + 텍스처, cpp/bones.h)

사용법: python3 tools/convert_model.py
numpy 만 있으면 됩니다.
"""
import json, os, struct, sys
import numpy as np

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(ROOT, "model", "claudechan.glb")
OUT = os.path.join(ROOT, "app", "src", "main", "assets", "chara")
HDR = os.path.join(ROOT, "app", "src", "main", "cpp", "bones.h")

d = open(SRC, "rb").read()
n = struct.unpack("<I", d[12:16])[0]
J = json.loads(d[20:20 + n]); B = d[20 + n + 8:]
TYPES = {5120: np.int8, 5121: np.uint8, 5122: np.int16, 5123: np.uint16, 5125: np.uint32, 5126: np.float32}
NC = {"SCALAR": 1, "VEC2": 2, "VEC3": 3, "VEC4": 4, "MAT4": 16}


def acc(i):
    a = J["accessors"][i]; t = TYPES[a["componentType"]]; c = NC[a["type"]]; cnt = a["count"]
    if "bufferView" in a:
        v = J["bufferViews"][a["bufferView"]]; off = v.get("byteOffset", 0) + a.get("byteOffset", 0)
        st = v.get("byteStride", 0); sz = np.dtype(t).itemsize * c
        if st and st != sz:
            r = np.stack([np.frombuffer(B, t, c, off + k * st) for k in range(cnt)])
        else:
            r = np.frombuffer(B, t, cnt * c, off).reshape(cnt, c)
    else:
        r = np.zeros((cnt, c), t)
    r = r.copy()
    if "sparse" in a:
        s = a["sparse"]; v = J["bufferViews"]
        iv, vv = v[s["indices"]["bufferView"]], v[s["values"]["bufferView"]]
        idx = np.frombuffer(B, TYPES[s["indices"]["componentType"]], s["count"], iv.get("byteOffset", 0) + s["indices"].get("byteOffset", 0))
        r[idx] = np.frombuffer(B, t, s["count"] * c, vv.get("byteOffset", 0) + s["values"].get("byteOffset", 0)).reshape(-1, c)
    if a.get("normalized"):
        r = r.astype(np.float32) / np.iinfo(t).max
    return r


def local(nd):
    if "matrix" in nd: return np.array(nd["matrix"], float).reshape(4, 4).T
    t = nd.get("translation", [0, 0, 0]); x, y, z, w = nd.get("rotation", [0, 0, 0, 1]); s = nd.get("scale", [1, 1, 1])
    R = np.array([[1 - 2 * (y * y + z * z), 2 * (x * y - z * w), 2 * (x * z + y * w)],
                  [2 * (x * y + z * w), 1 - 2 * (x * x + z * z), 2 * (y * z - x * w)],
                  [2 * (x * z - y * w), 2 * (y * z + x * w), 1 - 2 * (x * x + y * y)]])
    M = np.eye(4); M[:3, :3] = R * np.array(s); M[:3, 3] = t; return M


N = J["nodes"]; parent = {c: i for i, q in enumerate(N) for c in q.get("children", [])}
W = {}
def world(i):
    if i not in W: W[i] = (world(parent[i]) if i in parent else np.eye(4)) @ local(N[i])
    return W[i]

# ---- bones: union of every skin, parents first
joints = []
for s in J["skins"]:
    for q in s["joints"]:
        if q not in joints: joints.append(q)
def depth(i): return 0 if i not in parent else 1 + depth(parent[i])
order0 = {q: k for k, q in enumerate(joints)}; joints.sort(key=lambda i: (depth(i), order0[i]))
bi = {q: k for k, q in enumerate(joints)}
names = [N[q]["name"] for q in joints]
bones = [(bi.get(parent.get(q), -1), world(q)[:3, 3]) for q in joints]

os.makedirs(OUT, exist_ok=True)
for f in os.listdir(OUT): os.remove(os.path.join(OUT, f))
# ---- textures
texs = []
def tex(t):
    im = J["images"][J["textures"][t["index"]]["source"]]; v = J["bufferViews"][im["bufferView"]]
    raw = B[v.get("byteOffset", 0):v.get("byteOffset", 0) + v["byteLength"]]
    for k, (nm, r) in enumerate(texs):
        if r == raw: return k
    ext = "jpg" if raw[:2] == b"\xff\xd8" else "png"; nm = "t%d.%s" % (len(texs), ext)
    texs.append((nm, raw)); open(os.path.join(OUT, nm), "wb").write(raw); return len(texs) - 1


def smooth_normals(P, I):
    key = np.round(P * 1e5).astype(np.int64); _, inv = np.unique(key, axis=0, return_inverse=True); inv = inv.reshape(-1)
    T = I.reshape(-1, 3); a, b, c = P[T[:, 0]], P[T[:, 1]], P[T[:, 2]]; fn = np.cross(b - a, c - a)
    acc_ = np.zeros((inv.max() + 1, 3))
    for k in range(3): np.add.at(acc_, inv[T[:, k]], fn)
    r = acc_[inv]; return r / np.maximum(np.linalg.norm(r, axis=1, keepdims=True), 1e-20)


ORDER = {"Body": 0, "Face_1": 1, "Sweater": 2, "Skirt": 3, "Tights": 4, "Shoes": 5, "Feet": 6, "Jacket": 7, "Hair_2": 8, "Hair_1": 9}
morphs = None; meshes = []
for i, nd in enumerate(N):
    if "mesh" not in nd: continue
    m = J["meshes"][nd["mesh"]]; pr = m["primitives"][0]; A = pr["attributes"]; mat = J["materials"][pr["material"]]
    P = acc(A["POSITION"]).astype(np.float64); I = acc(pr["indices"]).reshape(-1).astype(np.int64); V = len(P)
    nm = nd["name"]; outline = "Outline" in nm or nm == "Face_3"; deco = nm.startswith("Curve001")
    if deco: nm = "Deco%d" % (sum(x["name"].startswith("Deco") for x in meshes) + 1)
    if "skin" in nd:
        jt = acc(A["JOINTS_0"]).astype(int); wt = acc(A["WEIGHTS_0"]).astype(float)
        sk = np.array([bi[q] for q in J["skins"][nd["skin"]]["joints"]]); jt = sk[jt]; jt[wt <= 0] = 0
        nr = acc(A["NORMAL"]).astype(float) if "NORMAL" in A else None
    else:
        M = world(i); P = P @ M[:3, :3].T + M[:3, 3]; nr = acc(A["NORMAL"]).astype(float) @ np.linalg.inv(M[:3, :3]); nr /= np.linalg.norm(nr, axis=1, keepdims=True)
        jt = np.zeros((V, 4), int); jt[:, 0] = bi[parent[i]]; wt = np.zeros((V, 4)); wt[:, 0] = 1
    if outline: nr = -smooth_normals(P, I)      # 뒤집힌 껍질이라 바깥쪽은 반대 방향
    elif nr is None: nr = smooth_normals(P, I)
    uv = acc(A["TEXCOORD_0"]).astype(np.float32) if "TEXCOORD_0" in A else np.zeros((V, 2), np.float32)
    wt = wt / wt.sum(1, keepdims=True); w8 = np.floor(wt * 255 + .5).astype(int); w8[np.arange(V), wt.argmax(1)] += 255 - w8.sum(1)
    pm = mat["pbrMetallicRoughness"]; col = np.array(pm.get("baseColorFactor", [1, 1, 1, 1]), float); col[:3] = col[:3] ** (1 / 2.2)
    fl = (1 if mat.get("alphaMode") == "MASK" else 0) | (2 if mat.get("alphaMode") == "BLEND" else 0) | (4 if mat.get("doubleSided") else 0) | (8 if outline else 0) | (16 if deco else 0)
    t = tex(pm["baseColorTexture"]) if "baseColorTexture" in pm else -1
    tg = []
    if "targets" in pr:
        morphs = m["extras"]["targetNames"]
        for q in pr["targets"]:
            dp = acc(q["POSITION"]).astype(np.float32); ix = np.where(np.abs(dp).max(1) > 1e-7)[0]; tg.append((ix, dp[ix]))
    meshes.append(dict(name=nm, P=P, N=nr, uv=uv, j=jt, w=w8, I=I, col=col, fl=fl, tex=t, tg=tg))
meshes.sort(key=lambda q: (q["fl"] & 2, q["fl"] & 8, ORDER.get(q["name"], 20)))

o = bytearray(b"CCH1"); o += struct.pack("<4I", len(bones), len(texs), len(meshes), len(morphs))
for p, r in bones: o += struct.pack("<i3f", p, *r)
S = lambda s: struct.pack("<B", len(s.encode())) + s.encode()
for nm, _ in texs: o += S(nm)
for q in meshes:
    V = len(q["P"]); assert V < 65536
    o += S(q["name"]) + struct.pack("<iI4fII", q["tex"], q["fl"], *q["col"], V, len(q["I"]))
    vb = np.zeros(V, dtype=[("p", "<f4", 3), ("n", "i1", 4), ("uv", "<f4", 2), ("j", "u1", 4), ("w", "u1", 4)])
    vb["p"] = q["P"]; vb["n"][:, :3] = np.clip(np.round(q["N"] * 127), -127, 127); vb["uv"] = q["uv"]; vb["j"] = q["j"]; vb["w"] = q["w"]
    o += vb.tobytes() + q["I"].astype("<u2").tobytes() + struct.pack("<I", len(q["tg"]))
    for ix, dp in q["tg"]: o += struct.pack("<I", len(ix)) + ix.astype("<u2").tobytes() + dp.astype("<f4").tobytes()
open(os.path.join(OUT, "model.bin"), "wb").write(o)
h = "// tools/convert_model.py 가 만드는 파일. 직접 고치지 마세요.\n#pragma once\nenum Bone {\n"
h += "".join("  B_%s = %d,\n" % (s, k) for k, s in enumerate(names)) + "  BONE_COUNT = %d\n};\n" % len(names)
h += "// 표정 순서: " + ", ".join(morphs) + "\nenum Morph { MF_SMILE, MF_ANNOYED, MF_FLAT, MF_SURPRISE, MF_SHY, MF_BLINK, MF_WINK_L, MF_WINK_R, MF_A, MF_I, MF_U, MF_E, MF_O, MF_CHU, MORPH_COUNT };\n"
open(HDR, "w").write(h)
print("bones", len(bones), "tex", [(a, len(b)) for a, b in texs], "morphs", morphs)
for q in meshes: print("%-16s v%6d t%6d tex%3d fl%3d col %s uv %s..%s" % (q["name"], len(q["P"]), len(q["I"]) // 3, q["tex"], q["fl"], q["col"].round(2), q["uv"].min(0).round(2), q["uv"].max(0).round(2)))
print("model.bin", len(o))
