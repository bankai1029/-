// 모델 읽기와 그리기 (OpenGL ES 3.0)
#include "engine.h"
#include <GLES3/gl3.h>
#include <cstring>
#include <thread>
#define STB_IMAGE_IMPLEMENTATION
#define STBI_ONLY_PNG
#define STBI_ONLY_JPEG
#define STBI_NO_STDIO
#define STBI_NO_FAILURE_STRINGS
#pragma GCC diagnostic push
#pragma GCC diagnostic ignored "-Wunused-function"
#include "stb_image.h"
#pragma GCC diagnostic pop
#ifdef __ANDROID__
#include <android/log.h>
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, "claudechan", __VA_ARGS__)
#else
#include <cstdio>
#define LOGE(...) (fprintf(stderr, __VA_ARGS__), fputc('\n', stderr))
#endif

enum { F_MASK = 1, F_BLEND = 2, F_TWO = 4, F_LINE = 8, F_LIT = 16, F_PLAIN = 32, F_TIGHTS = 64 };

static const char* VS = R"(#version 300 es
precision highp float;
layout(location=0) in vec3 aP; layout(location=1) in vec4 aN; layout(location=2) in vec2 aUV;
layout(location=3) in uvec4 aJ; layout(location=4) in vec4 aW; layout(location=5) in vec3 aD;
uniform highp sampler2D uB; // 뼈 행렬(뼈마다 3칸). 유니폼 개수 제한이 기기마다 달라서 텍스처로 넘긴다
uniform mat4 uVP; uniform float uGrow; uniform vec3 uEye;
out vec2 vUV; out vec3 vN; out vec3 vV;
void main() {
  vec4 r0 = vec4(0.), r1 = vec4(0.), r2 = vec4(0.);
  for (int i = 0; i < 4; i++) { int k = int(aJ[i]) * 3; float w = aW[i]; r0 += texelFetch(uB, ivec2(k, 0), 0) * w; r1 += texelFetch(uB, ivec2(k + 1, 0), 0) * w; r2 += texelFetch(uB, ivec2(k + 2, 0), 0) * w; }
  vec4 p = vec4(aP + aD, 1.);
  vec3 q = vec3(dot(r0, p), dot(r1, p), dot(r2, p));
  vN = normalize(vec3(dot(r0.xyz, aN.xyz), dot(r1.xyz, aN.xyz), dot(r2.xyz, aN.xyz)));
  q += vN * uGrow; vV = uEye - q; vUV = aUV;
  gl_Position = uVP * vec4(q, 1.);
})";
static const char* FS = R"(#version 300 es
precision mediump float;
uniform sampler2D uTex; uniform vec4 uCol; uniform int uMode; uniform vec3 uTint;
in highp vec2 vUV; in vec3 vN; in vec3 vV; out vec4 o;
void main() {
  vec4 c = uCol;
  if ((uMode & 32) == 0) c *= texture(uTex, vUV);
  if ((uMode & 1) != 0 && c.a < .5) discard;
  if ((uMode & 16) != 0) { float l = dot(normalize(vN), vec3(.352, .754, .553)) * .5 + .5; c.rgb = min(c.rgb * mix(.84, 1.17, l), vec3(1.)); }
  if ((uMode & 64) != 0) { float f = 1. - abs(dot(normalize(vN), normalize(vV))); c.rgb *= 1. - .24 * f * f; }
  if ((uMode & 2) == 0) c.a = 1.;
  o = vec4(c.rgb * uTint * c.a, c.a);
})";
static const char* QVS = R"(#version 300 es
precision highp float;
uniform vec4 uRect; uniform vec4 uUV; out vec2 vUV; out vec2 vP;
void main() { vec2 q = vec2(gl_VertexID & 1, gl_VertexID >> 1); vP = q * 2. - 1.; vUV = mix(uUV.xy, uUV.zw, vec2(q.x, 1. - q.y)); gl_Position = vec4(mix(uRect.xy, uRect.zw, q), 0., 1.); }
)";
static const char* QFS = R"(#version 300 es
precision mediump float;
uniform sampler2D uTex; uniform float uA; uniform int uMode; in highp vec2 vUV; in vec2 vP; out vec4 o;
void main() {
  if (uMode == 0) o = texture(uTex, vUV) * uA;
  else { float d = 1. - length(vP); o = vec4(0., 0., 0., uA * smoothstep(0., .85, d)); }
}
)";

