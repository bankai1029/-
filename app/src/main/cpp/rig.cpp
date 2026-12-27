// 뼈대: 기본 움직임, 손발 IK, 흔들림, 만진 곳 찾기
#include "arms.h"
#include <cstring>

static const int SH[2] = {B_Shoulder_L, B_Shoulder_R}, UA[2] = {B_UpperArm_L, B_UpperArm_R}, LA[2] = {B_LowerArm_L, B_LowerArm_R}, HA[2] = {B_Hand_L, B_Hand_R};
static const int UL[2] = {B_UpperLeg_L, B_UpperLeg_R}, LL[2] = {B_LowerLeg_L, B_LowerLeg_R}, FT[2] = {B_Foot_L, B_Foot_R}, TO[2] = {B_Toe_L, B_Toe_R};
static const int FG[2][5][3] = {{{B_Thumb1_L, B_Thumb2_L, B_Thumb3_L}, {B_Index1_L, B_Index2_L, B_Index3_L}, {B_Middle1_L, B_Middle2_L, B_Middle3_L}, {B_Ring1_L, B_Ring2_L, B_Ring3_L}, {B_Little1_L, B_Little2_L, B_Little3_L}},
                                {{B_Thumb1_R, B_Thumb2_R, B_Thumb3_R}, {B_Index1_R, B_Index2_R, B_Index3_R}, {B_Middle1_R, B_Middle2_R, B_Middle3_R}, {B_Ring1_R, B_Ring2_R, B_Ring3_R}, {B_Little1_R, B_Little2_R, B_Little3_R}}};

// 쉬는 자세 네 가지. 클로드짱: 손 모으기, 뒷짐, 편하게 내리기, 허리에 손 / 제미짱: 팔짱, 편하게 내리기, 허리에 손, 턱에 손
static Arm restArm(int who, int posture, int s) {
    float k = s ? -1.f : 1.f; Arm a{}; a.out = -9; a.up = 3; a.el = 16; for (float& c : a.c) c = .22f; a.c[0] = .15f; a.py = -.3f; a.pz = -1; a.px = k;
    if (who == GEM) {
        a.out = -4; a.up = s ? 2 : 5; a.el = s ? 12 : 20; for (int i = 0; i < 5; i++) a.c[i] = .20f + .05f * i;   // 소매가 커서 조금 벌림
        if (posture == 0) a = crossed(s);
        if (posture == 2 && s == 1) a = hipFist(1);
        if (posture == 3) a = s ? chinHand() : chinRest();
        return a;
    }
    if (posture == 0) { a = folded(s); for (float& c : a.c) c = .16f; a.up = 3; a.out = -9; a.el = 16; }
    if (posture == 1) a = behind(s);
    if (posture == 3 && s == 1) { a.w = 1; a.x = k * .178f; a.y = 1.175f; a.z = .012f; a.fHips = 1; a.px = k; a.py = .1f; a.pz = -.55f; a.flex = 22; for (float& c : a.c) c = .85f; a.c[0] = .5f; }
    return a;
}

void Engine::base(Ctl& c, float dt) {
    // 포즈를 바꾸면 0.6초에 걸쳐 옮겨 감
    poseT = std::min(1.f, poseT + dt / .6f); bool held = pose_ && !fly_ && !film_; poseK = clamp(poseK + (held ? dt : -dt) / (fly_ || film_ ? .4f : .6f), 0, 1); Pose P = lerpStruct(from_, to_, smooth(0, 1, poseT)); float k = smooth(0, 1, poseK), live = edit_ ? 0 : 1;
    auto mx = [&](float a, float b) { return a + (b - a) * k; };
    // 튀어나갔다 돌아오기: 움츠렸다가 확 나오고, 돌아갈 땐 조금 느긋하게
    if (fly_ || flyK > 0) { flyT += dt; if (fly_ == 2) { float t = std::max(0.f, flyT - .06f); flyK = std::max(flyFrom * std::exp(-9 * t), 1 - std::exp(-11.5f * t) * (std::cos(11.5f * t) + std::sin(11.5f * t))); } else if (fly_) { float t = clamp((flyT - .15f) / .36f, 0, 1); flyK = std::max(flyFrom, t < .5f ? 4 * t * t * t : 1 - 4 * (1 - t) * (1 - t) * (1 - t)); if (fly_ == 1) flyK += .022f * smooth(1.02f, 1.12f, flyT) * smooth(1.44f, 1.32f, flyT); } else { float t = clamp(flyT / .46f, 0, 1); flyK = flyFrom * (1 - smooth(0, 1, t)); if (t >= 1) flyK = 0; } }
    // 자세 바꾸기
    postNext -= dt; if (postNext < 0 && act_ == A_NONE && !pat_ && !grab_ && !pose_) { prevPosture = posture; posture = (posture + 1 + rng.i(3)) % 4; postT = 0; postNext = rng.r(16, 38); }
    postT = std::min(1.f, postT + dt / 1.1f); float pt = smooth(0, 1, postT);
    for (int s = 0; s < 2; s++) { c.a[s] = held ? to_.a[s] : restArm(who_, posture, s); armKey_[s] = held ? 1000 + poseN_ : posture; armQ_[s] = held ? .62f : .46f; }   // 팔은 목표만 바꾸고, 옮겨 가는 건 flowArm 에서
    // 무게 중심을 한쪽 다리로 옮겼다가 돌아옴
    shiftNext -= dt; if (shiftNext < 0) { shiftTo = shiftTo > 0 ? -rng.r(.5f, 1) : rng.r(.5f, 1); shiftNext = rng.r(5, 13); }
    en_ += (energy_ - en_) * std::min(1.f, dt * 2);
    shift += (shiftTo - shift) * (1 - std::exp(-dt * 1.7f));
    float br = std::sin(time * 2 * PI / 3.7f) * live, sw = (std::sin(time * .61f) * .6f + std::sin(time * .37f + 1.3f) * .4f) * live, tired = (1 - en_) * (1 - .6f * k);
    c.breath = br; c.hipY = mx(-.009f, P.hipY) - .0018f * br - .012f * tired; c.hipX = mx(.018f * shift, P.hipX) + .0025f * sw * (1 - .5f * k); c.hipR = mx(2.4f * shift, P.hipR); c.hipYaw = mx(2.2f * shift, P.hipYaw) + .8f * sw * (1 - .6f * k);
    c.hipZ = mx(0, P.hipZ); c.hipP = mx(0, P.hipP); c.spR = mx(-3.3f * shift, P.spR); c.spYaw = mx(-1.2f * shift, P.spYaw); c.chR = mx(-1.2f * shift, P.chR); c.nkR = mx(1.1f * shift, P.nkR);
    c.spP = mx(.3f, P.spP) - .35f * br + 5 * tired; c.chP = mx(-1.0f, P.chP) - .9f * br + 6 * tired; c.chYaw = mx(0, P.chYaw) + .5f * sw; c.nkP = mx(0, P.nkP) + .5f * br + 6 * tired; c.nkYaw = mx(0, P.nkYaw);
    c.hdP = mx(0, P.hdP); c.hdYaw = mx(0, P.hdYaw); c.hdR = mx(.3f * shift, P.hdR) + .7f * sw; c.shL = mx(0, P.shL) + 1.1f * br; c.shR = mx(0, P.shR) + 1.1f * br;
    if (who_ == GEM) { // 턱을 살짝 들고 삐딱하게
        float th = (posture == 3 ? pt : prevPosture == 3 ? 1 - pt : 0) * (1 - k); c.hdP -= 1.5f * (1 - k); c.hdR += (1.2f * shift - 5 * th) * (1 - k); c.hdYaw += 4 * th; c.hipR += .8f * shift * (1 - k); c.spR -= .9f * shift * (1 - k); c.lid += .05f * (1 - k); }
    // 발: 살짝 벌리고 한 발은 바깥으로
    Foot f0{.004f, 0, .004f, 7, 0, 0}, f1{-.004f, 0, -.012f, -9, 0, 0}; c.f[0] = lerpStruct(f0, P.f[0], k); c.f[1] = lerpStruct(f1, P.f[1], k);
    c.headFollow = mx(1, .5f) * live; c.gazeW = live; c.m[MF_SMILE] += P.smile * k; c.m[MF_SHY] += P.shy * k; c.m[P.wink > 0 ? MF_WINK_L : MF_WINK_R] += std::fabs(P.wink) * k; c.lid += P.lid * k; seatK = P.seat * k;
    float yt = P.turn * k + editYaw_; yaw_ += (yt - yaw_) * (1 - std::exp(-dt * (edit_ ? 18 : 6)));

    // 둘러보기: 평소엔 정면을 보다가 가끔 딴 데를 봄
    wanderT -= dt; if (wanderT < 0) { if (rng.f() < .55f) { wander = {}; wanderT = rng.r(2.5f, 6); } else { wander = {rng.r(-16, 16), rng.r(-7, 7), 0}; wanderT = rng.r(.8f, 2.4f); } }
}

