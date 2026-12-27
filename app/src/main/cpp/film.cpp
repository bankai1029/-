// Gemini 를 열 때의 짧은 장면. 가까이 와서 주먹을 내밀고, 손가락을 하나씩 펴서 화면을 밀면,
// 보는 사람이 육각 터널 속으로 떨어지고, 번쩍하면서 연 앱이 나타난다.
#include "arms.h"
#include <GLES3/gl3.h>

// 0 다가옴 → 주먹 → 손 펴기 → 밀기 → 떨어짐 → (앱이 뜰 때까지 계속 떨어짐) → reveal() 로 번쩍
static constexpr float T_FIST = .52f, T_OPEN = .70f, T_PUSH = 1.00f, T_FALL = 1.13f, T_FLASH = .12f, T_CLEAR = .60f;
static float sm(float a, float b, float x) { x = sat((x - a) / (b - a)); return x * x * x * (x * (6 * x - 15) + 10); }

// ───────── 카메라 ─────────
struct Ref { float x, y; };
static Ref project(const Engine::Cam& k, V3 p) { V3 q = p - k.c; float z = std::max(.02f, dot(q, k.w)); return {k.x + k.f * dot(q, k.u) / z, k.y + k.f * dot(q, k.v) / z}; }
// g 를 거리 d 에서 봄. az 옆으로 돈 각도, el 밑에서 올려다보는 각도, roll 화면이 시계 반대로 기우는 각도
static Engine::Cam orbit(V3 g, float d, float az, float el, float roll, float f, float x, float y) {
    az *= D2R; el *= D2R; roll *= -D2R; V3 dir{std::sin(az) * std::cos(el), -std::sin(el), std::cos(az) * std::cos(el)}; Engine::Cam k; k.c = g + dir * d; k.w = -dir; V3 r = norm(cross(k.w, V3{0, 1, 0})), q = cross(r, k.w);
    k.u = r * std::cos(roll) + q * std::sin(roll); k.v = q * std::cos(roll) - r * std::sin(roll); k.f = f; k.x = x; k.y = y; return k;
}
Engine::Cam Engine::shot(float t) const {
    const bool land = W > H; const float S = (float)std::min(W, H); V3 face = view(skin(B_Head, sh_->face)), body = view(pos[B_Spine]);
    float rise = sm(.16f, .58f, t), fall = std::max(0.f, t - T_FALL), q = fall < 1.25f ? 3.05f * (1 - std::pow(1 - fall / 1.25f, 1.75f)) : 3.05f + .55f * (1 - std::exp(-(fall - 1.25f) * 1.2f)); q *= smooth(0, .10f, fall);
    V3 g = face + V3{0, -.17f * (1 - rise), 0}; g = mix(g, V3{body.x, body.y - .04f, body.z}, sm(.05f, .75f, fall)); g.y += .020f * std::exp(-fall * 6) * std::sin(fall * 40) * (fall > 0);    // 화면이 밀릴 때 덜컹
    float d = mix(mix(.82f, .70f, sm(.40f, .95f, t)), .60f, sm(T_PUSH - .06f, T_PUSH + .12f, t)) * std::exp(q), el = mix(3.f, 8.f, sm(.3f, 1.0f, t)) + 3 * sm(0, .8f, fall), az = mix(-9.f, 7.f, sm(.1f, 1.05f, t)) - 5 * sm(0, .9f, fall), roll = -3 * sm(.1f, .5f, t) * (1 - sm(.55f, 1.0f, t)) + 33 * sm(0, .62f, fall) + 26 * std::max(0.f, fall - .45f);
    float px = mix(land ? .650f : .635f, .5f, sm(.02f, .55f, fall)), py = mix(land ? .605f : .620f, .5f, sm(.02f, .55f, fall)); Cam k = orbit(g, d, az, el, roll, mix(land ? 1.30f : 1.46f, 1.12f, sm(0, .55f, fall)) * S, px * W, py * H);
    float e = sm(.02f, .47f, t); if (e >= 1) return k;
    // 서 있던 자리에서 이어서 다가옴: 얼굴이 화면에서 지나가는 길을 직접 정하고, 거리와 화각은 비율로 옮김
    Cam s; s.c = {0, baseY_, baseD_}; s.u = {1, 0, 0}; s.v = {0, 1, 0}; s.w = {0, 0, -1}; s.f = bp_ * baseD_; s.x = bx_; s.y = by_ + baseY_ * bp_;
    Ref a = project(s, face), b = project(k, face); V3 da = s.c - face, db = k.c - face; float la = len(da), lb = len(db), l = std::exp(mix(std::log(la), std::log(lb), e)); Cam o; o.c = face + norm(mix(da * (1 / la), db * (1 / lb), e)) * l;
    o.w = norm(mix(s.w, k.w, e)); o.u = norm(mix(s.u, k.u, e) - o.w * dot(mix(s.u, k.u, e), o.w)); o.v = cross(o.u, o.w); o.f = std::exp(mix(std::log(s.f), std::log(k.f), e)); o.x = o.y = 0; Ref r = project(o, face); o.x = mix(a.x, b.x, e) - r.x; o.y = mix(a.y, b.y, e) - r.y + .05f * H * 4 * e * (1 - e); return o;
}
void Engine::filmMatrix(float* m) const {
    const Cam& k = cam_; float dist = len(k.c - view(pos[B_Spine])), n = clamp(dist * .10f, .035f, .8f), fr = dist + 4; float c = std::cos((yaw_ + spin_) * D2R), s = std::sin((yaw_ + spin_) * D2R);
    auto row = [&](int r, V3 a, float a0) { m[r] = a.x * c - a.z * s; m[4 + r] = a.y; m[8 + r] = a.x * s + a.z * c; m[12 + r] = a0 - dot(a, k.c); };
    row(0, k.u * (2 * k.f / W) + k.w * (2 * k.x / W - 1), 0); row(1, k.v * (2 * k.f / H) + k.w * (2 * k.y / H - 1), 0); row(2, k.w * ((fr + n) / (fr - n)), -2 * fr * n / (fr - n)); row(3, k.w, 0);
}

