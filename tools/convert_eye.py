#!/usr/bin/env python3
"""PE-Core-Tiny (Meta, Apache-2.0) 의 그림 쪽 신경망 + 문장들의 뜻 벡터 → 앱이 읽는 형식(assets/eye.dat)
필요: pip install torch open_clip_torch numpy
사용법: python3 tools/convert_eye.py            (모델은 Hugging Face 에서 받음)
eye_prompts.py: 야한 그림과 평범한 그림을 설명하는 문장들. 고친 뒤 다시 돌리면 판별 기준이 바뀐다
eye_head.npz: 공개 그림(미술관 그림, 옛 핀업, 수영복 대회, 옷 카탈로그, 평범한 사진과 애니, 앱 화면)으로 맞춘 작은 보정값
eye_draw.npz: 노골적인 만화와 애니 그림만 보는 기준(w, k), 그리고 같은 그림인지 잴 때 빼는 평균과 흔한 방향(base, axes). 앱의 8비트 계산으로 얻은 벡터로 맞춤
"""
import os, struct, sys
import numpy as np, torch, open_clip
HERE = os.path.dirname(os.path.abspath(__file__)); sys.path.insert(0, HERE); from eye_prompts import HOT, MILD, SAFE
OUT = sys.argv[1] if len(sys.argv) > 1 else os.path.join(os.path.dirname(HERE), "app/src/main/assets/eye.dat"); NAME = "hf-hub:timm/PE-Core-T-16-384"; S = 224
m, _, _ = open_clip.create_model_and_transforms(NAME); m.eval(); t = m.visual.trunk; t.set_input_size(img_size=(S, S)); P = {k: v.detach().numpy() for k, v in t.state_dict().items()}; b = bytearray(b"EYE3"); G = S // 16
def f32(a): b.extend(np.asarray(a, np.float32).tobytes())
def rows(w): s = np.maximum(np.abs(w).max(1), 1e-9) / 127; return s, np.clip(np.round(w / s[:, None]), -127, 127).astype(np.int8)
def lin(w, bias=None): s, q = rows(w); b.extend(struct.pack("<3H", w.shape[0], w.shape[1], bias is not None)); f32(s); b.extend(q.tobytes()); bias is not None and f32(bias)
def norm(k): f32(P[k + ".weight"]); f32(P[k + ".bias"])
D = P["cls_token"].shape[-1]; dep = len(t.blocks); H = t.blocks[0].attn.num_heads; hid = P["blocks.0.mlp.fc1.weight"].shape[0]; E = P["head.weight"].shape[0]
b.extend(struct.pack("<7H", D, dep, H, hid, G, E, t.attn_pool.num_heads)); lin(P["patch_embed.proj.weight"].transpose(0, 2, 3, 1).reshape(D, -1)); f32(P["cls_token"]); f32(P["pos_embed"]); f32(t.rope.get_embed().numpy()); norm("norm_pre")
for i in range(dep):
    p = f"blocks.{i}."; norm(p + "norm1"); lin(P[p + "attn.qkv.weight"], P[p + "attn.qkv.bias"]); lin(P[p + "attn.proj.weight"], P[p + "attn.proj.bias"]); norm(p + "norm2"); lin(P[p + "mlp.fc1.weight"], P[p + "mlp.fc1.bias"]); lin(P[p + "mlp.fc2.weight"], P[p + "mlp.fc2.bias"])
norm("norm"); p = "attn_pool."; f32(P[p + "latent"]); [lin(P[p + k + ".weight"], P[p + k + ".bias"]) for k in ("q", "kv", "proj")]; norm(p + "norm"); [lin(P[p + "mlp." + k + ".weight"], P[p + "mlp." + k + ".bias"]) for k in ("fc1", "fc2")]; lin(P["head.weight"], P["head.bias"])
with torch.inference_mode(): T = torch.nn.functional.normalize(m.encode_text(open_clip.get_tokenizer(NAME)(HOT + MILD + SAFE)), dim=-1).numpy()
b.extend(struct.pack("<3H", len(HOT), len(MILD), len(SAFE))); s, q = rows(T); f32(s); b.extend(q.tobytes()); h = np.load(os.path.join(HERE, "eye_head.npz")); f32(h["w"]); f32(h["mu"]); f32(h["k"]); h = np.load(os.path.join(HERE, "eye_draw.npz")); f32(h["w"]); f32(h["k"]); b.extend(struct.pack("<H", len(h["axes"]))); f32(h["base"]); f32(h["axes"])
open(OUT, "wb").write(b); print(OUT, len(b))