// 화면의 한 점을 쳐다봄
void Engine::look(float x, float y, float s) {
    lookTo = s; if (s <= 0) return; V3 o, d; ray(x, y, o, d); float t = (1.0f - o.z) / d.z; look_ = o + d * t;
}

void Engine::face(Ctl& c, float dt) {
    // 눈 깜빡임
    blinkT -= dt; if (blinkT < 0) { blink = .001f; blinkN = rng.f() < .16f ? 1 : 0; blinkT = rng.r(2.2f, 6.2f); }
    float bl = 0; if (blink > 0) { blink += dt; float t = blink; bl = t < .06f ? t / .06f : t < .10f ? 1 : 1 - (t - .10f) / .11f; if (t > .21f) { bl = 0; blink = blinkN-- > 0 ? .001f : 0; } } if (edit_) bl = 0; bl *= 1 - sat(c.dark * 1.5f);
    // 기분
    moodLeft -= dt; float on = moodLeft > 0 ? moodS : 0; for (int i = 0; i < MD_COUNT; i++) mv[i] += ((i == mood_ ? on : 0) - mv[i]) * (1 - std::exp(-dt * 9));
    float* m = c.m; m[MF_SURPRISE] += mv[MD_SURPRISED]; m[MF_SHY] += mv[MD_SHY]; m[MF_FLAT] += mv[MD_SAD] * .8f;
    if (who_ == GEM) { m[MF_SMIRK] += mv[MD_SMILE] * .62f + mv[MD_SMUG] * .95f; m[MF_GLARE] += mv[MD_ANNOYED] * .95f; m[MF_SPARK] += mv[MD_SPARK]; m[MF_SURPRISE] -= mv[MD_SURPRISED] * .28f; c.lid -= mv[MD_SMUG] * .16f; }
    else { m[MF_SMILE] += mv[MD_SMILE] * .9f + mv[MD_SPARK] * .9f; m[MF_ANNOYED] += mv[MD_ANNOYED]; m[MF_FLAT] += mv[MD_SMUG] * .35f; }
    c.lid += mv[MD_SLEEPY] * .62f + mv[MD_SMUG] * .30f + mv[MD_SAD] * (who_ == GEM ? .02f : .18f); c.hdP += 5 * mv[MD_SAD] + 4 * mv[MD_SLEEPY] - 3.5f * mv[MD_SMUG]; c.nkP += 3 * mv[MD_SAD];
    c.lid += .22f * (1 - en_);
    // 말하기
    float tgt[5] = {}, open = 0; if (!talk_.empty()) { talkT += dt; int i = int(talkT / talkU); if (i >= (int)talk_.size()) talk_.clear(); else { static const char* K = "aiueo"; const char* q = strchr(K, talk_[i]); float f = talkT / talkU - i; if (q && *q) { tgt[q - K] = (who_ == GEM ? .62f : .74f) * std::sin(PI * std::min(1.f, f * .8f + .2f)); open = 1; } } }
    if (act_ == A_KISS) talk_.clear();   // 입을 맞추는 동안엔 말을 멈춤
    talkW += ((talk_.empty() ? 0 : 1) - talkW) * (1 - std::exp(-dt * 6)); (void)open;
    for (int i = 0; i < 5; i++) { mouth[i] += (tgt[i] - mouth[i]) * (1 - std::exp(-dt * 26)); m[MF_A + i] += mouth[i] * (1 - .8f * sat(m[MF_SMILE])); }
    c.hdP += 1.6f * talkW * std::sin(time * 5.1f) * std::sin(time * 1.7f); c.hdR += 1.4f * talkW * std::sin(time * 2.3f); c.chP -= .6f * talkW * std::sin(time * 3.1f);
    // 졸기
    sleepW += ((asleep_ ? 1 : 0) - sleepW) * (1 - std::exp(-dt * 2.2f)); if (sleepW > .002f) {
        float nod = std::pow(.5f + .5f * std::sin(time * .9f), 3.f), up = smooth(.93f, 1, .5f + .5f * std::sin(time * .23f)); c.nkP += sleepW * (8 + 9 * nod) * (1 - up); c.hdP += sleepW * (7 + 7 * nod) * (1 - up); c.hdR += sleepW * 5 * std::sin(time * .4f); c.spP += sleepW * 3; c.lid = mix(c.lid, 1, sleepW * (1 - .5f * up)); c.gazeW *= 1 - sleepW; c.shL -= 2 * sleepW; c.shR -= 2 * sleepW; }
    // 쓰다듬기
    patTo += ((pat_ ? 1 : 0) - patTo) * (1 - std::exp(-dt * 7)); patW = patTo; if (patW > .002f) {
        float x = clamp(patX, -1, 1); c.hdR += patW * (-7 * x + 2.5f * std::sin(time * 6)); c.hdP += patW * 8; c.nkP += patW * 4; c.lid = mix(c.lid, who_ == GEM ? .34f : .96f, patW); if (who_ == GEM) { c.gx += 9 * patW; c.gy += 3 * patW; c.hdYaw += 6 * patW; c.blush = std::max(c.blush, .42f * patW); } m[MF_SHY] += patW * .55f; c.shL += 3 * patW; c.shR += 3 * patW; c.gazeW *= 1 - .9f * patW; c.hipY -= .006f * patW; }

    // 시선: 눈이 먼저 가고 고개가 천천히 따라감
    lookW += (lookTo - lookW) * (1 - std::exp(-dt * 5));
    V3 e = skin(B_Head, sh_->eye); V3 dv = look_ - e; float ty = std::atan2(dv.x, dv.z) * R2D, tp = -std::atan2(dv.y, std::hypot(dv.x, dv.z)) * R2D;
    // 놓여 있을 땐 화면을 보는 사람(카메라)을 봄
    V3 cv = unview(lens()) - e; float cp = -std::atan2(cv.y, std::hypot(cv.x, cv.z)) * R2D, cy = std::atan2(cv.x, cv.z) * R2D; if (edit_ || act_ >= A_TURN_OUT) cp = cy = 0;
    float wy = mix(wander.x + cy, ty, lookW), wp = mix(wander.y + cp * .6f, tp, lookW); wy = clamp(wy, -62, 62); wp = clamp(wp, -34, 40);
    float share = .62f * c.headFollow * c.gazeW; V3 ht{wy * share, wp * share, 0};
    // 임계 감쇠 스프링으로 고개 돌리기. 식을 그대로 풀어서, 간격이 아무리 길어도 목표를 지나쳐 튕기지 않음
    { float w0 = 6.2f, q = std::exp(-w0 * dt); V3 x = headA - ht, y = headV + x * w0; headA = ht + (x + y * dt) * q; headV = (headV - y * (w0 * dt)) * q; }
    c.nkYaw += headA.x * .38f; c.hdYaw += headA.x * .62f; c.nkP += headA.y * .3f; c.hdP += headA.y * .7f; c.chYaw += headA.x * .10f; c.hdR += -headA.x * .06f;
    // 고개가 끄덕이거나 기울어도 눈은 보던 데를 계속 봄
    V3 fw = rot(g[B_Head], {0, 0, 1}); float hy = std::atan2(fw.x, fw.z) * R2D, hp = -std::atan2(fw.y, std::hypot(fw.x, fw.z)) * R2D; if (snap_ || edit_) { hy = headA.x; hp = headA.y; }
    V3 et{clamp((wy - hy) * c.gazeW + c.gx, -13, 13), clamp(clamp((wp - hp) * c.gazeW, -4.5f, 7) + c.gy, -8, 8), 0}; eye += (et - eye) * (1 - std::exp(-dt * 22));
    // 붉어짐: 부끄러운 표정이면 저절로 조금, 나머지는 동작이 정함
    { float t = std::max(c.blush, m[MF_SHY] * .30f); blush_ += (t - blush_) * (1 - std::exp(-dt * (t > blush_ ? 7 : 1.6f))); c.blush = blush_; }
    if (who_ == GEM) cool(c);
    c.lid = std::max(c.lid, 0.f); float base = std::min(1.f, c.lid); float closedBy = sat(m[MF_SMILE] + (who_ == GEM ? 0 : m[MF_SHY])); m[MF_BLINK] += std::max(base, bl * (1 - base) + base) * (1 - closedBy);
    for (int i = 0; i < MORPH_COUNT; i++) m[i] = clamp(m[i] + dbg[i], 0, 1); m[MF_SURPRISE] *= 1 - .7f * m[MF_BLINK];
}