static bool good = true; // 셰이더가 모두 만들어졌는지
static unsigned program(const char* v, const char* f) {
    unsigned p = glCreateProgram();
    for (int i = 0; i < 2; i++) {
        unsigned s = glCreateShader(i ? GL_FRAGMENT_SHADER : GL_VERTEX_SHADER); const char* src = i ? f : v;
        glShaderSource(s, 1, &src, nullptr); glCompileShader(s); int ok; glGetShaderiv(s, GL_COMPILE_STATUS, &ok);
        if (!ok) { char b[1024]; glGetShaderInfoLog(s, 1024, nullptr, b); LOGE("shader: %s", b); }
        glAttachShader(p, s); glDeleteShader(s);
    }
    glLinkProgram(p); int ok; glGetProgramiv(p, GL_LINK_STATUS, &ok);
    if (!ok) { good = false; char b[1024]; glGetProgramInfoLog(p, 1024, nullptr, b); LOGE("link: %s", b); }
    return p;
}

bool Engine::load(const Reader& r) {
    rd = r; std::vector<uint8_t> d;
    if (!rd("model.bin", d) || d.size() < 20 || memcmp(d.data(), "CCH1", 4)) { LOGE("model.bin 을 읽지 못함"); return false; }
    const uint8_t* p = d.data() + 4;
    auto get = [&](void* o, size_t n) { memcpy(o, p, n); p += n; };
    auto str = [&]() { uint8_t n = *p++; std::string s((const char*)p, n); p += n; return s; };
    uint32_t nb, nt, nm, nmo; get(&nb, 4); get(&nt, 4); get(&nm, 4); get(&nmo, 4);
    if (nb != BONE_COUNT || nmo != MORPH_COUNT) { LOGE("모델과 코드의 뼈 개수가 다름"); return false; }
    for (int i = 0; i < BONE_COUNT; i++) { int32_t q; get(&q, 4); parent[i] = q; get(&rest[i], 12); pos[i] = rest[i]; }
    for (uint32_t i = 0; i < nt; i++) texName.push_back(str());
    mesh.resize(nm);
    for (auto& m : mesh) {
        m.name = str(); int32_t t; uint32_t f, v, k; get(&t, 4); get(&f, 4); get(m.col, 16); get(&v, 4); get(&k, 4);
        m.tex = t; m.flags = f | (t < 0 ? F_PLAIN : 0); m.nv = v; m.ni = k;
        if (m.name == "Tights" || m.name == "Feet") m.flags |= F_TIGHTS;
        m.vb.assign(p, p + v * 32); p += v * 32; m.ib.resize(k); get(m.ib.data(), k * 2);
        uint32_t tn; get(&tn, 4); m.t.resize(tn);
        for (auto& q : m.t) { uint32_t c; get(&c, 4); q.i.resize(c); q.d.resize(c); get(q.i.data(), c * 2); get(q.d.data(), c * 12); }
        if (tn) m.delta.resize(v);
    }
    // 흔들리는 뼈
    struct D { const char* tag; int first[8]; int nf; float hz, damp, hang, max; };
    auto chain = [&](int b, float hz, float damp, float hang, float maxA, int kind) {
        int depth = 0;
        for (int i = b; i >= 0;) {
            int nx = -1; for (int c = 0; c < BONE_COUNT; c++) if (parent[c] == i) { nx = c; break; }
            Spring s{}; s.b = i; s.par = parent[i]; s.next = nx;
            s.d0 = nx >= 0 ? rest[nx] - rest[i] : (depth ? (rest[i] - rest[parent[i]]) * (kind == 3 ? 1.15f : .8f) : (kind == 2 ? V3{0, .055f, .02f} : V3{0, -.08f, 0}));
            s.L = len(s.d0); float f = hz * std::pow(.84f, (float)depth), w = 2 * PI * f; s.k = w * w; s.c = 2 * damp * w; s.hang = sat(hang * (1 + depth * .35f)); s.maxA = maxA; s.kind = kind;
            sp.push_back(s); i = nx; depth++;
        }
    };
    for (int b : {B_HairBack_C1, B_HairBack_L1, B_HairBack_R1, B_HairBack_LL1, B_HairBack_RR1}) chain(b, 2.3f, .30f, .28f, 42, 0);
    for (int b : {B_HairSide_L1, B_HairSide_R1}) chain(b, 2.5f, .28f, .35f, 38, 1);
    chain(B_Ahoge, 3.4f, .10f, 0, 60, 2);
    for (int b : {B_Skirt_F1, B_Skirt_FL1, B_Skirt_L1, B_Skirt_BL1, B_Skirt_B1, B_Skirt_BR1, B_Skirt_R1, B_Skirt_FR1}) chain(b, 3.2f, .45f, .10f, 24, 3);
    for (int b : {B_Jacket_B1, B_Jacket_BL1, B_Jacket_FL1, B_Jacket_BR1, B_Jacket_FR1}) chain(b, 2.6f, .40f, .12f, 28, 4);
    for (int b : {B_Strap1_L, B_Strap1_R}) chain(b, 2.2f, .22f, .55f, 60, 5);
    return true;
}


