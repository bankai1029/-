// 동작 모음. t 는 초, w 는 섞는 정도(0~1). 조절값(Ctl)을 원하는 만큼 덮어쓰거나 더한다.
#include "arms.h"
#include <initializer_list>

struct KF { float t, v; };
static float key(float t, std::initializer_list<KF> k) {
    const KF* a = k.begin(); if (t <= a->t) return a->v;
    for (const KF* b = a + 1; b != k.end(); a = b, ++b) if (t < b->t) return mix(a->v, b->v, smooth(a->t, b->t, t));
    return a->v;
}
template <class T> static void blendTo(T& a, const T& b, float w) { float* p = (float*)&a; const float* q = (const float*)&b; for (size_t i = 0; i < sizeof(T) / 4; i++) p[i] += (q[i] - p[i]) * w; }
float Engine::duration(int a) {
    static const float D[A_COUNT] = {0, 2.3f, .95f, 1.2f, 2.1f, 3.4f, 3.4f, 1.9f, 1.25f, 2.8f, 2.6f, 3.2f, 3.6f, 3.4f, 2.6f, 2.8f, 2.0f, 1.15f, 1.15f, 1.3f, 2.4f, 1.15f, 2.8f, 2.8f, 3.0f, 1.0f, 3.4f, 1.8f, 2.4f, 1.9f, 2.7f, 900, 900, 2.1f, 2.8f, 3.0f, 2.6f, 2.6f};
    return a > 0 && a < A_COUNT ? D[a] : 0;
}