void Engine::cool(Ctl& c) {
    float* m = c.m; float s = std::max(0.f, m[MF_SMILE]), small = s * (1 - smooth(.42f, .72f, s)); m[MF_SMIRK] += small * 1.5f; m[MF_SMILE] = s - small;
    float sh = std::max(0.f, m[MF_SHY]); m[MF_FLUSTER] += sh; m[MF_SHY] = 0; c.gx += 7 * sat(sh); c.gazeW *= 1 - .6f * sat(sh);   // 눈을 감는 대신 딴 데를 봄
    float a = m[MF_ANNOYED]; m[MF_GLARE] += a * .95f; m[MF_ANNOYED] = a * .2f;
    m[MF_SMIRK] = sat(m[MF_SMIRK]) * (1 - .85f * sat(m[MF_GLARE] + m[MF_FLUSTER] + m[MF_SURPRISE])); m[MF_SPARK] *= 1 - sat(m[MF_SURPRISE]);
}

bool Engine::calm() const { return !flying() && act_ == A_NONE && !wait_ && keyT_ > 1.3f && way_[0].t > 1.3f && way_[1].t > 1.3f && kickT_ > 1.2f && !pat_ && patW < .02f && grabW < .02f && talk_.empty() && lookTo <= 0 && postT >= 1 && len(headV) < 3; }

void Engine::play(int act, float speed) { if (act < A_NONE || act >= A_COUNT) return; // A_NONE 이면 하던 동작을 부드럽게 그만둠
    if (act != A_NONE && kickT_ < .17f) { wait_ = act; waitT = .17f - kickT_; waitS = speed; return; }   // 콕 찔린 직후면, 먼저 움찔하고 나서 반응함
    wait_ = A_NONE; start(act, speed); }
void Engine::start(int act, float speed) { act_ = act; actT = 0; actSpeed = speed; actN_++; film_ = act == A_FALL; filmEnd = 0; if (film_) { fly_ = 0; flyK = flyFrom = 0; cam_ = shot(0); } if (act == A_TURN_IN) spin_ = -450; }
void Engine::mood(int m, float s, float sec) { mood_ = m; moodS = s; moodLeft = sec; }
void Engine::speak(const std::string& v, float unit) { talk_ = v; talkT = 0; talkU = unit; }
void Engine::pat(bool on, float x) { pat_ = on; if (on) patX += (x - patX) * .25f; }
void Engine::grab(bool on) { grab_ = on; if (!on && grabW > .5f) play(A_LAND); }

// 폰이 버벅여서 한 장이 늦어도 움직임은 늘 1/30초 이하로 잘게 나눠 계산함.
// 긴 간격을 한 번에 계산하면 용수철이 폭주해서 고개와 머리카락이 옆으로 확 튕겨 나갔다가 돌아옴
void Engine::update(float dt) {
    if (dt > .9f) { for (auto& s : sp) s.init = false; dt = .033f; } // 오래 쉬었다가 다시 그리는 첫 장
    dt = clamp(dt, 0, .3f); int n = std::max(1, (int)std::ceil(dt * 30 - .06f)); for (int i = 0; i < n; i++) step(dt / n);
}

void Engine::step(float dt) {
    time += dt; filmStep(dt); Ctl c{}; base(c, dt);
    if (wait_ && (waitT -= dt) <= 0) { int a = wait_; wait_ = A_NONE; start(a, waitS); }
    int key = 0; if (act_ != A_NONE) { actT += dt * actSpeed; if (film_ && !filmEnd) cam_ = shot(actT); float D = duration(act_); if (actT >= (D > 100 ? D : D - .26f)) act_ = A_NONE; else { action(c, act_, actT); key = actN_; } }   // 끝나고 제자리로 돌아오는 0.3초는 결(flow)이 맡음
    flow(c, key, dt);
    { // 빙글 도는 각도. 나갈 때는 점점 빨리 돌아 옆모습에서 멈추고, 들어올 때는 옆모습에서 시작해 한 바퀴 더 돌고 섬. 치마와 머리카락은 도는 힘에 끌려 퍼짐
        float to = act_ == A_TURN_OUT ? 270 * std::pow(sat((actT - .10f) / .40f), 2.2f) : act_ == A_TURN_IN ? -450 * std::pow(1 - sat(actT / .85f), 2.4f) : 0, w1 = act_ >= A_TURN_OUT && dt > 0 ? clamp((to - spin_) / dt * D2R, -30, 30) : 0;
        if (act_ >= A_TURN_OUT && actT <= dt * 1.5f) spinW = w1; spinA = dt > 0 ? clamp((w1 - spinW) / dt, -90, 90) : 0; spinW = w1; spin_ = to; }
    if (act_ != A_TOSS) { propK *= std::exp(-dt * 16); propU = -1; }
    // 창이 움직이면 관성으로 몸이 흔들림
    V3 v = unview(win_ * (1 / ppm_)); V3 a = dt > 0 ? (v - winV) * (1 / dt) : V3{}; winV = v; float al = len(a); if (al > 60) a = a * (60 / al);
    grabW += ((grab_ ? 1 : 0) - grabW) * (1 - std::exp(-dt * 10));
    V3 sa = V3{-a.x * 9 - v.x * 14, a.y * .02f, 0} - swing * 70.f - swingV * 7.f; swingV += sa * dt; swing += swingV * dt; swing.x = clamp(swing.x, -34, 34);
    if (grabW > .002f) { float g_ = grabW, t = time; // 들려서 대롱대롱
        c.hipR += -swing.x * .55f * g_; c.spR += -swing.x * .2f * g_; c.hdR += swing.x * .35f * g_; c.hipY += .030f * g_; c.hipP += 4 * g_;
        for (int s = 0; s < 2; s++) { float k = s ? -1.f : 1.f; c.f[s].y += g_ * (.055f + .018f * std::sin(t * 7 + s * PI)); c.f[s].z += g_ * (-.045f + .05f * std::sin(t * 7 + s * PI)); c.f[s].pitch += g_ * 32; c.f[s].x += g_ * (swing.x * -.0022f);
            Arm q{}; q.w = 0; q.out = 34 + 7 * std::sin(t * 9 + s * 2); q.up = 24 + 9 * std::sin(t * 8 + s); q.el = 62; q.px = k; q.pz = -1; for (float& f : q.c) f = .2f; q.spread = 1; if (grab_) { c.a[s] = q; armKey_[s] = 5000; armQ_[s] = 1.5f; } }
        c.m[MF_SURPRISE] += .75f * g_; c.ahoge += g_; c.gy += 4 * g_; }
    face(c, dt); shoe_ += ((shoes_ ? 1 : 0) - shoe_) * (1 - std::exp(-dt * 12)); solve(c, dt); settle(); if (film_ && !filmEnd) cam_ = shot(actT); springs(dt, film_ ? filmWind() * (-1 / .85f) : a); cur = c; snap_ = false;
}

