// 붙잡아 두는 포즈: 준비된 포즈, 직접 만든 포즈, 포즈 만들기 손잡이
#include "arms.h"

static const int UA[2] = {B_UpperArm_L, B_UpperArm_R}, LA[2] = {B_LowerArm_L, B_LowerArm_R}, HA[2] = {B_Hand_L, B_Hand_R}, UL[2] = {B_UpperLeg_L, B_UpperLeg_R}, LL[2] = {B_LowerLeg_L, B_LowerLeg_R}, FT[2] = {B_Foot_L, B_Foot_R}, TO[2] = {B_Toe_L, B_Toe_R};
static const int MID[2] = {B_Middle3_L, B_Middle3_R}, FR[3] = {B_Chest, B_Head, B_Hips};

static Pose stand() { Pose p{}; p.f[0] = {.004f, 0, .004f, 7, 0, 0}; p.f[1] = {-.004f, 0, -.012f, -9, 0, 0}; p.hipY = -.009f; p.spP = .3f; p.chP = -1; for (int s = 0; s < 2; s++) p.a[s] = restHand(s); return p; }
// 한쪽 다리에 기대 선 자세. k: 1 이면 왼쪽(화면 오른쪽) 다리에 무게. 무게를 실은 쪽 골반이 올라가고, 어깨는 반대로 기움
static void lean(Pose& p, float k) { p.hipX = .028f * k; p.hipY -= .006f * std::fabs(k); p.hipR = 4.2f * k; p.spR = -5.6f * k; p.chR = -2.2f * k; p.nkR = 3.2f * k; p.hipYaw = 3 * k; p.spYaw = -2 * k; }

