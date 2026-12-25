#!/usr/bin/env python3
"""NSFWJS 의 MobileNetV2Mid(MIT) → 앱이 읽는 형식(assets/eye.dat)

준비: npm pack nsfwjs 로 받은 모델을 model.json, w.bin 으로 풀어 둔 폴더
사용법: python3 tools/convert_eye.py <폴더>
"""
import json, os, struct, sys
import numpy as np

D = sys.argv[1]; OUT = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "app/src/main/assets/eye.dat")
m = json.load(open(D + "/model.json")); raw = open(D + "/w.bin", "rb").read(); W = {}; off = 0
for w in m["weightsManifest"][0]["weights"]:
    n = int(np.prod(w["shape"])) if w["shape"] else 1; q = w.get("quantization")
    t = np.dtype(q["dtype"] if q else w["dtype"]); a = np.frombuffer(raw, t, n, off).reshape(w["shape"]); off += n * t.itemsize; W[w["name"]] = (a, q)
assert off == len(raw)
real = lambda k: W[k][0] * W[k][1]["scale"] + W[k][1]["min"] if W[k][1] else W[k][0].astype(float)
N = [x for x in m["modelTopology"]["node"] if x["op"] != "Const"]; o = bytearray(b"EYE1"); layers = []
mul = [real(i) for x in N if x["op"] == "Mul" for i in x["input"] if i in W][0]; sub = [real(i) for x in N if x["op"] == "Sub" for i in x["input"] if i in W][0]
print("입력 x * %s - %s" % (mul, sub)); adds = {x["name"]: x["input"] for x in N if x["op"] == "AddV2"}
for i, x in enumerate(N):
    if x["op"] in ("_FusedConv2D", "FusedDepthwiseConv2dNative"):
        k, b = x["input"][1:3]; a, q = W[k]; dw = x["op"].startswith("FusedDepth"); st = int(x["attr"]["strides"]["list"]["i"][1]); relu = "UmVsdTY=" in x["attr"]["fused_ops"]["list"]["s"]
        res = i + 1 < len(N) and N[i + 1]["op"] == "AddV2" and x["name"] in N[i + 1]["input"]      # 바로 뒤에서 블록 입력과 더함
        layers.append(struct.pack("<4B2H2f", 1 if dw else 0, a.shape[0] | (st << 4), relu, res, a.shape[2], a.shape[2] if dw else a.shape[3], q["min"], q["scale"]) + a.tobytes() + real(b).astype("<f4").tobytes())
        print(x["name"].split("MobilenetV2/")[-1][:46], a.shape, "s", st, "relu" if relu else "", "+입력" if res else "")
f = [x for x in N if x["op"] == "_FusedMatMul"][0]; w, b = real(f["input"][1]).astype("<f4"), real(f["input"][2]).astype("<f4")
o += struct.pack("<2f3H", float(mul), float(sub), len(layers), *w.shape) + b"".join(layers) + w.tobytes() + b.tobytes(); open(OUT, "wb").write(o); print(len(layers), "층", len(o), "바이트")