// ───────── 넘어가는 결 ─────────
// 동작이 바뀌는 순간 목표는 새 자세로 바로 바뀌고, 지금 자세와의 차이만 남아서 용수철처럼 사라진다.
// 골반과 몸통이 먼저 느긋하게, 고개와 팔이 그 뒤를, 손목과 손가락이 맨 나중에 따라와서 한꺼번에 딱 멈추지 않는다.
struct Ease { float a, b, c, d; };   // x' = a x + b v, v' = c x + d v. 식을 그대로 풀어서 간격이 길어도 튕기지 않음
static Ease ease(float w, float z, float dt) {
    if (z >= .999f) { float e = std::exp(-w * dt); return {e * (1 + w * dt), e * dt, -e * w * w * dt, e * (1 - w * dt)}; }
    float q = w * std::sqrt(1 - z * z), e = std::exp(-z * w * dt), co = std::cos(q * dt), si = std::sin(q * dt) / q; return {e * (co + z * w * si), e * si, -e * w * w * si, e * (co - z * w * si)};
}
enum { G_NONE, G_HIP, G_SPINE, G_CHEST, G_NECK, G_HEAD, G_FOOT, G_FACE, G_EYE, G_ETC, G_N };
static const float GW[G_N] = {0, 7.4f, 7.9f, 8.6f, 9.4f, 10.2f, 9, 18, 24, 15}, GZ[G_N] = {0, .80f, .78f, .76f, .80f, .72f, 1, 1, 1, 1};              // 빠르기와 남는 흔들림
static const float KW[G_N] = {0, 9.5f, 10.5f, 11.5f, 12.5f, 13.5f, 11, 0, 0, 0}, KZ[G_N] = {0, .50f, .46f, .44f, .46f, .38f, .8f, 0, 0, 0};          // 콕 찔렸을 때
struct Groups { uint8_t g[CTL_N] = {}; Groups() { const Ctl z{}; auto set = [&](const float* a, int n, int k) { for (int i = 0; i < n; i++) g[a - (const float*)&z + i] = k; };
    set(&z.hipX, 6, G_HIP); set(&z.spP, 3, G_SPINE); set(&z.chP, 3, G_CHEST); set(&z.shL, 2, G_CHEST); set(&z.nkP, 3, G_NECK); set(&z.hdP, 3, G_HEAD); set(&z.f[0].x, 12, G_FOOT); set(z.m, MORPH_COUNT, G_FACE); set(&z.lid, 1, G_FACE); set(&z.gx, 4, G_EYE); set(&z.ahoge, 4, G_ETC); } };
