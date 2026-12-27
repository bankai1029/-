// 팔·손 모양을 적는 짧은 말들. 왼손 기준으로 적고 오른손이면 좌우를 뒤집는다.
#pragma once
#include "engine.h"

enum Fr { CHEST, HEAD, HIPS };
struct Fingers { float th, ix, md, rg, lt; };
constexpr Fingers OPEN{.05f, .04f, .04f, .05f, .07f}, SOFT{.2f, .22f, .26f, .3f, .34f}, FIST{.75f, .92f, .95f, .97f, .98f}, POINT{.75f, .02f, .95f, .97f, .98f}, VSIGN{.85f, .02f, .02f, .95f, .96f}, CUP{.10f, .16f, .18f, .20f, .22f};

inline Arm ik(int s, float x, float y, float z, Fr f, V3 pole, float twist, float flex, float dev, Fingers c) {
    float k = s ? -1.f : 1.f; Arm a{}; a.w = 1; a.x = k * x; a.y = y; a.z = z; a.fHead = f == HEAD; a.fHips = f == HIPS; a.px = k * pole.x; a.py = pole.y; a.pz = pole.z;
    a.twist = twist; a.flex = flex; a.dev = dev; a.out = 5; a.up = 20; a.el = 70; a.c[0] = c.th; a.c[1] = c.ix; a.c[2] = c.md; a.c[3] = c.rg; a.c[4] = c.lt; return a;
}
// f: 손가락이 향하는 쪽, n: 손바닥이 향하는 쪽
inline Arm ori(Arm a, int s, V3 f, V3 n) { float k = s ? -1.f : 1.f; a.ow = 1; a.fx = k * f.x; a.fy = f.y; a.fz = f.z; a.nx = k * n.x; a.ny = n.y; a.nz = n.z; return a; }
inline Arm hang(int s, float out, float up, float el, Fingers c) { Arm a = ik(s, 0, 1.2f, .2f, CHEST, {1, 0, -1}, 0, 0, 0, c); a.w = 0; a.out = out; a.up = up; a.el = el; return a; }
inline Arm hipFist(int s) { return ik(s, .178f, 1.175f, .012f, HIPS, {1, .1f, -.55f}, 0, 22, 0, FIST); }
inline Arm folded(int s) { return ik(s, .058f, s ? 1.146f : 1.128f, s ? .184f : .162f, HIPS, {1, -.15f, -.35f}, 0, 14, 0, SOFT); }
inline Arm behind(int s) { Arm a = ik(s, .060f, 1.115f, -.135f, HIPS, {1, 0, -.9f}, 0, 0, 0, SOFT); for (float& c : a.c) c = .45f; return a; }
// 팔짱: 오른팔이 위
inline Arm crossed(int s) { return s ? ori(ik(1, -.075f, 1.262f, .172f, CHEST, {1, -.35f, -.05f}, 0, 0, 0, SOFT), 1, {-.96f, .16f, -.12f}, {-.12f, -.35f, -.93f}) : ori(ik(0, -.070f, 1.232f, .148f, CHEST, {1, -.35f, -.05f}, 0, 0, 0, FIST), 0, {-.95f, .22f, -.20f}, {-.1f, -.9f, -.35f}); }
// 턱에 손(오른손)과 그 팔꿈치를 받치는 왼팔
inline Arm chinHand() { return ori(ik(1, .050f, 1.452f, .138f, HEAD, {1, -1.3f, -.05f}, 0, 0, 0, {.30f, .30f, .80f, .92f, .95f}), 1, {-.42f, .88f, -.16f}, {-.50f, -.10f, -.86f}); }
inline Arm chinRest() { return ori(ik(0, -.085f, 1.225f, .178f, CHEST, {1, -.45f, .05f}, 0, 0, 0, SOFT), 0, {-.95f, .20f, -.10f}, {-.10f, .30f, -.93f}); }
inline Arm restHand(int s) { return hang(s, -8, 4, 18, SOFT); }
template <class T> T lerpStruct(const T& a, const T& b, float t) { T r; const float *p = (const float*)&a, *q = (const float*)&b; float* o = (float*)&r; for (size_t i = 0; i < sizeof(T) / 4; i++) o[i] = p[i] + (q[i] - p[i]) * t; return r; }