struct Img { int w = 0, h = 0; uint8_t* p = nullptr; };
static Img decode(const std::vector<uint8_t>& d, int maxTex) {
    Img im; int n; im.p = stbi_load_from_memory(d.data(), (int)d.size(), &im.w, &im.h, &n, 4);
    while (im.p && std::max(im.w, im.h) > maxTex) { // 절반씩 줄이기
        int w = im.w / 2, h = im.h / 2;
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) for (int c = 0; c < 4; c++) {
            const uint8_t* a = im.p + ((y * 2) * im.w + x * 2) * 4 + c; im.p[(y * w + x) * 4 + c] = (a[0] + a[4] + a[im.w * 4] + a[im.w * 4 + 4] + 2) >> 2; }
        im.w = w; im.h = h;
    }
    return im;
}
static Tex toGl(Img im) {
    Tex t; if (!im.p) return t; t.w = im.w; t.h = im.h; glGenTextures(1, &t.id); glBindTexture(GL_TEXTURE_2D, t.id);
    glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, im.w, im.h, 0, GL_RGBA, GL_UNSIGNED_BYTE, im.p); glGenerateMipmap(GL_TEXTURE_2D);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR_MIPMAP_LINEAR); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
    const char* e = (const char*)glGetString(GL_EXTENSIONS); if (e && strstr(e, "texture_filter_anisotropic")) glTexParameterf(GL_TEXTURE_2D, 0x84FE, 4.f);
    stbi_image_free(im.p); return t;
}