static const Groups GR;
struct Gait { float q, z, dip, pull; };   // q: 빠르기, z: 1 이면 지나치지 않고 멈춤(얼굴에 손이 닿는 동작), dip: 시작할 때 몸을 살짝 낮춤, pull: 뻗기 전에 반대로 당김
static Gait gait(int a) {
    switch (a) {
    case A_KISS: case A_BLOCK: case A_TURN_OUT: case A_TURN_IN: return {2.4f, 1, 0, 0};
    case A_FALL: return {1.3f, 1, 0, 0};
    case A_STARTLE: case A_STUMBLE: case A_HOP: case A_LAND: case A_POKE_BELLY: return {1.8f, .9f, 0, 0};
    case A_POKE_L: case A_POKE_R: case A_NOD: case A_SHAKE: return {1.4f, .85f, 0, 0};
    case A_COUGH: case A_THINK: case A_SHY: case A_YAWN: case A_HAIRPIN: case A_CHEEKS: case A_PEEK: case A_BLOWKISS: case A_TWOFINGER: case A_FLIPHAIR: case A_HEART: return {1.05f, 1, .8f, .4f};
    default: return {1.08f, .76f, 1, 1};
    }
}
float Engine::quick(int a) { return gait(a).q; }
void Engine::flow(Ctl& c, int key, float dt) {
    float* x = (float*)&c; const uint8_t* G = GR.g; const int A0 = int((float*)&c.a[0] - x), A1 = A0 + 2 * int(sizeof(Arm) / 4);
    if (snap_ || edit_) { for (int i = 0; i < CTL_N; i++) off_[i] = offV_[i] = kick_[i] = kickV_[i] = outV_[i] = 0; key_ = key; keyT_ = 9; }
    else if (key != key_) {
        Gait q = gait(key ? act_ : A_NONE); keyQ_ = key ? q.q : .80f; for (int i = 0; i < CTL_N; i++) if (G[i]) { off_[i] = out_[i] - x[i]; offV_[i] = outV_[i]; }
        if (key) { const Ctl z{}; offV_[&z.hipY - (const float*)&z] -= .12f * q.dip; offV_[&z.spP - (const float*)&z] += 15 * q.dip; }
        for (int f = 0; f < 2; f++) { const float* o = off_ + ((float*)&c.f[f] - x); step0_[f] = std::hypot(o[0], o[2]); }
        key_ = key; keyT_ = 0; }
    keyT_ += dt; kickT_ += dt; float ramp = .30f + .70f * smooth(0, .15f / keyQ_, keyT_); Ease e[G_N], k[G_N]; for (int i = 1; i < G_N; i++) { e[i] = ease(GW[i] * keyQ_ * ramp, GZ[i], dt); if (KW[i] > 0) k[i] = ease(KW[i], KZ[i], dt); }
    for (int i = 0; i < CTL_N; i++) { if (i >= A0 && i < A1) continue; int q = G[i]; if (q) { const Ease& E = e[q]; float o = off_[i], v = offV_[i]; off_[i] = E.a * o + E.b * v; offV_[i] = E.c * o + E.d * v; x[i] += off_[i]; } outV_[i] = snap_ ? 0 : (x[i] - out_[i]) / std::max(dt, 1e-4f); out_[i] = x[i]; }
    for (int f = 0; f < 2; f++) { const float* o = off_ + ((float*)&c.f[f] - x); float d = std::hypot(o[0], o[2]), u = step0_[f] > .012f ? sat(d / step0_[f]) : 0, b = 4 * u * (1 - u); c.f[f].y = std::max(0.f, c.f[f].y) + b * std::min(.030f, .45f * step0_[f]); c.f[f].pitch += b * std::min(15.f, 240 * step0_[f]); }   // 발은 끌지 않고 살짝 들어 옮김
    if (key && act_ != A_BLOCK && act_ < A_TURN_OUT) { // 자세를 잡고 멈춰 있는 동안에도 숨쉬듯 조금씩 움직이게
        float t = time, q = smooth(.2f, .9f, keyT_); c.spR += q * (.55f * std::sin(t * 1.9f) + .35f * std::sin(t * 3.1f + 1)); c.chYaw += q * .7f * std::sin(t * 1.45f + 2); c.chP += q * .5f * std::sin(t * 2.3f); c.hdR += q * (.9f * std::sin(t * 1.7f + .6f) + .5f * std::sin(t * 2.9f)); c.hdYaw += q * .9f * std::sin(t * 1.25f + 3); c.hdP += q * .7f * std::sin(t * 2.05f + 1.2f); c.hipX += q * .0022f * std::sin(t * 1.6f); }
    if (kickT_ < 2.5f) for (int i = 0; i < CTL_N; i++) if (KW[G[i]] > 0) { const Ease& E = k[G[i]]; float o = kick_[i], v = kickV_[i]; kick_[i] = E.a * o + E.b * v; kickV_[i] = E.c * o + E.d * v; x[i] += kick_[i]; }
    for (int f = 0; f < 2; f++) c.f[f].y = std::max(0.f, c.f[f].y);
}
void Engine::nudge(int part, float x) {
    if (hidden_ || flying() || act_ == A_BLOCK || act_ == A_KISS || act_ >= A_FALL) return;
    float* v = kickV_; const Ctl z{}; static const float KS[G_N] = {0, 3.4f, 3.1f, 2.7f, 1.5f, 1.3f, 1.6f, 0, 0, 0}; auto add = [&](const float& ch, float a) { int i = int(&ch - (const float*)&z); v[i] += a * KS[GR.g[i]]; }; for (Way& y : way_) y.q = std::max(y.q, 1.2f); float cx, cy; screen(pos[B_Spine], cx, cy); float s = x > cx ? 1.f : -1.f; int S = s > 0 ? 0 : 1;   // s: 닿은 쪽. 화면 오른쪽이면 캐릭터의 왼쪽(+)
    kickT_ = 0; blink = blink > 0 ? blink : .001f;
    switch (part) {
    case R_HEAD: case R_PIN: case R_HAIR: { float r = part == R_HEAD ? .5f : 1; add(z.hdP, 150 * (part == R_HAIR ? .4f : 1)); add(z.nkP, 60); add(z.hdR, 110 * s * r); add(z.hdYaw, -60 * s * r); add(z.hipY, -.09f); add(z.spP, 24); break; }
    case R_CHEEK_L: case R_CHEEK_R: { s = part == R_CHEEK_L ? 1.f : -1.f; add(z.hdYaw, -210 * s); add(z.nkYaw, -70 * s); add(z.hdR, 95 * s); add(z.chYaw, -40 * s); add(z.hipX, -.07f * s); break; }
    case R_NOSE: add(z.hdP, -190); add(z.nkP, -70); add(z.spP, -40); add(z.hipZ, -.10f); break;
    case R_SHOULDER: add(s > 0 ? z.shL : z.shR, -120); add(z.chR, -44 * s); add(z.spR, -40 * s); add(z.chYaw, -60 * s); add(z.hdR, 60 * s); add(z.hipX, -.07f * s); break;
    case R_ARM: add(z.chYaw, -70 * s); add(z.spYaw, -40 * s); add(z.spR, 26 * s); add(z.hipX, -.09f * s); add(z.hdYaw, 50 * s); way_[S].offV.p.x -= .55f * s; way_[S].offV.p.z += .20f; break;
    case R_HAND_L: case R_HAND_R: { S = part == R_HAND_L ? 0 : 1; s = S ? -1.f : 1.f; add(z.chYaw, -34 * s); add(z.hdP, 40); way_[S].offV.p.z -= .60f; way_[S].offV.p.y += .22f; way_[S].offV.w.x += 6; break; }
    case R_CHEST: add(z.chP, -70); add(z.spP, -50); add(z.hipZ, -.14f); add(z.hdP, 60); add(z.shL, 60); add(z.shR, 60); break;
    case R_BELLY: add(z.spP, 110); add(z.chP, 50); add(z.hipZ, -.20f); add(z.hdP, -70); break;
    case R_HIP: add(z.hipX, -.15f * s); add(z.hipYaw, -50 * s); add(z.spR, -44 * s); add(z.hdYaw, 44 * s); break;
    case R_LEG: add(z.hipX, -.12f * s); add(z.hipR, 34 * s); add(z.spR, -48 * s); add(z.f[S].y, .16f); add(z.f[S].pitch, 90); add(z.hdP, 50); break;
    case R_FOOT: add(z.f[S].y, .34f); add(z.f[S].pitch, 190); add(z.f[S].x, -.12f * s); add(z.hipX, -.10f * s); add(z.spP, 50); add(z.hdP, 60); break;
    default: kickT_ = 9; break;
    }
}
static Q fromVec(V3 v) { float a = len(v); return a < 1e-6f ? Q{} : axis(v, a); }
static V3 toVec(Q q) { if (q.w < 0) q = {-q.x, -q.y, -q.z, -q.w}; V3 v{q.x, q.y, q.z}; float l = len(v); return l < 1e-6f ? v * 2.f : v * (2 * std::atan2(l, q.w) / l); }
// 팔 하나의 결. 손은 곧게 가지 않고 앞쪽으로 둥글게 돌아서 가고, 손목은 갑자기 움직이거나 멈출 때 뒤에 남았다가 따라옴
void Engine::flowArm(Limb& l, int s, float dt) {
    Way& y = way_[s]; float *x = (float*)&l, *o = (float*)&y.off, *v = (float*)&y.offV, *pr = (float*)&y.out, *pv = (float*)&y.outV; const int key = armKey_[s];
    if (snap_ || edit_ || y.key < 0) { y = {}; y.key = key; y.out = l; y.at = skin(B_Chest, l.p); return; }
    if (key != y.key) { // 새 목표
        const bool to = key >= 10000, from = y.key >= 10000; Gait q = gait(to ? act_ : A_NONE); y.q = to ? armQ_[s] : from ? .78f : armQ_[s]; y.z = to ? q.z : .84f; y.pull = to ? q.pull : 0; y.key = key; y.t = 0;
        for (int i = 0; i < LIMB_N; i++) { o[i] = pr[i] - x[i]; v[i] = pv[i]; } y.d0 = len(y.off.p); if (y.d0 > .06f) y.offV.p += y.off.p * (.8f * y.pull); }
    y.t += dt; auto ramp = [&](float d) { return .26f + .74f * smooth(0, .16f / y.q, y.t - d / y.q); }; const float W = 9.4f * y.q;
    Ease P = ease(W * ramp(0), y.z, dt), E = ease(W * .92f * ramp(0), 1, dt), H = ease(W * .90f * ramp(.05f), std::min(1.f, y.z + .04f), dt), F = ease(W * 1.12f * ramp(.09f), 1, dt);
    for (int i = 0; i < LIMB_N; i++) { const Ease& e = i < 3 ? P : i < 6 ? E : i < 10 ? H : F; float a = o[i], b = v[i]; o[i] = e.a * a + e.b * b; v[i] = e.c * a + e.d * b; x[i] += o[i]; }
    if (y.d0 > .08f) { float u = sat(len(y.off.p) / y.d0), b = 4 * u * (1 - u) * std::min(.075f, .17f * y.d0); l.p += V3{(s ? -.45f : .45f) * b, 0, b}; }
    for (int i = 0; i < LIMB_N; i++) { pv[i] = (x[i] - pr[i]) / std::max(dt, 1e-4f); pr[i] = x[i]; } y.out.e = l.e; l.e = norm(l.e);
    // 가만히 들고 있을 때도 손끝이 조금씩 살아 있게
    float t = time + s * 11.3f; auto n = [&](float a, float b) { return std::sin(t * a) * .6f + std::sin(t * b + 1.7f) * .4f; }; l.p += V3{n(1.13f, 2.31f), n(.97f, 2.03f), n(1.31f, 1.79f)} * .0022f; l.w += V3{n(1.41f, 2.67f), n(1.07f, 2.21f), n(.89f, 1.93f)} * .020f; for (int i = 1; i < 5; i++) l.c[i] = std::max(0.f, l.c[i] + .022f * std::sin(t * 1.6f + i * .9f));
    // 손목이 뒤에 남는 힘: 손을 손목에 매달린 막대로 봄
    V3 at = skin(B_Chest, l.p), vn = (at - y.at) * (1 / std::max(dt, 1e-4f)); y.at = at; float vl = len(vn); if (vl > 5) vn = vn * (5 / vl); V3 v1 = y.v + (vn - y.v) * (1 - std::exp(-dt * 30)), a = (v1 - y.v) * (1 / std::max(dt, 1e-4f)); y.v = v1;
    V3 f = rot(g[HA[s]], norm(rest[FG[s][2][0]] - rest[HA[s]])); V3 tq = cross(a, f) * (1 / .13f); const float wh = 17; Ease L = ease(wh, .46f, dt); V3 eq = tq * (1 / (wh * wh)); float el = len(eq); if (el > .55f) eq = eq * (.55f / el);
    V3 q0 = y.lag - eq; y.lag = eq + q0 * L.a + y.lagV * L.b; y.lagV = q0 * L.c + y.lagV * L.d; el = len(y.lag); if (el > .6f) y.lag = y.lag * (.6f / el);
}

// ───────── 뼈대 계산 (쉬는 자세 기준 회전 g = 지금 회전 × 쉬는 회전의 역) ─────────
#define FKPOS(b) (pos[parent[b]] + rot(g[parent[b]], rest[b] - rest[parent[b]]))
void Engine::solve(const Ctl& c, float dt) {
    pos[B_Root] = {0, -.030f * (1 - shoe_), 0}; g[B_Root] = {};
    pos[B_Hips] = rest[B_Hips] + pos[B_Root] + V3{c.hipX, c.hipY, c.hipZ}; g[B_Hips] = eul(c.hipP, c.hipYaw, c.hipR);
    auto fk = [&](int b, Q q) { pos[b] = FKPOS(b); g[b] = g[parent[b]] * q; };
    fk(B_Spine, eul(c.spP, c.spYaw, c.spR)); fk(B_Chest, eul(c.chP, c.chYaw, c.chR)); fk(B_Neck, eul(c.nkP, c.nkYaw, c.nkR)); fk(B_Head, eul(c.hdP, c.hdYaw, c.hdR));
    fk(B_Eye_L, eul(eye.y, eye.x, 0)); fk(B_Eye_R, eul(eye.y, eye.x, 0));
    for (int s = 0; s < 2; s++) { solveLeg(c, s); Limb l = reach(c.a[s], c, s); if (dt >= 0) flowArm(l, s, dt); place(l, c, s, dt >= 0 ? way_[s].lag : V3{}); }
    if (propK > .001f) throwProp();
    // 팔을 들면 스웨터 앞판이 같이 따라 올라감 (자세용)
    for (int s = 0; s < 2 && has(B_ChestFollow_L); s++) { int b = s ? B_ChestFollow_R : B_ChestFollow_L; V3 d = norm(rot(g[UA[s]], rest[LA[s]] - rest[UA[s]])); float e = smooth(-.75f, .7f, d.y); pos[b] = FKPOS(b) + rot(g[B_Chest], V3{0, .009f * e, 0}); g[b] = g[B_Chest] * eul(-6 * e, 0, 0); }
}