// ───────── 연기 ─────────
void Engine::filmAct(Ctl& c, float t) {
    const int LF = 0, RT = 1; const Cam& k = cam_; float fall = std::max(0.f, t - T_FALL), fl = sm(0, .45f, fall), push = sm(T_PUSH, T_PUSH + .12f, t), turn = sm(T_OPEN - .13f, T_OPEN + .05f, t); const bool land = W > H; float* m = c.m;
    // 카메라에서 본 자리와 방향을 가슴 기준으로 바꿈
    Q ci = conj(g[B_Chest]); auto at = [&](float x, float y, float z) { return rest[B_Chest] + rot(ci, unview(k.c + k.u * x + k.v * y + k.w * z) - pos[B_Chest]) - sh_->chest; }; auto dir = [&](V3 v) { v = rot(ci, unview(k.u * v.x + k.v * v.y + k.w * v.z)); v.x = -v.x; return v; };
    auto set = [&](int s, const Arm& a, int part, float q) { c.a[s] = a; armKey_[s] = 10000 + actN_ * 4 + part; armQ_[s] = q; };
    Fingers f{mix(.72f, .20f, sm(T_OPEN + .06f, T_OPEN + .22f, t)), mix(.96f, .03f, sm(T_OPEN, T_OPEN + .16f, t)), mix(.98f, .03f, sm(T_OPEN + .06f, T_OPEN + .21f, t)), mix(.99f, .05f, sm(T_OPEN + .11f, T_OPEN + .26f, t)), mix(.99f, .07f, sm(T_OPEN + .15f, T_OPEN + .30f, t))};
    if (t < .20f) { Arm a = ori(ik(RT, .275f, 1.020f, -.020f, CHEST, {1, -.2f, -.9f}, 0, 0, 0, FIST), RT, {.10f, -1, .10f}, {-1, 0, -.1f}); set(RT, a, 0, 1.5f); }     // 뒤로 살짝 당겼다가
    else { // 주먹을 화면 앞으로 → 손바닥을 보이며 폄 → 화면을 밀침 → 떨어지는 사람 쪽으로 계속 뻗고 있음
        float hx = land ? -.155f : -.086f, hy = land ? -.060f : -.112f; V3 p = mix(at(hx, hy + .012f * turn, .285f), at(hx + .020f, hy + .010f, .185f), push); if (fall > 0) p = mix(p, at(-.03f, .02f, 0), sat(fall / .12f)); p.x = -p.x;
        Arm a = ik(RT, p.x, p.y, p.z, CHEST, {1, -.75f, -.15f}, 0, 0, 0, f); V3 F = dir(mix(V3{.10f, -.34f, -.94f}, V3{-.10f - .10f * push, 1, .20f - .10f * fl}, turn)), N = dir(mix(V3{.10f, -.94f, .34f}, V3{.06f, .10f, -1}, turn)); a = ori(a, RT, F, N); a.spread = .95f * sm(T_OPEN + .08f, T_OPEN + .32f, t) + .30f * push * (1 - fl); set(RT, a, 1, 1.9f); }
    { Arm a = hang(LF, mix(7.f, 30.f, fl), mix(2.f, 12.f, fl), mix(16.f, 34.f, fl), SOFT); set(LF, a, 0, .9f); }
    float in = sm(0, .34f, t), hit = t < T_PUSH ? 0 : std::exp(-(t - T_PUSH) * 5) * sm(T_PUSH, T_PUSH + .08f, t); // 밀치는 순간의 힘
    c.hipYaw += 11 * in; c.spYaw += 4 * in; c.chYaw += (10 + 6 * push) * in; c.nkYaw -= 9 * in; c.hdYaw -= (14 + 4 * push) * in; c.hipP += (3 + 3 * push) * in * (1 - .7f * fl); c.spP += (1 + 2 * push) * in * (1 - .6f * fl); c.chP += (4 + 6 * push) * in * (1 - .7f * fl); { float tot = (8 + 11 * push) * in * (1 - .65f * fl); c.nkP -= .42f * tot; c.hdP += -.58f * tot + (5 + 2 * fl) * in; } c.hdR += (5 + 4 * push) * in - 3 * fl; c.nkR += 2 * in; c.hipX += .020f * in; c.hipR += 3 * in; c.spR -= 4 * in; c.shR += 5 * push; c.hipZ += .020f * push; c.hipY += .010f * hit;
    c.f[0].y += .070f * fl; c.f[0].z -= .110f * fl; c.f[0].pitch += 46 * fl; c.f[1].y += .015f * fl; c.f[1].z += .040f * fl; c.f[1].pitch += 34 * fl; c.f[0].x += .010f * fl; c.hipY += (.012f * std::sin(time * 2.1f)) * fl; c.spR += 1.5f * std::sin(time * 1.7f) * fl;    // 떠 있는 자세
    m[MF_SMIRK] += .95f * sm(.35f, .70f, t); m[MF_SMILE] = 0; c.lid += .10f * sm(.4f, .7f, t); c.gazeW = 1; c.headFollow = .35f;
}
// 밀치는 순간 머리카락과 옷이 뒤로 확 날리고, 떨어지는 동안에는 위로 떠오름
V3 Engine::filmWind() const {
    if (film_ != 1) return {}; float t = actT, hit = t < T_PUSH ? 0 : std::exp(-(t - T_PUSH) * 7), fl = sm(0, .5f, t - T_FALL); V3 w{std::sin(time * 9) * 2.f * fl, 7.5f * fl + 5 * hit, -34 * hit - 4 * fl}; return w;
}
void Engine::reveal() { if (film_ == 1) { film_ = 2; filmT = 0; } }
float Engine::covered() const { return film_ == 0 ? 0 : film_ == 1 ? smooth(.08f, .34f, actT) : filmT < T_FLASH ? 1 : 1 - smooth(T_FLASH + .02f, T_CLEAR, filmT); }
void Engine::filmStep(float dt) {
    if (film_ == 1) { if (act_ != A_FALL) { film_ = 0; return; } filmZ = 0; float f = actT - T_FALL - .10f; if (f > 0) filmZ = .30f + 5.6f * f + 1.2f * f * f / (1 + f); filmEnd = 0; return; }
    if (film_ == 2) { float a = filmT; filmT += dt; float f = actT - T_FALL - .10f; if (filmT < T_FLASH) filmZ = .30f + 5.6f * f + 1.2f * f * f / (1 + f); if (a < T_FLASH && filmT >= T_FLASH) { act_ = A_NONE; filmEnd = 1; snap_ = true; for (auto& s : sp) s.init = false; } if (filmT >= T_CLEAR) film_ = 0; }
}