bool Engine::glInit(int maxTex) {
    good = true; maxTex_ = maxTex; prog = program(VS, FS); quad = program(QVS, QFS);
    uVP = glGetUniformLocation(prog, "uVP"); uTex = glGetUniformLocation(prog, "uTex"); uCol = glGetUniformLocation(prog, "uCol"); uMode = glGetUniformLocation(prog, "uMode");
    uGrow = glGetUniformLocation(prog, "uGrow"); uTint = glGetUniformLocation(prog, "uTint"); uEye = glGetUniformLocation(prog, "uEye");
    qRect = glGetUniformLocation(quad, "uRect"); qUV = glGetUniformLocation(quad, "uUV"); qA = glGetUniformLocation(quad, "uA"); qMode = glGetUniformLocation(quad, "uMode");
    glUseProgram(prog); glUniform1i(glGetUniformLocation(prog, "uB"), 1); glUniform1i(uTex, 0);
    glGenTextures(1, &btex); glBindTexture(GL_TEXTURE_2D, btex); glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA32F, BONE_COUNT * 3, 1, 0, GL_RGBA, GL_FLOAT, nullptr);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_NEAREST); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_NEAREST);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
    glGenVertexArrays(1, &qvao);
    for (auto& m : mesh) {
        glGenVertexArrays(1, &m.vao); glBindVertexArray(m.vao);
        glGenBuffers(1, &m.vbo); glBindBuffer(GL_ARRAY_BUFFER, m.vbo); glBufferData(GL_ARRAY_BUFFER, m.vb.size(), m.vb.data(), GL_STATIC_DRAW);
        glEnableVertexAttribArray(0); glVertexAttribPointer(0, 3, GL_FLOAT, 0, 32, (void*)0);
        glEnableVertexAttribArray(1); glVertexAttribPointer(1, 4, GL_BYTE, 1, 32, (void*)12);
        glEnableVertexAttribArray(2); glVertexAttribPointer(2, 2, GL_FLOAT, 0, 32, (void*)16);
        glEnableVertexAttribArray(3); glVertexAttribIPointer(3, 4, GL_UNSIGNED_BYTE, 32, (void*)24);
        glEnableVertexAttribArray(4); glVertexAttribPointer(4, 4, GL_UNSIGNED_BYTE, 1, 32, (void*)28);
        if (!m.delta.empty()) {
            glGenBuffers(1, &m.dbo); glBindBuffer(GL_ARRAY_BUFFER, m.dbo); glBufferData(GL_ARRAY_BUFFER, m.nv * 12, m.delta.data(), GL_DYNAMIC_DRAW);
            glEnableVertexAttribArray(5); glVertexAttribPointer(5, 3, GL_FLOAT, 0, 12, (void*)0);
        }
        glGenBuffers(1, &m.ibo); glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, m.ibo); glBufferData(GL_ELEMENT_ARRAY_BUFFER, m.ni * 2, m.ib.data(), GL_STATIC_DRAW);
    }
    glBindVertexArray(0);
    // 텍스처는 여러 스레드로 풀고 GL 스레드에서 올린다. 맨발용은 처음 신발을 벗을 때 읽는다.
    int nt = (int)texName.size(); tex.assign(nt, {}); std::vector<Img> im(nt); std::vector<std::vector<uint8_t>> raw(nt); std::vector<char> skip(nt, 0);
    for (auto& m : mesh) if (m.name == "Feet" && m.tex >= 0 && shoes_) skip[m.tex] = 1;
    for (int i = 0; i < nt; i++) if (!skip[i]) rd(texName[i], raw[i]);
    std::vector<std::thread> th; for (int k = 0; k < 4; k++) th.emplace_back([&, k] { for (int i = k; i < nt; i += 4) if (!skip[i]) im[i] = decode(raw[i], maxTex); });
    for (auto& t : th) t.join();
    for (int i = 0; i < nt; i++) if (!skip[i]) tex[i] = toGl(im[i]);
    gl = true; morphDirty = true; return good;
}

void Engine::glFree() {
    if (!gl) return; gl = false;
    for (auto& m : mesh) { glDeleteVertexArrays(1, &m.vao); unsigned b[3] = {m.vbo, m.ibo, m.dbo}; glDeleteBuffers(3, b); m.vao = m.vbo = m.ibo = m.dbo = 0; }
    for (auto& t : tex) if (t.id) glDeleteTextures(1, &t.id); tex.clear();
    for (auto& s : spr) if (s.t.id) { glDeleteTextures(1, &s.t.id); s = {}; }
    glDeleteProgram(prog); glDeleteProgram(quad); glDeleteTextures(1, &btex); glDeleteVertexArrays(1, &qvao);
}

void Engine::setSprite(int k, int w, int h, const uint8_t* px) {
    Sprite& s = spr[k]; if (!px) { if (s.t.id) glDeleteTextures(1, &s.t.id); s = {}; return; }
    if (!s.t.id) { glGenTextures(1, &s.t.id); }
    s.t.w = w; s.t.h = h; glBindTexture(GL_TEXTURE_2D, s.t.id); glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, w, h, 0, GL_RGBA, GL_UNSIGNED_BYTE, px);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
}
void Engine::rectSprite(int k, float x, float y, float w, float h, float a, float u0, float v0, float u1, float v1) {
    Sprite& s = spr[k]; s.x = x; s.y = y; s.w = w; s.h = h; s.a = a; s.u0 = u0; s.v0 = v0; s.u1 = u1; s.v1 = v1;
}