int Engine::presets() { return 13; }
Pose Engine::preset(int id, int who) {
    Pose p = stand(); const int L = 0, R = 1; Arm* a = p.a; Foot* f = p.f;
    switch (id) {
    case 1: // 손 모으기
        a[L] = folded(0); a[R] = folded(1); lean(p, .5f); p.hdR = -2; p.smile = .06f; break;
    case 2: // 뒷짐
        a[L] = behind(0); a[R] = behind(1); lean(p, -.8f); p.chP = -4; p.hdR = 5; p.hdP = -1; f[L].x = .012f; f[L].z = .045f; f[L].yaw = 16; p.smile = .10f; break;
    case 3: // 허리에 손
        a[R] = hipFist(1); lean(p, -1.15f); f[L].x = .035f; f[L].z = .05f; f[L].yaw = 20; p.hdR = 4; p.hdYaw = 3; p.chYaw = 4; p.lid = .10f; break;
    case 4: // 허리 숙여 들여다보기
        a[L] = behind(0); a[R] = behind(1); p.hipP = 24; p.hipZ = -.115f; p.hipY = -.030f; p.spP = 10; p.chP = 4; p.nkP = -13; p.hdP = -20; p.hdR = 8; p.hipYaw = -5; f[L] = {.004f, 0, .02f, 5, 0, 0}; f[R] = {.020f, .004f, -.075f, -4, 16, 0}; p.smile = .14f; break;
    case 5: // 팔짱
        a[R] = ori(ik(R, -.075f, 1.262f, .172f, CHEST, {1, -.35f, -.05f}, 0, 0, 0, SOFT), R, {-.96f, .16f, -.12f}, {-.12f, -.35f, -.93f}); a[L] = ori(ik(L, -.070f, 1.232f, .148f, CHEST, {1, -.35f, -.05f}, 0, 0, 0, FIST), L, {-.95f, .22f, -.20f}, {-.1f, -.9f, -.35f});
        lean(p, -.9f); f[L].x = .03f; f[L].z = .045f; f[L].yaw = 18; p.hdR = -5; p.hdP = -2; p.lid = .12f; break;
    case 6: // 브이
        a[R] = ori(ik(R, .152f, 1.535f, .150f, HEAD, {1, -.95f, -.05f}, 0, 0, 0, VSIGN), R, {.20f, 1, .08f}, {.10f, -.06f, 1}); a[R].spread = 2.6f; a[L] = hipFist(0); lean(p, 1.0f); f[R].x = -.03f; f[R].z = .045f; f[R].yaw = -20; p.hdR = 8; p.hdYaw = -3; p.wink = 1; p.smile = .20f; break;
    case 7: // 볼 콕
        a[R] = ori(ik(R, .098f, 1.470f, .152f, HEAD, {1, -1.1f, .05f}, 0, 0, 0, POINT), R, {-.52f, .80f, -.36f}, {-.45f, -.05f, -.90f}); a[L] = ori(ik(L, -.075f, 1.262f, .160f, CHEST, {1, -.5f, .05f}, 0, 0, 0, SOFT), L, {-.95f, .22f, -.10f}, {-.1f, -.55f, -.8f});
        lean(p, .9f); f[L] = {.0f, 0, .01f, 4, 0, 0}; f[R] = {.085f, .0f, .070f, -14, 0, 10}; p.hdR = -7; p.hdYaw = -4; p.smile = .12f; p.shy = .12f; break;
    case 8: // 꽃받침
        for (int s = 0; s < 2; s++) { a[s] = ori(ik(s, .038f, 1.474f, .150f, HEAD, {.75f, -1.25f, .15f}, 0, 0, 0, CUP), s, {.52f, .84f, -.14f}, {-.12f, .16f, -.98f}); a[s].spread = .7f; }
        p.hdR = 5; p.hdP = 2; lean(p, .6f); f[R].x = .03f; f[R].yaw = 4; f[L].yaw = -2; p.smile = .22f; p.shy = .10f; break;
    case 9: // 손하트
        for (int s = 0; s < 2; s++) { a[s] = ori(ik(s, .104f, 1.312f, .300f, CHEST, {1, -.30f, -.10f}, 0, 0, 0, {.92f, .50f, .52f, .56f, .62f}), s, {-.50f, .86f, .06f}, {-.86f, -.50f, -.02f}); a[s].spread = .1f; }
        p.hdR = 5; p.hdP = 1; lean(p, .5f); p.smile = .24f; p.shy = .14f; break;
    case 10: // 머리 위 하트
        for (int s = 0; s < 2; s++) { a[s] = ori(ik(s, .084f, 1.876f, .010f, CHEST, {1, .05f, -.06f}, 0, 0, 0, SOFT), s, {-.84f, -.54f, .02f}, {-.54f, -.84f, .04f}); }
        lean(p, 1.0f); f[R] = {.03f, .0f, .03f, -14, 0, 0}; p.hdR = 5; p.smile = .85f; break;
    case 11: // 안아 줘
        for (int s = 0; s < 2; s++) { a[s] = ori(ik(s, .315f, 1.395f, .330f, CHEST, {.75f, -1, -.35f}, 0, 0, 0, OPEN), s, {.50f, .34f, .80f}, {-.62f, .52f, .58f}); a[s].spread = .8f; }
        p.spP = 4; p.chP = -3; p.hipZ = .01f; p.hdR = 5; f[R] = {.0f, .035f, -.095f, -6, 34, 0}; p.smile = .55f; p.shy = .10f; break;
    case 12: // 의자에 앉기
        p.seat = 1; p.turn = 24; p.hipY = -.425f; p.hipZ = -.05f; p.spP = 2; p.chP = -3; f[L] = {-.045f, 0, .330f, -3, 0, 24}; f[R] = {.040f, 0, .285f, 3, 0, -24};
        a[L] = ori(ik(L, .012f, 1.040f, .345f, HIPS, {1, .1f, -.5f}, 0, 0, 0, SOFT), L, {-.55f, -.30f, .78f}, {0, -1, -.15f}); a[R] = ori(ik(R, .030f, 1.058f, .330f, HIPS, {1, .1f, -.5f}, 0, 0, 0, SOFT), R, {-.62f, -.30f, .72f}, {0, -1, -.15f});
        p.hdYaw = -14; p.nkYaw = -5; p.hdR = 5; p.smile = .10f; break;
    case 13: // 쪼그려 앉기
        p.turn = 34; p.hipY = -.640f; p.hipZ = -.150f; p.hipP = 14; p.spP = 16; p.chP = 8; f[L] = {-.052f, 0, .035f, -2, 20, 26}; f[R] = {.046f, 0, -.010f, 4, 26, -26};
        for (int s = 0; s < 2; s++) a[s] = ori(ik(s, .034f, 1.458f, .140f, HEAD, {.35f, -1.2f, .4f}, 0, 0, 0, CUP), s, {.42f, .90f, -.10f}, {-.15f, .16f, -.97f});
        p.nkP = -12; p.hdP = -10; p.hdYaw = -20; p.nkYaw = -8; p.hdR = 7; p.smile = .12f; p.shy = .08f;
        if (who == GEM) { // 제미짱은 맨 허벅지라서, 무릎을 모아 끌어안고 넓은 소매로 다리를 가림
            p.turn = 14; p.hdYaw = -10; p.nkYaw = -4; p.nkP = -15; p.hdP = -17; p.spP = 20; p.chP = 10; p.hdR = 6; f[L].knee = 34; f[R].knee = -34;
            for (int s = 0; s < 2; s++) a[s] = ori(ik(s, .085f, .970f + (s ? .012f : 0), .400f + (s ? 0 : .012f), HIPS, {1, .25f, -.2f}, 0, 0, 0, SOFT), s, {-.96f, -.05f, .10f}, {-.10f, .05f, -1}); }
        break;
    }
    return p;
}