void Engine::action(Ctl& c, int act, float t, float w) {
    float* m = c.m; auto arm = [&](int s, const Arm& a, float k = 1) { blendTo(c.a[s], a, w * k); }; // s: 0 왼손, 1 오른손
    const int LF = 0, RT = 1; float wob = std::sin(t * 9);
    switch (act) {
    case A_WAVE: {
        float v = std::sin(t * 13) * smooth(.25f, .5f, t) * smooth(2.2f, 1.8f, t); Arm a = ori(ik(RT, .262f, 1.490f, .150f, CHEST, {.8f, -1, -.3f}, 0, 0, 0, OPEN), RT, {.10f + .36f * v, 1, .05f}, {0, 0, 1}); a.x += -.016f * v; a.spread = .5f; arm(RT, a);
        c.hdR += w * 5; m[MF_SMILE] += w * .32f; c.chYaw -= w * 3; break; }
    case A_NOD: c.hdP += w * key(t, {{0, 0}, {.2f, 13}, {.42f, -1}, {.62f, 9}, {.9f, 0}}); c.nkP += w * key(t, {{0, 0}, {.22f, 5}, {.45f, 0}, {.64f, 3}, {.9f, 0}}); break;
    case A_SHAKE: { float v = std::sin(t * 12.5f) * smooth(0, .12f, t) * smooth(1.15f, .7f, t); c.hdYaw += w * 15 * v; c.nkYaw += w * 5 * v; c.lid += w * .35f; break; }
    case A_BOW: {
        float b = key(t, {{0, 0}, {.55f, 1}, {1.15f, 1}, {1.8f, 0}}); arm(LF, folded(0)); arm(RT, folded(1)); c.hipP += w * 15 * b; c.hipZ -= w * .045f * b; c.spP += w * 9 * b; c.chP += w * 6 * b; c.nkP += w * 7 * b; c.hdP += w * 6 * b; c.lid += w * smooth(.3f, .8f, b); c.gazeW *= 1 - w * b; break; }
    case A_LECTURE: {
        float wag = std::sin(t * 7.5f) * smooth(.5f, .8f, t) * smooth(3.0f, 2.5f, t); Arm a = ori(ik(RT, .215f, 1.465f, .185f, CHEST, {.8f, -1, -.25f}, 0, 0, 0, POINT), RT, {-.02f + .14f * wag, 1, .08f}, {-.55f, 0, .8f}); a.y += .006f * wag; arm(RT, a); arm(LF, hipFist(0));
        c.lid += w * smooth(.25f, .5f, t) * smooth(2.9f, 2.6f, t); c.hdP -= w * 5; c.hdR += w * 4; c.chP -= w * 2; c.gazeW *= 1 - w * .5f; m[MF_SMILE] += w * .10f; break; }
    case A_THINK: {
        Arm a = ori(ik(RT, .056f, 1.440f, .142f, HEAD, {1, -1.2f, -.1f}, 0, 0, 0, {.35f, .42f, .88f, .95f, .95f}), RT, {-.35f, .9f, -.18f}, {-.45f, -.1f, -.9f}); arm(RT, a); arm(LF, ik(0, -.100f, 1.235f, .165f, CHEST, {1, -.4f, .1f}, 0, 10, 0, SOFT));
        c.hdR += w * -6; c.hdYaw += w * 7; c.gx += w * 7; c.gy -= w * 6; c.hdP -= w * 3; c.gazeW *= 1 - .7f * w; m[MF_U] += w * .22f; m[MF_FLAT] += w * .3f; break; }
    case A_COUGH: {
        float b = key(t, {{0, 0}, {.42f, 0}, {.50f, 1}, {.66f, .1f}, {.80f, 1}, {1.0f, 0}, {1.9f, 0}}); arm(RT, ori(ik(RT, .080f, 1.474f, .152f, HEAD, {1, -1.1f, -.1f}, 0, 0, 0, FIST), RT, {-.72f, .66f, -.05f}, {-.25f, -.25f, -1}));
        c.lid += w * smooth(.15f, .35f, t) * smooth(1.5f, 1.2f, t); c.chP += w * (3 + 7 * b); c.hdP += w * (3 + 6 * b); c.shL += w * 5 * b; c.shR += w * 5 * b; c.hipY -= w * .006f * b; m[MF_SHY] += w * .28f * smooth(.2f, .5f, t); m[MF_O] += w * .4f * b; c.gx += w * -9 * smooth(1.2f, 1.45f, t); break; }
    case A_STARTLE: {
        float h = key(t, {{0, 0}, {.10f, 1}, {.28f, 0}}), k = smooth(1.2f, .75f, t); for (int s = 0; s < 2; s++) { arm(s, ori(ik(s, .205f, 1.365f, .175f, CHEST, {.9f, -1, -.4f}, 0, 0, 0, OPEN), s, {.18f, 1, .15f}, {-.1f, -.1f, 1}), k); c.f[s].y += w * .035f * h; c.f[s].pitch += w * 24 * h; c.a[s].spread += w * k; }
        c.hipY += w * (.040f * h - .010f * k); c.hipZ -= w * .030f * k; c.spP -= w * 5 * k; c.shL += w * 9 * k; c.shR += w * 9 * k; m[MF_SURPRISE] += w * k; c.ahoge += w * 1.6f * k; c.hdP -= w * 3 * k; break; }
    case A_SHY: {
        float s2 = std::sin(t * 4.5f); for (int s = 0; s < 2; s++) arm(s, ori(ik(s, .106f, 1.446f, .078f, HEAD, {.8f, -1, .1f}, 0, 0, 0, {.1f, .12f, .14f, .18f, .24f}), s, {-.12f, 1, -.12f}, {-1, -.05f, -.22f})); m[MF_SHY] += w * .9f; c.hdP += w * 7; c.hdR += w * 5 * s2; c.hipYaw += w * 4 * s2; c.spR += w * 1.5f * s2; c.gazeW *= 1 - w; c.shL += w * 4; c.shR += w * 4; break; }
    case A_ANNOYED: arm(LF, hipFist(0)); arm(RT, hipFist(1)); m[MF_ANNOYED] += w; c.spP += w * 6; c.chP += w * 3; c.hdP -= w * 6; c.hdR += w * 5; c.hipZ -= w * .02f; m[MF_U] += w * .25f * smooth(.3f, .6f, t); break;
    case A_YAWN: {
        float o = key(t, {{0, 0}, {.35f, .15f}, {.9f, 1}, {1.7f, 1}, {2.15f, 0}}); arm(RT, ori(ik(RT, .084f, 1.462f, .166f, HEAD, {1, -1.2f, -.1f}, 0, 0, 0, {.2f, .16f, .18f, .22f, .28f}), RT, {-.74f, .68f, -.02f}, {-.1f, -.1f, -1})); m[MF_A] += w * .85f * o; c.lid += w * smooth(.2f, .7f, o); c.hdP -= w * 9 * o; c.chP -= w * 4 * o; c.shL += w * 5 * o; c.shR += w * 5 * o;
        float after = smooth(2.2f, 2.45f, t); m[MF_SHY] += w * .0f * after; c.gx += w * 10 * after; c.lid += w * .15f * after; c.ahoge += w * .5f * o; break; }
    case A_STRETCH: {
        float u = key(t, {{0, 0}, {.9f, 1}, {2.3f, 1}, {2.9f, 0}, {3.6f, 0}}); for (int s = 0; s < 2; s++) { arm(s, ik(s, .055f, 1.862f, -.010f, CHEST, {1, .2f, -.2f}, 0, -25, 0, SOFT), u); c.f[s].pitch += w * 17 * u; }
        c.hipY += w * .030f * u; c.spP -= w * 5 * u; c.chP -= w * 6 * u; c.hdP -= w * 7 * u; c.lid += w * u; m[MF_I] += w * .35f * u; c.chR += w * 4 * std::sin(t * 2.2f) * u; c.spR += w * 4 * std::sin(t * 2.2f) * u; break; }
    case A_WATCH: {
        float up = smooth(2.15f, 1.9f, t); arm(LF, ori(ik(0, .055f, 1.290f, .245f, CHEST, {1, -.25f, -.1f}, 0, 0, 0, SOFT), 0, {-1, .12f, .12f}, {-.05f, -.9f, -.35f}), up); arm(RT, restHand(1), 1); c.hdP += w * 17 * up; c.nkP += w * 6 * up; c.gy += w * 7 * up; c.hdYaw += w * 5 * up; c.gazeW *= 1 - w * up;
        float oh = smooth(1.15f, 1.25f, t) * smooth(2.1f, 1.8f, t); m[MF_SURPRISE] += w * .55f * oh; c.ahoge += w * oh; float af = smooth(2.2f, 2.5f, t); c.gx += w * -11 * af; c.hdYaw -= w * 9 * af; c.hdP -= w * 3 * af; m[MF_SHY] += 0; m[MF_FLAT] += w * .5f * af; c.lid += w * .15f * af; break; }
    case A_HAIRPIN: { float f = std::sin(t * 11) * smooth(.4f, .7f, t) * smooth(2.0f, 1.6f, t); Arm a = ori(ik(0, .158f, 1.552f, .135f, HEAD, {1, -.9f, -.1f}, 0, 0, 0, {.35f, .3f, .35f, .5f, .6f}), 0, {-.52f + .06f * f, .85f, -.18f}, {-.62f, -.25f, -.75f}); a.x += .004f * f; arm(LF, a); c.hdR -= w * 7; c.hdYaw += w * 5; c.gx += w * 9; c.gy -= w * 5; c.gazeW *= 1 - .8f * w; break; }
    case A_PRESENT: { Arm a = ori(ik(RT, .300f, 1.265f, .195f, CHEST, {.4f, -1, -.4f}, 0, 0, 0, OPEN), RT, {.85f, .18f, .42f}, {-.1f, 1, .35f}); a.spread = .3f; arm(RT, a); arm(LF, restHand(0), 1); c.hdYaw -= w * 12; c.gx -= w * 6; c.chYaw -= w * 4; m[MF_SMILE] += w * .18f; c.hdR += w * 3; break; }
    case A_CHEER: { float h = key(t, {{0, 0}, {.22f, 0}, {.40f, 1}, {.60f, 0}}), u = key(t, {{0, 0}, {.22f, .1f}, {.42f, 1}, {1.15f, 1}, {1.5f, 0}, {2, 0}}); Arm a = ori(ik(RT, .190f, mix(1.33f, 1.56f, u), mix(.21f, .14f, u), CHEST, {.9f, -.8f, -.2f}, 0, 0, 0, FIST), RT, {-.05f, 1, .1f}, {-.8f, 0, .5f}); arm(RT, a); arm(LF, ik(0, .16f, 1.27f, .15f, CHEST, {1, -.3f, -.6f}, 0, 0, 0, FIST));
        for (int s = 0; s < 2; s++) { c.f[s].y += w * .045f * h; c.f[s].pitch += w * 22 * h; } c.hipY += w * .055f * h; m[MF_SMILE] += w * .95f * smooth(1.6f, 1.2f, t); c.ahoge += w * h * 2; c.gx += w * -10 * smooth(1.45f, 1.7f, t); m[MF_SHY] += 0; break; }
    case A_POKE_L: case A_POKE_R: { float k = act == A_POKE_L ? 1.f : -1.f, p = key(t, {{0, 0}, {.09f, 1}, {.30f, .75f}, {.8f, .5f}, {1.15f, 0}}); c.hdYaw -= w * k * 13 * p; c.hdR += w * k * 7 * p; c.nkYaw -= w * k * 4 * p; m[act == A_POKE_L ? MF_WINK_L : MF_WINK_R] += w * p; m[MF_ANNOYED] += w * .75f * p; m[MF_U] += w * .5f * p; c.gx += w * k * 9; break; }
    case A_POKE_BELLY: { float p = key(t, {{0, 0}, {.10f, 1}, {.5f, .8f}, {1.3f, 0}}); c.hipZ -= w * .050f * p; c.spP += w * 13 * p; c.chP += w * 6 * p; c.hdP -= w * 9 * p; m[MF_SURPRISE] += w * .7f * key(t, {{0, 1}, {.5f, 1}, {.8f, 0}}); m[MF_ANNOYED] += w * .6f * smooth(.5f, .8f, t); for (int s = 0; s < 2; s++) arm(s, ik(s, .055f, 1.215f + (s ? .03f : 0), .165f, CHEST, {1, -.2f, -.3f}, 0, 20, 0, SOFT), p); c.ahoge += w * p; break; }
    case A_REFUSE: { float b = key(t, {{0, 0}, {.25f, 1}, {2.4f, 1}}); Arm a = ori(ik(RT, .120f, 1.352f, .300f, CHEST, {1, -.9f, 0}, 0, 0, 0, OPEN), RT, {-.04f, 1, .05f}, {0, -.05f, 1}); a.spread = .25f; arm(RT, a); arm(LF, ik(0, -.060f, 1.330f, .150f, CHEST, {1, -.5f, .1f}, 0, 12, 0, SOFT)); c.hipZ -= w * .035f * b; c.spP -= w * 3; c.hdYaw += w * 10; c.gx -= w * 6; c.lid += w * smooth(.5f, .8f, t) * smooth(2.2f, 1.9f, t); m[MF_ANNOYED] += w * .8f; c.chYaw += w * 6; break; }
    case A_HOP: { float h = key(t, {{0, 0}, {.14f, 1}, {.34f, 0}, {.40f, 0}, {.52f, .7f}, {.70f, 0}}); for (int s = 0; s < 2; s++) { c.f[s].y += w * .055f * h * (s ? 1 : .8f); c.f[s].pitch += w * 28 * h; arm(s, hang(s, 21, 18, 52, OPEN), smooth(1.1f, .7f, t)); } c.hipY += w * (.050f * h - .018f * smooth(.34f, .4f, t) * smooth(.8f, .5f, t)); c.gy += w * 8; c.hdP += w * 11; m[MF_SURPRISE] += w * .7f * smooth(1, .6f, t); c.ahoge += w * h * 1.5f; break; }
    case A_COLD: { float sh = std::sin(t * 62) * .0016f + std::sin(t * 47) * .001f; arm(RT, ik(RT, -.085f, 1.335f, .165f, CHEST, {1, -.55f, .15f}, 0, 24, 0, SOFT)); arm(LF, ik(0, -.095f, 1.305f, .140f, CHEST, {1, -.55f, .15f}, 0, 24, 0, SOFT)); c.hipX += w * sh; c.shL += w * 8; c.shR += w * 8; c.spP += w * 5; c.hdP += w * 4; m[MF_I] += w * .45f; m[MF_SHY] += w * .18f; c.lid += w * .2f; for (int s = 0; s < 2; s++) { c.f[s].yaw *= 1 - w; c.f[s].x *= 1 - w; } break; }
    case A_HOT: { float fl = std::sin(t * 17); Arm a = ori(ik(RT, .175f, 1.440f, .185f, CHEST, {1, -1, -.1f}, 0, 0, 0, OPEN), RT, {-.12f - .32f * fl, 1, .1f}, {-1, -.12f - .3f * fl, -.25f}); arm(RT, a); c.lid += w * .42f; m[MF_A] += w * .28f; m[MF_SHY] += w * .16f; c.hdP -= w * 4; c.hdR -= w * 5; c.spP += w * 3; break; }
    case A_TIRED: { float b = key(t, {{0, 0}, {.8f, 1}, {2.2f, 1}, {3, 0}}); for (int s = 0; s < 2; s++) arm(s, hang(s, -6, 14, 12, SOFT)); c.spP += w * 12 * b; c.chP += w * 8 * b; c.nkP += w * 10 * b; c.hdP += w * 8 * b; c.lid += w * .6f; c.hipY -= w * .012f * b; m[MF_FLAT] += w * .6f; m[MF_O] += w * .3f * key(t, {{.8f, 0}, {1.2f, 1}, {1.9f, 0}}); c.shL -= w * 4 * b; c.shR -= w * 4 * b; break; }
    case A_LAND: { float q = key(t, {{0, .3f}, {.13f, 1}, {.42f, -.15f}, {.62f, 0}, {1, 0}}); for (int s = 0; s < 2; s++) arm(s, hang(s, 19, 10, 36, OPEN), smooth(.95f, .3f, t)); c.hipY -= w * .080f * q; c.spP += w * 9 * q; c.hdP -= w * 5 * q; m[MF_SURPRISE] += w * .4f * smooth(.6f, .2f, t); c.lid += w * .8f * smooth(.0f, .1f, t) * smooth(.4f, .2f, t); break; }
    case A_LOOK_AROUND: { float y = key(t, {{0, 0}, {.6f, -30}, {1.3f, -30}, {2.0f, 32}, {2.7f, 32}, {3.4f, 0}}); c.hdYaw += w * y * .6f; c.nkYaw += w * y * .25f; c.chYaw += w * y * .15f; c.gx += w * y * .3f; c.gazeW *= 1 - w; break; }
    case A_HANDSHAKE: { float v = std::sin(t * 14) * smooth(.4f, .55f, t) * smooth(1.4f, 1.1f, t); arm(RT, ori(ik(RT, .110f, 1.205f + .018f * v, .330f, CHEST, {1, -.6f, -.5f}, 0, 0, 0, {.1f, .12f, .14f, .16f, .2f}), RT, {-.1f, .1f, 1}, {-1, .1f, 0})); c.spP += w * 3; c.hdP += w * 4; m[MF_SMILE] += w * .16f; break; }
    case A_SALUTE: { // 처음엔 왼손을 올렸다가 아차 하고 오른손으로 바꿈
        float a = key(t, {{0, 1}, {.72f, 1}, {.92f, 0}}), b = key(t, {{0, 0}, {.80f, 0}, {1.02f, 1}}); arm(LF, ori(ik(0, .172f, 1.572f, .105f, HEAD, {1, -.35f, -.3f}, 0, 0, 0, OPEN), 0, {-.62f, .78f, .02f}, {-.3f, -.35f, .9f}), a); arm(RT, ori(ik(RT, .172f, 1.572f, .105f, HEAD, {1, -.35f, -.3f}, 0, 0, 0, OPEN), RT, {-.62f, .78f, .02f}, {-.3f, -.35f, .9f}), b); m[MF_SURPRISE] += w * .5f * key(t, {{.45f, 0}, {.6f, 1}, {.95f, 0}}); c.gx += w * 9 * key(t, {{.4f, 0}, {.5f, 1}, {.85f, 0}}); c.chP -= w * 3; c.spP -= w * 1; break; }
    case A_STUMBLE: { float r = key(t, {{0, 0}, {.22f, 1}, {.5f, -.55f}, {.75f, .2f}, {.95f, 0}}); c.hipR += w * 9 * r; c.spR += w * 7 * r; c.hipX += w * .05f * r; c.f[0].y += w * .10f * std::max(0.f, r); c.f[0].pitch += w * 20 * std::max(0.f, r); c.f[1].y += w * .07f * std::max(0.f, -r); float k = smooth(1.15f, .8f, t); arm(LF, hang(0, 22 + 12 * wob, 24, 62, OPEN), k); arm(RT, hang(1, 22 - 12 * wob, 24, 62, OPEN), k); m[MF_SURPRISE] += w * k; c.ahoge += w * k * 1.5f; float af = smooth(1.1f, 1.35f, t); c.lid += w * .9f * af * smooth(1.75f, 1.6f, t); break; }
    case A_KISS: { // 화면 유리에 손을 짚고 쪽. 앞으로 튀어나오는 건 화면 쪽에서 크기로 처리
        float go = key(t, {{0, 0}, {.16f, 1}, {.34f, 0}}), on = smooth(.30f, .62f, t) * smooth(1.95f, 1.60f, t), near = key(t, {{0, 0}, {.72f, 0}, {1.08f, 1}, {1.36f, 1}, {1.62f, 0}}), after = smooth(1.42f, 1.66f, t);
        for (int s = 0; s < 2; s++) { Arm a = ori(ik(s, .172f, 1.478f, .262f, CHEST, {1, -1, -.35f}, 0, 0, 0, OPEN), s, {.10f, 1, .10f}, {.05f, -.05f, 1}); a.spread = .7f; arm(s, a, on); c.f[s].pitch += w * 20 * on; }
        c.hipY += w * (-.055f * go + .030f * on); c.spP += w * (10 * go + 7 * on + 5 * near); c.hdP += w * (-6 * on - 3 * near); c.hdR += w * 7 * near; c.lid += w * near; m[MF_CHU] += w * smooth(.62f, 1.0f, t) * smooth(1.56f, 1.42f, t); m[MF_SMILE] += w * (.20f * smooth(.45f, .2f, t) + .96f * after); c.blush = std::max(c.blush, w * (.42f * on + .30f * near + .55f * after)); c.shL += w * 6 * near; c.shR += w * 6 * near; c.gazeW *= 1; break; }
    case A_BLOCK: { // 양팔을 쭉 뻗어 온몸으로 가로막기. 움츠린 채 튀어나와서 팔을 확 펼치고, 도리도리하다가, 버티고 서서 가끔 실눈을 뜸
        auto pop = [](float x) { return x <= 0 ? 0.f : 1 - std::exp(-13 * x) * (std::cos(18 * x) + .72f * std::sin(18 * x)); };   // 한 번 넘쳤다가 자리 잡는 용수철
        const float L = heat_, no = std::sin((t - .50f) * 11.2f) * smooth(.44f, .58f, t) * smooth(2.1f, 1.3f, t), hold = smooth(2.0f, 2.8f, t), u = std::fmod(std::max(0.f, t - 2.7f), 5.6f), sway = std::sin(t * 1.55f) * hold;
        const float sag = hold * key(u, {{.3f, 0}, {3.7f, 1}, {3.92f, 1.15f}, {4.10f, -.42f}, {4.34f, .14f}, {4.55f, 0}}), peek = hold * smooth(1.2f, 1.42f, u) * smooth(3.0f, 2.8f, u), start = smooth(.50f, .30f, t);
        const float duck = key(t, {{0, 0}, {.08f, 1}, {.22f, -.4f}, {.34f, 0}}), dip = key(t, {{.24f, 0}, {.37f, 1}, {.54f, -.28f}, {.70f, 0}}), fly = key(t, {{.05f, 0}, {.15f, 1}, {.33f, 0}}), side = std::sin((t - .50f) * 5.6f) * smooth(.44f, .7f, t) * smooth(2.4f, 1.6f, t);
        for (int s = 0; s < 2; s++) {
            float k = pop(t - (s ? .235f : .195f)), k1 = clamp(k, 0, 1), f = s ? -1.f : 1.f, shake = sag > .5f ? .010f * (sag - .5f) * std::sin(t * 47 + s * 2) : 0, up = raise_ + .02f + 1.1f * (k - k1) - .23f * sag + .13f * f * no + .035f * f * sway + shake;
            Arm in = ori(ik(s, .115f, 1.352f, .178f, CHEST, {.9f, -1, -.4f}, 0, 0, 0, SOFT), s, {.06f, 1, .12f}, {-.1f, -.1f, 1}), out = ori(ik(s, .094f + .432f * std::cos(up), 1.462f + .432f * std::sin(up), .062f - .22f * (k - k1), CHEST, {0, -1, -.25f}, 0, 0, 0, OPEN), s, {std::cos(up * 1.15f), std::sin(up * 1.15f) + .13f, .10f}, {-.10f, -.02f, 1});
            Arm a = lerpStruct(in, out, k1); a.z += .075f * std::sin(PI * k1); a.spread = 1.25f * k1 + .25f * std::max(0.f, k - k1); for (float& q : a.c) q += .10f * sag * k1; arm(s, a);
            c.f[s].x += w * f * .085f * smooth(.06f, .26f, t); c.f[s].yaw += w * f * 10; c.f[s].y += w * .05f * fly; c.f[s].pitch += w * 26 * fly; }
        c.hipY += w * (-.045f * duck - .042f * dip - .030f * smooth(.2f, .4f, t) - .010f * sag); c.hipX += w * (.020f * side + .010f * sway); c.hipR -= w * (2.2f * side + 1.2f * sway); c.spR += w * (3.0f * side + 1.4f * sway + 2.5f * no); c.spYaw -= w * 3.5f * no;
        c.spP += w * (8 * duck + 6 * dip + 3 + 3 * sag); c.chP -= w * 5 * smooth(.2f, .4f, t); c.hdYaw += w * (16 * no + 5 * peek); c.nkYaw += w * 6 * no; c.hdR += w * (4.5f * side + 3 * sway + 5 * peek); c.hdP += w * (4 + 4 * dip - 7 * duck + 4 * sag - 3 * peek);
        float shut = smooth(.26f, .40f, t) * (1 - peek); m[MF_SURPRISE] += w * .9f * start; m[MF_SHY] += w * .95f * L * shut; m[MF_WINK_R] += w * L * peek; m[MF_ANNOYED] += w * (1 - L) * .92f * (1 - start); m[MF_U] += w * (1 - L) * .34f * hold; m[MF_A] += w * .34f * smooth(.42f, .55f, t) * smooth(1.9f, 1.4f, t) * (.55f + .45f * std::fabs(no));
        c.lid += w * (1 - L) * .22f * (1 - start); c.blush = std::max(c.blush, w * mix(.62f, 1, L) * smooth(.05f, .35f, t)); c.ahoge += w * (1.3f + .8f * dip); c.shL += w * (4 + 4 * dip - 5 * sag); c.shR += w * (4 + 4 * dip - 5 * sag); c.gazeW *= 1 - .75f * w * L * (1 - peek) - .35f * w * std::fabs(no); break; }
    case A_PEEK: { // 손으로 눈을 가리고 손가락 사이로 몰래 봄
        float p = .5f + .5f * std::sin(t * 1.25f - 1.4f), open_ = smooth(.62f, .92f, p) * smooth(.8f, 1.4f, t);
        for (int s = 0; s < 2; s++) { Arm a = ori(ik(s, .047f, 1.490f, .168f, HEAD, {1, -1.1f, .05f}, 0, 0, 0, {.10f, .06f, .06f, .10f, .16f}), s, {.06f, 1, -.06f}, {-.04f, -.05f, -1}); a.spread = .5f + 2.1f * open_; arm(s, a); }
        c.hdP += w * (9 - 4 * open_); c.hdYaw += w * 6 * std::sin(t * .9f); c.spP += w * 4; c.lid += w * .95f * (1 - open_); c.blush = std::max(c.blush, w * .92f); c.shL += w * 7; c.shR += w * 7; c.f[0].yaw -= w * 12; c.f[1].yaw += w * 13; m[MF_U] += w * .20f; c.ahoge += w * .8f * open_; break; }
    case A_BLOWKISS: { // 손키스
        float out = smooth(.70f, 1.05f, t); Arm a = ori(ik(RT, .096f, 1.478f, .188f, HEAD, {1, -1.1f, .0f}, 0, 0, 0, SOFT), RT, {-.72f, .58f, -.38f}, {-.40f, .10f, -.90f}), b = ori(ik(RT, .135f, 1.425f, .355f, CHEST, {1, -1, -.2f}, 0, 0, 0, OPEN), RT, {-.05f, .30f, .95f}, {-.10f, .95f, -.30f});
        arm(RT, lerpStruct(a, b, out)); arm(LF, behind(0)); m[MF_CHU] += w * smooth(.25f, .45f, t) * smooth(.95f, .75f, t); c.lid += w * smooth(.22f, .4f, t) * smooth(.82f, .66f, t); m[MF_WINK_L] += w * smooth(.86f, 1.0f, t); m[MF_SMILE] += w * .22f * out; c.blush = std::max(c.blush, w * .40f); c.hdR += w * 6 * out; c.chP += w * 5 * smooth(.6f, .95f, t); c.f[0] = lerpStruct(c.f[0], Foot{.0f, .03f, -.08f, 4, 30, 0}, w * out); break; }
    case A_CHEEKS: { // 볼을 감싸고 몸을 배배
        float s2 = std::sin(t * 5.2f); for (int s = 0; s < 2; s++) arm(s, ori(ik(s, .106f, 1.446f, .082f, HEAD, {.8f, -1, .1f}, 0, 0, 0, {.1f, .12f, .14f, .18f, .24f}), s, {-.12f, 1, -.12f}, {-1, -.05f, -.22f})); m[MF_SMILE] += w * .55f; c.blush = std::max(c.blush, w * .60f); c.hdR += w * 7 * s2; c.hipYaw += w * 9 * s2; c.spYaw -= w * 5 * s2; c.hipX += w * .012f * s2; c.f[0].yaw -= w * 10; c.f[1].yaw += w * 11; c.ahoge += w * (.6f + .6f * std::fabs(s2)); c.shL += w * 5; c.shR += w * 5; break; }
    case A_POUT: { // 흥, 하고 고개를 돌렸다가 슬쩍 봄
        Pose p = preset(5); arm(LF, p.a[0]); arm(RT, p.a[1]); float away = key(t, {{0, 0}, {.28f, 1}, {1.7f, 1}, {2.05f, .55f}, {2.6f, .55f}}), look = smooth(1.75f, 1.95f, t) * smooth(2.75f, 2.55f, t); c.hdYaw += w * 27 * away; c.nkYaw += w * 7 * away; c.hdP -= w * 6 * away; c.lid += w * (.92f * smooth(.1f, .3f, t) * smooth(1.8f, 1.6f, t)); c.gx -= w * 12 * look; c.gazeW *= 1 - w; m[MF_ANNOYED] += w * .42f; m[MF_U] += w * .30f; c.blush = std::max(c.blush, w * .35f * look); break; }
    case A_HEART: { Pose p = preset(9); for (int s = 0; s < 2; s++) { p.a[s].z += .02f * key(t, {{.3f, 0}, {.5f, 1}, {.8f, 0}, {1.0f, 1}, {1.3f, 0}}); arm(s, p.a[s]); } c.hdR += w * 7; m[MF_WINK_L] += w * smooth(.35f, .5f, t) * smooth(1.9f, 1.7f, t); m[MF_SMILE] += w * .24f; c.blush = std::max(c.blush, w * .30f); break; }
    case A_HUG: { Pose p = preset(11); float b = std::sin(t * 9) * smooth(2.3f, 1.9f, t); for (int s = 0; s < 2; s++) { arm(s, p.a[s]); c.a[s].y += w * .010f * b; } m[MF_SMILE] += w * .75f; c.blush = std::max(c.blush, w * .25f); c.hipY += w * .008f * b; c.spP += w * 4; c.hdR += w * 5; c.ahoge += w * .8f; break; }
    default: break;
    }
}