// ───────── 그리기 ─────────
static const char* FVS = R"(#version 300 es
precision highp float; out vec2 vP; void main() { vP = vec2(gl_VertexID & 1, gl_VertexID >> 1); gl_Position = vec4(vP * 2. - 1., 0., 1.); }
)";
static const char* FFS = R"(#version 300 es
precision highp float;
uniform vec4 uS;      // 화면 폭, 높이, 짧은 쪽, 시간
uniform vec4 uC;      // 터널 가운데 x, y (px), 기울기, 밝기
uniform float uZ, uA; uniform int uK; in vec2 vP; out vec4 o;
float h2(vec2 p) { p = fract(p * vec2(.1031, .1137)); p += dot(p, p.yx + 33.33); return fract((p.x + p.y) * p.x * 7.13); }
float vn(vec2 p) { vec2 i = floor(p), f = p - i; f = f * f * (3. - 2. * f); return mix(mix(h2(i), h2(i + vec2(1, 0)), f.x), mix(h2(i + vec2(0, 1)), h2(i + vec2(1, 1)), f.x), f.y); }
// 고르지 않은 육각형. 테두리에서 1, 안쪽이면 1보다 작음. y 는 몇 번째 변인지
vec2 hexa(vec2 p, float a) {
  float c = cos(a), s = sin(a); p = vec2(c * p.x + s * p.y, c * p.y - s * p.x); vec2 r = vec2(0.); float d;
  d = dot(p, vec2(.990, .139)) / .80; if (d > r.x) r = vec2(d, 0.); d = dot(p, vec2(.454, .891)) / 1.06; if (d > r.x) r = vec2(d, 1.); d = dot(p, vec2(-.588, .809)) / .92; if (d > r.x) r = vec2(d, 2.);
  d = dot(p, vec2(-.996, -.087)) / .84; if (d > r.x) r = vec2(d, 3.); d = dot(p, vec2(-.423, -.906)) / 1.08; if (d > r.x) r = vec2(d, 4.); d = dot(p, vec2(.545, -.839)) / .94; if (d > r.x) r = vec2(d, 5.); return r;
}
vec3 pal(float t) { t = fract(t) * 4.; vec3 a = vec3(.16, .36, 1.), b = vec3(.42, .33, 1.), c = vec3(.72, .52, 1.), d = vec3(.28, .62, 1.); return t < 1. ? mix(a, b, t) : t < 2. ? mix(b, c, t - 1.) : t < 3. ? mix(c, d, t - 2.) : mix(d, a, t - 3.); }
void main() {
  vec2 px = vP * uS.xy, p = (px - uC.xy) / uS.z;
  if (uK == 0) { // 깊은 우주: 거의 까맣고 아래쪽에 푸른 구름
    vec2 q = (px - uS.xy * .5) / uS.z; float n = vn(q * 2.3 + vec2(uS.w * .05, 0.)) * .6 + vn(q * 5.1 - vec2(0., uS.w * .04)) * .4, b = smoothstep(-.1, 1.05, n * .9 + .55 * q.x * .6 - .45 * q.y);
    vec3 c = mix(vec3(.010, .012, .034), vec3(.105, .125, .36), b * b); vec2 g = q * 26., i = floor(g); float r = h2(i + 7.); vec2 f = g - i - .5 - .3 * vec2(h2(i), h2(i + 3.)); c += step(.93, r) * vec3(.5, .62, .9) * exp(-dot(f, f) * 90.) * (.4 + .6 * fract(r * 77.)); o = vec4(c, 1.) * uA;
  } else if (uK == 1) { // 육각 터널: 가까운 판부터 살펴서, 구멍 바깥이면 그 판이 보임
    float n = floor(max(0., (uZ - .30) / .92)), light = 0.; vec3 lc = vec3(0.); o = vec4(0.);
    for (int j = 0; j < 9; j++) {
      float i = n - float(j); if (i < 0.) break; float z = uZ - i * .92, s = .66 / z, a = uC.z + .5 + i * .235 + uZ * .030; vec2 g = hexa(p, a) / vec2(s, 1.); float w = max(fwidth(g.x), 1e-4), d = g.x - 1., t = i * .137 + g.y * .061 + .12 * d + uS.w * .05;
      vec3 base = pal(t); float far = exp(-max(0., z - 1.) * .17);
      if (d > -w) { float side = .62 + .38 * cos(g.y * 2.1 + i * .9 + a), m = exp(-max(d, 0.) * 1.45), e = exp(-max(d, 0.) * 8.5); vec3 c = base * (.05 + .95 * m * side) + mix(base, vec3(.93, .96, 1.), .78) * e * (.75 + .35 * side); c += vec3(.10, .16, .30) * exp(-abs(d - .62) * 14.) * side;
        c *= mix(.30, 1., far); float cov = clamp(.5 + d / w, 0., 1.); o.rgb += (1. - o.a) * c * cov; o.a += (1. - o.a) * cov; if (o.a > .995) break; }
      else { float q = exp(d * 9.) * .34 * far; lc += (1. - o.a) * mix(base, vec3(1.), .35) * q; } }          // 테두리 안쪽으로 번지는 빛
    o.rgb += lc * (1. - o.a); o *= uA;
  } else if (uK == 2) { // 손이 화면에 닿는 순간 번지는 물결
    float r = length(p), k = uZ, w = .012 + .05 * k, q = smoothstep(0., .16, k) * (1. - k); float a = (exp(-pow((r - .10 - k * .85) / w, 2.)) + .5 * exp(-pow((r - .05 - k * .52) / (w * .8), 2.))) * q; o = vec4(vec3(.60, .76, 1.) * a * .50, a * .08) * uA;
  } else { // 번쩍
    vec2 q = (px - uS.xy * .5) / uS.z; float band = exp(-pow((q.x * .92 + q.y * .38 - mix(-1.3, 1.3, uZ)) * 2.6, 2.)); float a = clamp(uA * (1. + .35 * band) + band * .45 * step(.001, uZ) * (1. - uZ), 0., 1.); o = vec4(mix(vec3(.80, .87, 1.), vec3(1.), .55 + .45 * band) * a, a); }
})";
unsigned glProgram(const char* v, const char* f);
void Engine::filmInit() { if (who_ != GEM) return; fprog = glProgram(FVS, FFS); const char* n[6] = {"uS", "uC", "uZ", "uA", "uK", ""}; for (int i = 0; i < 5; i++) fu[i] = glGetUniformLocation(fprog, n[i]); }
void Engine::filmQuad(int kind, float x, float y, float roll, float z, float a) {
    if (a <= .001f || !fprog) return; glUseProgram(fprog); glBindVertexArray(qvao); glDisable(GL_DEPTH_TEST); glDisable(GL_CULL_FACE); glEnable(GL_BLEND); glDepthMask(0);
    glUniform4f(fu[0], (float)W, (float)H, (float)std::min(W, H), std::fmod(time, 600.f)); glUniform4f(fu[1], x, y, roll, 1); glUniform1f(fu[2], z); glUniform1f(fu[3], a); glUniform1i(fu[4], kind); glDrawArrays(GL_TRIANGLE_STRIP, 0, 4); glDepthMask(1);
}
void Engine::filmBack() { if (film_ && !filmEnd) filmQuad(0, 0, 0, 0, 0, film_ == 2 ? 1 : smooth(.08f, .34f, actT)); }
void Engine::filmFront() {
    if (!film_) return;
    if (!filmEnd) { if (filmZ > 0) filmQuad(1, cam_.x, cam_.y, std::atan2(cam_.u.y, cam_.v.y), filmZ, 1);
        float r = (actT - T_PUSH - .07f) / .46f; if (r > 0 && r < 1) { V3 h = view(skin(B_Hand_R, rest[B_Middle1_R])); Ref q = project(cam_, h); if (actT > T_FALL + .02f) { q.x = mix(q.x, cam_.x, .3f); } filmQuad(2, q.x, q.y, 0, r, 1); } }
    if (film_ == 2) { float a = filmT < T_FLASH ? smooth(0, T_FLASH, filmT) : 1 - smooth(T_FLASH + .02f, T_CLEAR, filmT); filmQuad(3, 0, 0, 0, sat(filmT / (T_CLEAR - .1f)), a); }
}