void Engine::pose(int id, bool now) {
    if (id != POSE_CUSTOM && (id < 0 || id > presets())) id = 0;
    if (now) snap_ = true;
    if (id == 0) { pose_ = 0; if (now) poseK = 0; return; }
    poseN_++;
    Pose cur_ = lerpStruct(from_, to_, smooth(0, 1, poseT)); if (id != POSE_CUSTOM) to_ = preset(id, who_); from_ = poseK > .01f ? cur_ : to_; poseT = now || poseK <= .01f ? 1 : 0; pose_ = id; if (now) { poseK = 1; from_ = to_; }
}
void Engine::custom(const float* v) { if (!edit_) poseN_++; Pose cur_ = lerpStruct(from_, to_, smooth(0, 1, poseT)); memcpy(&to_, v, sizeof to_); from_ = edit_ || poseK <= .01f ? to_ : cur_; poseT = edit_ || poseK <= .01f ? 1 : 0; pose_ = POSE_CUSTOM; if (edit_) poseK = 1; }

static Ctl still(const Pose& p) {
    Ctl c{}; for (int s = 0; s < 2; s++) { c.a[s] = p.a[s]; c.f[s] = p.f[s]; }
    c.hipX = p.hipX; c.hipY = p.hipY; c.hipZ = p.hipZ; c.hipP = p.hipP; c.hipYaw = p.hipYaw; c.hipR = p.hipR; c.spP = p.spP; c.spYaw = p.spYaw; c.spR = p.spR; c.chP = p.chP; c.chYaw = p.chYaw; c.chR = p.chR; c.nkP = p.nkP; c.nkYaw = p.nkYaw; c.nkR = p.nkR; c.hdP = p.hdP; c.hdYaw = p.hdYaw; c.hdR = p.hdR; c.shL = p.shL; c.shR = p.shR; return c;
}
void Engine::bounds(const Pose& p, float* o) {
    V3 sp0[BONE_COUNT]; Q sg[BONE_COUNT]; memcpy(sp0, pos, sizeof pos); memcpy(sg, g, sizeof g); float y0 = yaw_; yaw_ = p.turn; solve(still(p));
    o[0] = o[1] = .30f; o[2] = 1.0f; o[3] = 0;
    auto add = [&](V3 q, float r) { V3 v = view(q); o[0] = std::max(o[0], r - v.x); o[1] = std::max(o[1], r + v.x); o[2] = std::max(o[2], v.y + r); o[3] = std::max(o[3], r - v.y); };
    add(skin(B_Head, {0, 1.66f, -.02f}), .20f); add(skin(B_Chest, {0, 1.25f, -.16f}), .22f); for (int s = 0; s < 2; s++) { add(pos[UA[s]], .10f); add(pos[LA[s]], .16f); add(pos[HA[s]], .12f); add(skin(HA[s], rest[MID[s]]), .06f); add(pos[LL[s]], .10f); add(pos[FT[s]], .09f); add(skin(TO[s], rest[TO[s]] + V3{0, 0, .06f}), .07f); }
    if (p.seat > .5f) o[0] = std::max(o[0], .22f), o[1] = std::max(o[1], .22f);
    V3 hd = view(skin(B_Head, {0, 1.63f, 0})); o[4] = hd.x; o[5] = hd.y;
    yaw_ = y0; memcpy(pos, sp0, sizeof pos); memcpy(g, sg, sizeof g);
}

