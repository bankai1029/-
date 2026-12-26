#!/usr/bin/env python3
"""애니 그림의 등급(전체, 15금, 18금)을 매기는 작은 신경망(deepghs/anime_rating, MobileNetV3, MIT) → 앱이 읽는 형식(assets/rate.dat)
필요: pip install onnx numpy
사용법: python3 tools/convert_rate.py model.onnx    (https://huggingface.co/deepghs/anime_rating 의 mobilenetv3_v1_pruned_ls0.1/model.onnx)
"""
import os, struct, sys
import numpy as np, onnx
from onnx import numpy_helper
OUT = sys.argv[2] if len(sys.argv) > 2 else os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "app/src/main/assets/rate.dat")
g = onnx.load(sys.argv[1]).graph; W = {i.name: numpy_helper.to_array(i) for i in g.initializer}; N = list(g.node); b = bytearray(b"RAT1"); i = 0
A = lambda n, k: next(list(a.ints) for a in n.attribute if a.name == k)
def lin(w, bias): # 큰 표만 8비트로. 작은 표(깊이별 합성곱 따위)는 8비트로 줄이면 결과가 흔들림
    w = np.asarray(w, np.float32)
    if w.size < 20000: b.extend(struct.pack("<3H", *w.shape, 3)); b.extend(w.tobytes())
    else: s = np.maximum(np.abs(w).max(1), 1e-9) / 127; b.extend(struct.pack("<3H", *w.shape, 1)); b.extend(s.astype(np.float32).tobytes()); b.extend(np.clip(np.round(w / s[:, None]), -127, 127).astype(np.int8).tobytes())
    b.extend(bias.astype(np.float32).tobytes())
def take(*op):
    global i
    n = N[i]; assert n.op_type in op, (i, n.op_type, op); i += 1; return n
def conv(): n = take("Conv"); w, z = W[n.input[1]], W[n.input[2]]; return n, w, z
_, w, z = conv(); lin(w.transpose(0, 2, 3, 1).reshape(len(w), -1), z); take("HardSwish"); blocks = []
while True: # 뒤집힌 병목 블록들
    j = i; n, w, z = conv(); wide = None; act = None
    if w.shape[1] != 1 and N[i].op_type in ("Relu", "HardSwish"): # 넓히기
        wide = (w[:, :, 0, 0], z); act = take("Relu", "HardSwish").op_type
        if N[i].op_type != "Conv": i = j; break # 마지막 합성곱
        n, w, z = conv()
    assert w.shape[1] == 1 and w.shape[0] > 1; k, s = w.shape[2], A(n, "strides")[0]; dw = (w[:, 0].reshape(len(w), -1), z); act = take("Relu", "HardSwish").op_type; se = None
    if N[i].op_type == "ReduceMean": take("ReduceMean"); _, r, rz = conv(); take("Relu"); _, e, ez = conv(); take("HardSigmoid"); take("Mul"); se = (r[:, :, 0, 0], rz, e[:, :, 0, 0], ez)
    _, p, pz = conv(); res = N[i].op_type == "Add"; res and take("Add"); blocks.append((wide, dw, k, s, act == "HardSwish", se, (p[:, :, 0, 0], pz), res))
b.extend(struct.pack("<H", len(blocks)))
for wide, dw, k, s, act, se, p, res in blocks:
    b.extend(struct.pack("<6H", wide is not None, k, s, act, 0 if se is None else se[0].shape[0], res)); wide and lin(*wide); lin(*dw); se and (lin(*se[:2]), lin(*se[2:])); lin(*p)
_, w, z = conv(); lin(w[:, :, 0, 0], z); take("HardSwish"); take("GlobalAveragePool"); _, w, z = conv(); lin(w[:, :, 0, 0], z); take("HardSwish"); take("Flatten"); n = take("Gemm"); lin(W[n.input[1]], W[n.input[2]]); take("Softmax"); assert i == len(N)
open(OUT, "wb").write(b); print(OUT, len(b), "블록", len(blocks), [(k, s, act, se is not None, res) for _, _, k, s, act, se, _, res in blocks])