// 튕기는 조각의 자리: 오른손바닥 위, 또는 손을 떠나 공중에
void Engine::throwProp() {
    int h = HA[1]; V3 f0 = norm(rest[B_Middle1_R] - rest[h]), n0 = cross(f0, norm(rest[B_Index1_R] - rest[B_Little1_R])) * -1.f, p = skin(h, mix(rest[h], rest[B_Middle1_R], .92f) + n0 * .034f); p.y += .040f * propK;
    if (propU < 0) propFrom = p; pos[B_Prop] = propU < 0 ? p : mix(propFrom, p, propU) + V3{0, propH * 4 * propU * (1 - propU), 0}; g[B_Prop] = axis({0, 1, 0}, propSpin * .35f * D2R) * axis({.86f, .1f, .5f}, propU < 0 ? .25f : propSpin * D2R);
}

void Engine::solveLeg(const Ctl& c, int s) {
    const Foot& f = c.f[s]; int u = UL[s], l = LL[s], ft = FT[s], to = TO[s];
    pos[u] = FKPOS(u); Q yaw = eul(0, f.yaw, 0), fq = yaw * eul(f.pitch, 0, 0);
    V3 ball = V3{rest[to].x, .012f, rest[to].z + .01f}; V3 ank = rest[ft] - ball; // 발끝을 축으로 뒤꿈치를 듦
    V3 base = V3{rest[ft].x + f.x, 0, rest[ft].z + f.z} + pos[B_Root]; V3 T = base + rot(yaw, ball - V3{rest[ft].x, 0, rest[ft].z}) + rot(fq, ank) + V3{0, f.y, 0};
    V3 u0 = rest[l] - rest[u], l0 = rest[ft] - rest[l]; float U = len(u0), L = len(l0); V3 h0 = norm(cross(l0, V3{0, 0, -1}));
    V3 D = T - pos[u]; float d = clamp(len(D), .1f, (U + L) * .9995f); V3 dn = norm(D); V3 pole = rot(slerp(yaw, g[B_Hips], .5f), V3{s ? -.24f : .24f, 0, 1}); pole = norm(pole - dn * dot(pole, dn)); if (std::fabs(f.knee) > .01f) pole = rot(axis(dn, f.knee * D2R), pole);
    float ca = clamp((U * U + d * d - L * L) / (2 * U * d), -1, 1); V3 E = pos[u] + dn * (U * ca) + pole * (U * std::sqrt(1 - ca * ca)); V3 A = pos[u] + dn * d;
    V3 h1 = norm(cross(dn, -pole)); g[u] = frame(u0, h0, E - pos[u], h1); pos[l] = E; g[l] = frame(l0, h0, A - E, h1); pos[ft] = A; g[ft] = fq;
    pos[to] = FKPOS(to); g[to] = yaw * eul(f.pitch * smooth(.004f, .04f, f.y), 0, 0);   // 땅에 있으면 발가락은 바닥에 붙임
}

// 팔을 높이 들면 어깨도 따라 올라가고, 앞으로 뻗으면 조금 앞으로 나옴
void Engine::shoulder(const Ctl& c, int s, V3 t) {
    float k = s ? -1.f : 1.f; int sh = SH[s]; float lift = smooth(-.12f, .30f, t.y - pos[B_Chest].y - .12f), fwd = smooth(.20f, .46f, rot(conj(g[B_Chest]), t - pos[B_Chest]).z);
    pos[sh] = FKPOS(sh); g[sh] = g[B_Chest] * axis({0, 1, 0}, -k * 7 * fwd * D2R) * axis({0, 0, 1}, k * ((s ? c.shR : c.shL) + 15 * lift) * D2R); pos[UA[s]] = FKPOS(UA[s]);
}
// 적어 둔 팔 모양을 지금 몸통에서 풀기
Limb Engine::reach(const Arm& a, const Ctl& c, int s) {
    float k = s ? -1.f : 1.f; int u = UA[s], l = LA[s], h = HA[s]; V3 u0 = rest[l] - rest[u], l0 = rest[h] - rest[l], h0 = norm(cross(l0, V3{0, 0, 1})), la = norm(l0), E, A; float U = len(u0), L = len(l0), wh = sat(a.fHead); Q lo;
    if (a.w < .5f) { shoulder(c, s, pos[B_Chest] - V3{0, 1, 0}); Q fu = g[SH[s]] * axis({1, 0, 0}, -a.up * D2R) * axis({0, 0, 1}, k * a.out * D2R); lo = fu * axis(h0, a.el * D2R); E = pos[u] + rot(fu, u0); A = E + rot(lo, l0); }
    else { // 손 목표를 가슴/머리/골반 기준에서 세계로
        V3 p{a.x, a.y, a.z}; float wp = sat(a.fHips), wc = std::max(0.f, 1 - wh - wp); p += sh_->chest * wc + sh_->headTo * wh; V3 T = (skin(B_Chest, p) * wc + skin(B_Head, p) * wh + skin(B_Hips, p) * wp) * (1 / std::max(.001f, wc + wh + wp)); shoulder(c, s, T);
        V3 D = T - pos[u]; float d = clamp(len(D), .06f, (U + L) * .998f); V3 dn = norm(D), pole = rot(g[B_Chest], norm(V3{a.px, a.py, a.pz})); pole = norm(pole - dn * dot(pole, dn));
        float ca = clamp((U * U + d * d - L * L) / (2 * U * d), -1, 1); E = pos[u] + dn * (U * ca) + pole * (U * std::sqrt(1 - ca * ca)); A = pos[u] + dn * d; lo = frame(l0, h0, A - E, norm(cross(dn, -pole))); }
    Q hq = lo * axis(la, a.twist * k * D2R) * axis({0, 0, 1}, -k * a.flex * D2R) * axis({1, 0, 0}, -a.dev * D2R);
    if (a.ow > .001f) { // 손가락·손바닥 방향으로 손목을 돌림
        V3 f0 = norm(rest[FG[s][2][0]] - rest[h]), p0 = cross(f0, norm(rest[FG[s][1][0]] - rest[FG[s][4][0]])) * k; Q fr = slerp(g[B_Chest], g[B_Head], wh);
        V3 f1 = norm(rot(fr, V3{a.fx, a.fy, a.fz})), p1 = norm(rot(fr, V3{a.nx, a.ny, a.nz})); p1 = norm(p1 - f1 * dot(p1, f1)); Q t = frame(f0, p0, f1, p1) * axis(f0, a.twist * k * D2R) * axis({0, 0, 1}, -k * a.flex * D2R) * axis({1, 0, 0}, -a.dev * D2R); hq = slerp(hq, t, a.ow); }
    Limb r{}; Q ci = conj(g[B_Chest]), rel = conj(lo) * hq; if (rel.w < 0) rel = {-rel.x, -rel.y, -rel.z, -rel.w}; r.tw = clamp(2 * std::atan2(dot({rel.x, rel.y, rel.z}, la), rel.w), -2.6f, 2.6f); r.w = toVec(conj(axis(la, r.tw)) * rel);   // 비틀림은 팔뚝과 나눔
    V3 n = norm(A - pos[u]), e = E - pos[u]; e = e - n * dot(e, n); r.p = rest[B_Chest] + rot(ci, A - pos[B_Chest]); r.e = rot(ci, norm(e)); for (int i = 0; i < 5; i++) r.c[i] = a.c[i]; r.spread = a.spread; return r;
}
// 풀어낸 팔을 뼈에 얹기
void Engine::place(const Limb& a, const Ctl& c, int s, V3 lag) {
    int u = UA[s], l = LA[s], h = HA[s]; V3 u0 = rest[l] - rest[u], l0 = rest[h] - rest[l], h0 = norm(cross(l0, V3{0, 0, 1})), la = norm(l0); float U = len(u0), L = len(l0); V3 T = skin(B_Chest, a.p); shoulder(c, s, T);
    V3 D = T - pos[u]; float d = clamp(len(D), .06f, (U + L) * .998f); V3 dn = norm(D), pole = rot(g[B_Chest], a.e); pole = norm(pole - dn * dot(pole, dn)); float ca = clamp((U * U + d * d - L * L) / (2 * U * d), -1, 1);
    V3 E = pos[u] + dn * (U * ca) + pole * (U * std::sqrt(1 - ca * ca)), A = pos[u] + dn * d, h1 = norm(cross(dn, -pole)); g[u] = frame(u0, h0, E - pos[u], h1); pos[l] = FKPOS(l); Q lo = frame(l0, h0, A - E, h1); float tw = clamp(a.tw, -2.6f, 2.6f);
    g[l] = lo * axis(la, tw * .68f); pos[h] = FKPOS(h); g[h] = fromVec(lag) * lo * axis(la, tw) * fromVec(a.w); fingers(a.c, a.spread, s);
}
void Engine::fingers(const float* c, float spread, int s) {
    static const float MX[5][3] = {{26, 38, 46}, {66, 88, 58}, {70, 92, 60}, {72, 92, 60}, {72, 90, 58}}; const float k = s ? -1.f : 1.f;
    V3 lat = norm(rest[FG[s][1][0]] - rest[FG[s][4][0]]); for (int f = 0; f < 5; f++) {
        V3 ax = lat * -k; if (f == 0) { V3 t = rest[FG[s][0][2]] - rest[FG[s][0][0]]; ax = norm(cross(t, V3{-k, 0, -.35f})); }
        for (int j = 0; j < 3; j++) { int b = FG[s][f][j]; pos[b] = FKPOS(b); Q q = axis(ax, MX[f][j] * c[f] * D2R); if (j == 0) q = axis({1, 0, 0}, (f == 0 ? -10.f : (2.4f - f) * -7.f) * spread * D2R) * q; g[b] = g[parent[b]] * q; } }
}