// ───────── 카메라: 왜곡이 적게 멀리서(5.5m) 보고, 놓인 자리는 화면만 밀어서 맞춘다 ─────────
static const float CAM = CAM_, EYE_Y = EYE_Y_;
void Engine::matrices(float* m) {
    float sx = 2 * ppm_ * CAM / W, sy = 2 * ppm_ * CAM / H, cx = ox_ / W * 2 - 1, cy = (oy_ + EYE_Y * ppm_) / H * 2 - 1, n = 1.f, f = 12.f;
    float A = (f + n) / (n - f), B = 2 * f * n / (n - f);
    // P * T(0,-EYE_Y,-CAM), 열 우선
    float P[16] = {sx, 0, 0, 0, 0, sy, 0, 0, -cx, -cy, A, -1, 0, 0, B, 0};
    for (int i = 0; i < 12; i++) m[i] = P[i];
    for (int r = 0; r < 4; r++) m[12 + r] = P[4 + r] * -EYE_Y + P[8 + r] * -CAM + P[12 + r];
}
void Engine::ray(float x, float y, V3& o, V3& d) {
    o = {0, EYE_Y, CAM}; V3 t{(x - ox_) / ppm_, (H - y - oy_) / ppm_, 0}; d = norm(t - o);
}
void Engine::head(float& x, float& y, float& r) {
    V3 p = skin(B_Head, {0, 1.63f, 0}); float s = CAM / (CAM - p.z); x = ox_ + p.x * s * ppm_; y = H - (oy_ + (EYE_Y + (p.y - EYE_Y) * s) * ppm_); r = .16f * ppm_;
}

void Engine::uploadMorph(const Ctl& c) {
    bool ch = morphDirty; for (int i = 0; i < MORPH_COUNT; i++) if (std::fabs(c.m[i] - mw_[i]) > .004f) ch = true;
    if (!ch) return; morphDirty = false; for (int i = 0; i < MORPH_COUNT; i++) mw_[i] = c.m[i];
    for (auto& m : mesh) if (m.dbo) {
        std::fill(m.delta.begin(), m.delta.end(), V3{});
        for (int i = 0; i < MORPH_COUNT; i++) if (std::fabs(mw_[i]) > .003f) { auto& q = m.t[i]; for (size_t k = 0; k < q.i.size(); k++) m.delta[q.i[k]] += q.d[k] * mw_[i]; }
        glBindBuffer(GL_ARRAY_BUFFER, m.dbo); glBufferSubData(GL_ARRAY_BUFFER, 0, m.nv * 12, m.delta.data());
    }
}