// ───────── 포즈 만들기 ─────────
void Engine::handles(float* xy) {
    V3 q[HANDLES] = {skin(B_Head, {0, 1.70f, .06f}), skin(B_Chest, {0, 1.40f, .13f}), skin(B_Hips, {0, 1.03f, .12f}), skin(HA[0], mix(rest[HA[0]], rest[MID[0]], .45f)), skin(HA[1], mix(rest[HA[1]], rest[MID[1]], .45f)), pos[LA[0]], pos[LA[1]], pos[FT[0]], pos[FT[1]], pos[LL[0]], pos[LL[1]]};
    for (int i = 0; i < HANDLES; i++) screen(q[i], xy[i * 2], xy[i * 2 + 1]);
}
void Engine::drag(int h, float x, float y, bool first) {
    Pose& p = to_; if (first) { dragX = x; dragY = y; } float dx = (x - dragX) / ppm_, dy = -(y - dragY) / ppm_; dragX = x; dragY = y;
    V3 d = unview({dx, dy, 0}); auto lim = [](float& v, float a, float b) { v = clamp(v, a, b); };
    if (h == H_HEAD) { p.hdYaw += dx * 260; p.hdP -= dy * 220; lim(p.hdYaw, -55, 55); lim(p.hdP, -40, 40); }
    else if (h == H_CHEST) { p.chR -= dx * 90; p.spR -= dx * 70; p.chP -= dy * 80; p.spP -= dy * 80; lim(p.chR, -24, 24); lim(p.spR, -24, 24); lim(p.chP, -22, 32); lim(p.spP, -22, 40); }
    else if (h == H_HIPS) { p.hipX += d.x; p.hipZ += d.z; p.hipY += dy; lim(p.hipX, -.28f, .28f); lim(p.hipZ, -.32f, .22f); lim(p.hipY, -.66f, .05f); }
    else if (h == H_HAND_L || h == H_HAND_R) {
        int s = h - H_HAND_L; Arm& a = p.a[s]; int f = a.fHead > .5f ? 1 : a.fHips > .5f ? 2 : 0; int b = FR[f];
        if (a.w < .99f) { // 내려뜨린 팔이면 지금 모양 그대로 끌 수 있는 상태로 바꿈
            V3 w = pos[HA[s]], e = pos[LA[s]] - pos[UA[s]], n = norm(w - pos[UA[s]]); V3 po = rot(conj(g[B_Chest]), norm(e - n * dot(e, n))); V3 q = rest[B_Chest] + rot(conj(g[B_Chest]), w - pos[B_Chest]); V3 f0 = norm(rest[MID[s]] - rest[HA[s]]), l0 = norm(rest[s ? B_Index1_R : B_Index1_L] - rest[s ? B_Little1_R : B_Little1_L]), n0 = cross(f0, l0) * (s ? -1.f : 1.f);
            V3 F = rot(conj(g[B_Chest]) * g[HA[s]], f0), N = rot(conj(g[B_Chest]) * g[HA[s]], n0); a.w = 1; a.x = q.x; a.y = q.y; a.z = q.z; a.fHead = a.fHips = 0; a.px = po.x; a.py = po.y; a.pz = po.z; a.ow = 1; a.fx = F.x; a.fy = F.y; a.fz = F.z; a.nx = N.x; a.ny = N.y; a.nz = N.z; a.twist = a.flex = a.dev = 0; b = B_Chest; }
        V3 t = skin(b, {a.x, a.y, a.z}) + d, o = pos[UA[s]], r = t - o; float M = len(rest[LA[s]] - rest[UA[s]]) + len(rest[HA[s]] - rest[LA[s]]); if (len(r) > M * .995f) t = o + norm(r) * (M * .995f); V3 q = rest[b] + rot(conj(g[b]), t - pos[b]); a.x = q.x; a.y = q.y; a.z = q.z; }
    else if (h == H_ELBOW_L || h == H_ELBOW_R) { int s = h - H_ELBOW_L; Arm& a = p.a[s]; V3 o = pos[UA[s]], n = norm(pos[HA[s]] - o), e = pos[LA[s]] + d - o; e = e - n * dot(e, n); if (len(e) > .01f) { V3 q = rot(conj(g[B_Chest]), norm(e)); a.px = q.x; a.py = q.y; a.pz = q.z; } }
    else if (h == H_FOOT_L || h == H_FOOT_R) { Foot& f = p.f[h - H_FOOT_L]; f.x += d.x; f.z += d.z; f.y = std::max(0.f, f.y + dy); lim(f.x, -.6f, .6f); lim(f.z, -.6f, .7f); lim(f.y, 0, .95f); }
    else { int s = h - H_KNEE_L; Foot& f = p.f[s]; V3 o = pos[UL[s]], n = norm(pos[FT[s]] - o), e = pos[LL[s]] - o, e1 = e + d; e = e - n * dot(e, n); e1 = e1 - n * dot(e1, n); if (len(e) > .01f && len(e1) > .01f) { float t = std::atan2(dot(cross(e, e1), n), dot(e, e1)) * R2D; f.knee = clamp(f.knee + t, -85, 85); } }
    from_ = to_; poseT = 1;
}