// ───────── 머리카락·치마·재킷 흔들림 ─────────
// 가슴 앞으로 늘어진 머리카락이 스웨터 속으로 파고들지 않게, 스웨터 앞면의 높낮이와 머리카락이 닿을 점들을 미리 재 둠
static constexpr float FX = -.16f, FY = 1.26f, FS = .008f;
float Engine::front(float x, float y) const {
    float u = clamp((x - FX) / FS, 0, FN - 1.01f), v = clamp((y - FY) / FS, 0, FN - 1.01f); int i = (int)u, j = (int)v; u -= i; v -= j;
    return (front_[j][i] * (1 - u) + front_[j][i + 1] * u) * (1 - v) + (front_[j + 1][i] * (1 - u) + front_[j + 1][i + 1] * u) * v;
}
void Engine::bodyFront() {
    for (auto& r : front_) for (float& v : r) v = -.03f;
    auto P = [](const Mesh& m, int i) { V3 v; memcpy(&v, &m.vb[(size_t)i * 32], 12); return v; };
    for (auto& m : mesh) if (m.name == "Sweater" || m.name == "Top") for (size_t k = 0; k + 2 < m.ib.size(); k += 3) {
        V3 a = P(m, m.ib[k]), b = P(m, m.ib[k + 1]) - a, c = P(m, m.ib[k + 2]) - a; float d = b.x * c.y - c.x * b.y; if (std::fabs(d) < 1e-9f) continue;
        auto lo = [](float p, float q, float r) { return std::min(p, std::min(q, r)); }; auto hi = [](float p, float q, float r) { return std::max(p, std::max(q, r)); };
        int i0 = std::max(0, (int)((a.x + lo(0, b.x, c.x) - FX) / FS)), i1 = std::min(FN - 1, (int)((a.x + hi(0, b.x, c.x) - FX) / FS) + 1), j0 = std::max(0, (int)((a.y + lo(0, b.y, c.y) - FY) / FS)), j1 = std::min(FN - 1, (int)((a.y + hi(0, b.y, c.y) - FY) / FS) + 1);
        for (int j = j0; j <= j1; j++) for (int i = i0; i <= i1; i++) { float x = FX + FS * i - a.x, y = FY + FS * j - a.y, u = (x * c.y - c.x * y) / d, v = (b.x * y - x * b.y) / d; if (u >= 0 && v >= 0 && u + v <= 1) front_[j][i] = std::max(front_[j][i], a.z + u * b.z + v * c.z); } }
    for (auto& s : sp) if (s.kind == 1) for (auto& m : mesh) if (m.name == "Hair_1") for (int i = 0; i < m.nv; i++) {
        const uint8_t* q = &m.vb[(size_t)i * 32]; int w = 0; for (int k = 0; k < 4; k++) if (q[24 + k] == s.b) w += q[28 + k]; if (w < 110) continue;
        V3 p = P(m, i); if (len(p - rest[s.b]) > .018f) s.touch.push_back({p, p.y < 1.48f ? .006f : std::min(.0025f, p.z - front(p.x, p.y))}); } // 팔을 들면 스웨터가 조금 부풀어서 6mm 띄움
}