void Engine::draw(bool clear) {
    glViewport(0, 0, W, H); glDisable(GL_SCISSOR_TEST);
    if (clear) { glClearColor(0, 0, 0, 0); } glDepthMask(1); glClear((clear ? GL_COLOR_BUFFER_BIT : 0) | GL_DEPTH_BUFFER_BIT);
    if (!gl) return;
    glEnable(GL_BLEND); glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
    auto rect = [&](float x, float y, float w, float h, const Sprite* s, float a) { // 왼쪽 위 기준 px
        glUniform4f(qRect, x / W * 2 - 1, 1 - (y + h) / H * 2, (x + w) / W * 2 - 1, 1 - y / H * 2); glUniform1f(qA, a); glUniform1i(qMode, s ? 0 : 1);
        if (s) { glUniform4f(qUV, s->u0, s->v0, s->u1, s->v1); glBindTexture(GL_TEXTURE_2D, s->t.id); } glDrawArrays(GL_TRIANGLE_STRIP, 0, 4);
    };
    glDisable(GL_DEPTH_TEST); glDisable(GL_CULL_FACE); glUseProgram(quad); glBindVertexArray(qvao); glActiveTexture(GL_TEXTURE0);
    if (spr[0].t.id && spr[0].a > 0) rect(spr[0].x, spr[0].y, spr[0].w, spr[0].h, &spr[0], spr[0].a);
    if (shadow_ > 0 && !hidden_) {
        V3 a = pos[B_Foot_L], b = pos[B_Foot_R]; float cx = (a.x + b.x) / 2, w = .27f + std::fabs(a.x - b.x) * .5f, lift = sat(1 - std::max(0.f, std::min(a.y, b.y) - .13f) * 4) * (1 - grabW);
        if (lift > .01f) rect(ox_ + (cx - w) * ppm_, H - oy_ - .062f * ppm_, 2 * w * ppm_, .115f * ppm_, nullptr, shadow_ * lift);
    }
    if (!hidden_) {
    uploadMorph(cur);
    static thread_local float bm[BONE_COUNT * 12];
    for (int i = 0; i < BONE_COUNT; i++) {
        V3 X = rot(g[i], {1, 0, 0}), Y = rot(g[i], {0, 1, 0}), Z = rot(g[i], {0, 0, 1}), t = pos[i] - rot(g[i], rest[i]); float* o = bm + i * 12;
        o[0] = X.x; o[1] = Y.x; o[2] = Z.x; o[3] = t.x; o[4] = X.y; o[5] = Y.y; o[6] = Z.y; o[7] = t.y; o[8] = X.z; o[9] = Y.z; o[10] = Z.z; o[11] = t.z;
    }
    glActiveTexture(GL_TEXTURE1); glBindTexture(GL_TEXTURE_2D, btex); glTexSubImage2D(GL_TEXTURE_2D, 0, 0, 0, BONE_COUNT * 3, 1, GL_RGBA, GL_FLOAT, bm); glActiveTexture(GL_TEXTURE0);
    glUseProgram(prog); float vp[16]; matrices(vp); glUniformMatrix4fv(uVP, 1, 0, vp); glUniform3f(uEye, 0, EYE_Y, CAM); glUniform3fv(uTint, 1, tint_);
    glEnable(GL_DEPTH_TEST); glDepthFunc(GL_LEQUAL);
    float grow = clamp(.92f / ppm_ - .0008f, 0, .0020f);           // 작게 띄워도 선이 1px 정도는 되게
    for (auto& m : mesh) {
        bool feet = m.name[0] == 'F' && m.name[1] == 'e';
        if (m.name == "Shoes" && !shoes_) continue; if (feet && shoes_) continue;
        if (m.tex >= 0 && !tex[m.tex].id) { std::vector<uint8_t> raw; if (rd(texName[m.tex], raw)) tex[m.tex] = toGl(decode(raw, maxTex_)); glUseProgram(prog); }
        if (m.flags & F_BLEND) { glEnable(GL_BLEND); glDepthMask(0); } else { glDisable(GL_BLEND); glDepthMask(1); }
        if (m.flags & F_TWO) glDisable(GL_CULL_FACE); else glEnable(GL_CULL_FACE);
        glUniform1i(uMode, m.flags); glUniform4fv(uCol, 1, m.col); glUniform1f(uGrow, m.flags & F_LINE ? grow : 0);
        if (m.tex >= 0) glBindTexture(GL_TEXTURE_2D, tex[m.tex].id);
        glBindVertexArray(m.vao); if (!m.dbo) glVertexAttrib3f(5, 0, 0, 0);
        glDrawElements(GL_TRIANGLES, m.ni, GL_UNSIGNED_SHORT, nullptr);
    }
    }
    glDepthMask(1); glEnable(GL_BLEND); glDisable(GL_DEPTH_TEST); glDisable(GL_CULL_FACE); glUseProgram(quad); glBindVertexArray(qvao);
    for (int k = 1; k < 4; k++) if (spr[k].t.id && spr[k].a > 0) rect(spr[k].x, spr[k].y, spr[k].w, spr[k].h, &spr[k], spr[k].a);
    glBindVertexArray(0);
}