void Engine::springs(float dt, V3 acc) {
    int n_ = std::max(1, (int)std::ceil(dt * 60 - .01f)); float h = dt / n_; if (h <= 0) h = 1e-4f;
    V3 fwd = rot(g[B_Chest], {0, 0, 1}); Q yaw = axis({0, 1, 0}, std::atan2(fwd.x, fwd.z)); // 똑바로 섰을 때의 방향
    Q cInv = conj(g[B_Chest]), hInv = conj(g[B_Hips]), sInv = conj(g[B_Spine]), dInv = conj(g[B_Head]);
    auto in = [&](V3 p, int b, Q inv) { return rot(inv, p - pos[b]) + rest[b]; }; auto back = [&](V3 q, int b) { return pos[b] + rot(g[b], q - rest[b]); };
    V3 flick = rot(g[B_Chest], V3{-26, 9, -30}) * cur.flick;
    float seated = 0; { V3 dn = rot(g[B_Hips], {0, -1, 0}); for (int i = 0; i < 2; i++) seated = std::max(seated, smooth(.80f, .35f, dot(norm(pos[LL[i]] - pos[UL[i]]), dn))); }
    for (int it = 0; it < n_; it++) for (auto& s : sp) {
        V3 P = FKPOS(s.b); Q pq = g[s.par]; V3 a = norm(rot(pq, s.d0)), w = norm(rot(yaw, s.d0)); if (s.kind == 2) { a = norm(rot(pq * eul(-18 * cur.ahoge, 0, 0), s.d0)); w = a; }
        if (s.kind == 3 && seated > 0) { // 앉거나 쪼그리면 앞자락이 허벅지 쪽으로 내려가 얹힘
            bool top = s.par == B_Hips; V3 q = rest[top ? s.b : s.par] + s.d0 - rest[B_Hips]; Q th = slerp(g[UL[1]], g[UL[0]], smooth(-.05f, .05f, q.x)), use = slerp(g[B_Hips], th, top ? .50f : .97f); V3 d = norm(V3{s.d0.x * .7f, -s.L, -.008f});
            float k = smooth(-.03f, .075f, q.z) * seated; a = norm(mix(a, rot(use, d), k)); w = mix(w, a, k); pq = slerp(pq, use, k); }
        V3 dir = norm(mix(a, w, s.hang)), T = P + dir * s.L; if (!s.init) { s.tail = T; s.vel = {}; s.init = true; }
        V3 old = s.tail; s.vel += ((T - s.tail) * s.k - s.vel * s.c - acc * (s.kind == 3 && film_ ? 0 : .85f) + (s.right ? flick : V3{}) + V3{s.tail.x * spinW * spinW - s.tail.z * spinA, 0, s.tail.z * spinW * spinW + s.tail.x * spinA} * (s.kind == 3 ? .10f : s.kind == 0 || s.kind == 1 ? .062f : .10f)) * h; s.tail += s.vel * h;
        V3 t = norm(s.tail - P); float cosA = dot(t, dir), lim = std::cos(s.maxA * D2R); if (cosA < lim) { V3 o = t - dir * cosA; float ol = len(o); if (ol > 1e-5f) t = dir * lim + o * (std::sin(s.maxA * D2R) / ol); }
        s.tail = P + t * s.L; V3 rt = rest[s.b] + s.d0; // 쉬는 자세에서의 끝
        if (s.kind == 0) { V3 q = rot(cInv, s.tail - pos[B_Chest]) + rest[B_Chest]; float lim_ = rt.z + .012f + .10f * smooth(1.52f, 1.62f, q.y); if (q.z > lim_) { q.z = lim_; s.tail = pos[B_Chest] + rot(g[B_Chest], q - rest[B_Chest]); } }
        if (s.kind == 1) {
            V3 q = rot(cInv, s.tail - pos[B_Chest]) + rest[B_Chest]; float lim_ = rt.z - .012f; if (q.y < 1.50f && q.z < lim_) { q.z = lim_; s.tail = pos[B_Chest] + rot(g[B_Chest], q - rest[B_Chest]); }
            for (int r = 0; r < 2; r++) { // 이 가닥의 점들 가운데 가장 깊이 파고든 만큼 앞으로 밀어냄
                Q u = cInv * fromTo(rot(pq, s.d0), s.tail - P) * pq; V3 o = rot(cInv, P - pos[B_Chest]) + rest[B_Chest]; float push = 0;
                for (auto& t : s.touch) { V3 d = t.p - rest[s.b], p = o + rot(u, d); float in = front(p.x, p.y) + t.gap - p.z; if (in > 0 && in < .09f) push = std::max(push, in * s.L / len(d)); }
                if (push < 1e-4f) break; s.tail += rot(g[B_Chest], {0, 0, push}); s.tail = P + norm(s.tail - P) * s.L; } }
        if (s.kind == 3) {
            V3 q = rot(hInv, s.tail - pos[B_Hips]) + rest[B_Hips]; float r = std::hypot(q.x, q.z), r0 = std::hypot(rt.x, rt.z) * .93f; if (r < r0 && r > 1e-4f) { q.x *= r0 / r; q.z *= r0 / r; s.tail = pos[B_Hips] + rot(g[B_Hips], q - rest[B_Hips]); }
            for (int i = 0; i < 2; i++) { V3 A = pos[UL[i]], B = pos[LL[i]], ab = B - A; float tt = sat(dot(s.tail - A, ab) / dot(ab, ab)); V3 c0 = A + ab * tt; float R = mix(.100f, .070f, tt); V3 dd = s.tail - c0; float dl = len(dd); if (dl < R) s.tail = c0 + dd * (R / std::max(dl, 1e-4f)); } }
        if (s.kind == 4) { V3 q = rot(sInv, s.tail - pos[B_Spine]) + rest[B_Spine]; float r = std::hypot(q.x, q.z), r0 = std::hypot(rt.x, rt.z) * .95f; if (r < r0 && r > 1e-4f) { q.x *= r0 / r; q.z *= r0 / r; s.tail = pos[B_Spine] + rot(g[B_Spine], q - rest[B_Spine]); } }
        if (s.kind == 6) { V3 q = in(s.tail, B_Head, dInv); if (q.z < rt.z - .002f) { q.z = rt.z - .002f; s.tail = back(q, B_Head); } }      // 앞머리: 이마 속으로 안 들어가게
        if (s.kind == 8) { V3 q = in(s.tail, B_Head, dInv); float lx = rt.x - .003f; if (q.x < lx) { q.x = lx; s.tail = back(q, B_Head); } }      // 머리핀 리본: 머리카락 바깥에
        if (s.kind == 9) { V3 q = in(s.tail, B_Spine, sInv); if (q.z < rt.z - .001f) { q.z = rt.z - .001f; s.tail = back(q, B_Spine); } }        // 허리띠 끝: 배 바깥에
        if (s.kind == 7) { // 허리에서 늘어진 리본: 다리와 의자를 비켜 가고 바닥에 닿으면 누움
            V3 q = in(s.tail, B_Hips, hInv); float r = std::hypot(q.x, q.z), r0 = std::hypot(rt.x, rt.z) * .86f * (1 - seated); if (r < r0 && r > 1e-4f) { q.x *= r0 / r; q.z *= r0 / r; s.tail = back(q, B_Hips); }
            for (int i = 0; i < 2; i++) for (int j = 0; j < 2; j++) { V3 A = pos[j ? LL[i] : UL[i]], B = pos[j ? FT[i] : LL[i]], ab = B - A; float tt = sat(dot(s.tail - A, ab) / dot(ab, ab)); V3 c0 = A + ab * tt; float R = j ? mix(.062f, .045f, tt) : mix(.096f, .066f, tt); V3 dd = s.tail - c0; float dl = len(dd); if (dl < R) s.tail = c0 + dd * (R / std::max(dl, 1e-4f)); }
            if (seatK > .5f && s.tail.y < .455f) { float x = s.tail.x, z = s.tail.z + .075f, rr = std::hypot(x, z); if (rr < .204f) { if (s.tail.y > .43f && rr < .19f) s.tail.y = .455f; else { float e = .204f / std::max(rr, 1e-3f); s.tail.x = x * e; s.tail.z = z * e - .075f; } } }
            if (s.tail.y < .008f) s.tail.y = .008f; }
        s.tail = P + norm(s.tail - P) * s.L; s.vel = (s.tail - old) * (1 / h); float vl = len(s.vel); if (vl > 6) s.vel = s.vel * (6 / vl);
        pos[s.b] = P; g[s.b] = fromTo(rot(pq, s.d0), s.tail - P) * pq;
    }
}

// ───────── 어디를 만졌는지 ─────────
int Engine::hit(float x, float y, float slack) {
    if (slack > 0) { int r = hit(x, y, 0); if (r != R_NONE) return r; } // 정확히 맞은 곳이 먼저
    V3 o, d; ray(x, y, o, d); float best = 1e9f, more = slack / ppm_; int r = R_NONE; if (hidden_) return r;
    auto sph = [&](V3 c, float R, int id) { R += more; V3 m = o - c; float b = dot(m, d), q = b * b - dot(m, m) + R * R; if (q < 0) return; float t = -b - std::sqrt(q); if (t < best) { best = t; r = id; } };
    auto cap = [&](V3 a, V3 b, float ra, float rb, int id) { for (int i = 0; i <= 5; i++) sph(mix(a, b, i / 5.f), mix(ra, rb, i / 5.f), id); };
    const Shape& S = *sh_; sph(skin(B_Head, S.pin), S.pinR, R_PIN); sph(skin(B_Head, S.crown), S.crownR, R_HEAD); sph(skin(B_Head, S.cheek), .038f, R_CHEEK_L); sph(skin(B_Head, {-S.cheek.x, S.cheek.y, S.cheek.z}), .038f, R_CHEEK_R);
    sph(skin(B_Head, S.nose), .020f, R_NOSE); sph(skin(B_Head, S.brain), S.brainR, R_HEAD);
    for (int s = 0; s < 2; s++) { cap(pos[HA[s]], skin(HA[s], rest[FG[s][2][2]]), .045f, .045f, s ? R_HAND_R : R_HAND_L); cap(pos[UA[s]], pos[LA[s]], .050f, .060f, R_ARM); cap(pos[LA[s]], pos[HA[s]], .070f, .050f, R_ARM); sph(pos[UA[s]], .062f, R_SHOULDER);
        cap(pos[UL[s]] + V3{0, -.06f, 0}, pos[LL[s]], .080f, .056f, R_LEG); cap(pos[LL[s]], pos[FT[s]], .054f, .040f, R_LEG); cap(pos[FT[s]] + V3{0, -.03f, -.03f}, pos[TO[s]] + V3{0, 0, .05f}, .055f, .045f, R_FOOT); }
    sph(skin(B_Chest, {0, 1.385f, .035f}), .125f, R_CHEST); sph(skin(B_Spine, {0, 1.225f, .0f}), .098f, R_BELLY); sph(skin(B_Hips, {0, 1.060f, -.01f}), .175f, R_HIP); sph(skin(B_Hips, {0, .960f, -.01f}), .185f, R_HIP);
    if (r == R_NONE) { if (who_ == GEM) { sph(skin(B_Head, {0, 1.560f, -.05f}), .15f, R_HAIR); sph(skin(B_Spine, {0, 1.20f, -.10f}), .19f, R_ARM); } else { sph(skin(B_Chest, {0, 1.45f, -.13f}), .17f, R_HAIR); sph(skin(B_Spine, {0, 1.25f, -.14f}), .17f, R_HAIR); } }
    return r;
}
