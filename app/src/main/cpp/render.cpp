// 모델 읽기와 그리기 (OpenGL ES 3.0)
#include "engine.h"
#include <EGL/egl.h>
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

enum { F_MASK = 1, F_BLEND = 2, F_TWO = 4, F_LINE = 8, F_LIT = 16, F_PLAIN = 32, F_TIGHTS = 64, F_FACE = 128, F_HOLO = 256 };

static const char* VS = R"(#version 300 es
precision highp float;
layout(location=0) in vec3 aP; layout(location=1) in vec4 aN; layout(location=2) in vec2 aUV;
layout(location=3) in uvec4 aJ; layout(location=4) in vec4 aW; layout(location=5) in vec3 aD;
uniform highp sampler2D uB; // 뼈 행렬(뼈마다 3칸). 유니폼 개수 제한이 기기마다 달라서 텍스처로 넘긴다
uniform mat4 uVP; uniform float uGrow, uBias; uniform vec3 uEye;
out vec2 vUV; out vec3 vN; out vec3 vV; out vec3 vR;
void main() {
  vec4 r0 = vec4(0.), r1 = vec4(0.), r2 = vec4(0.);
  for (int i = 0; i < 4; i++) { int k = int(aJ[i]) * 3; float w = aW[i]; r0 += texelFetch(uB, ivec2(k, 0), 0) * w; r1 += texelFetch(uB, ivec2(k + 1, 0), 0) * w; r2 += texelFetch(uB, ivec2(k + 2, 0), 0) * w; }
  vec4 p = vec4(aP + aD, 1.);
  vec3 q = vec3(dot(r0, p), dot(r1, p), dot(r2, p));
  vN = normalize(vec3(dot(r0.xyz, aN.xyz), dot(r1.xyz, aN.xyz), dot(r2.xyz, aN.xyz)));
  q += vN * uGrow; vV = uEye - q; vUV = aUV; vR = aP;
  gl_Position = uVP * vec4(q, 1.);
  if (uBias > 0.) { vec4 n = uVP * vec4(q + normalize(vV) * uBias, 1.); gl_Position.z = n.z / n.w * gl_Position.w; }   // 앞머리 뒤의 눈썹을 비쳐 보이게 할 때만 앞으로 당김
})";
static const char* FS = R"(#version 300 es
precision mediump float;
uniform sampler2D uTex; uniform vec4 uCol; uniform int uMode; uniform vec3 uTint; uniform float uBlush, uDark, uFade; uniform highp vec4 uFace;
in highp vec2 vUV; in vec3 vN; in highp vec3 vV; in highp vec3 vR; out vec4 o;
void main() {
  vec4 c = uCol;
  if ((uMode & 32) == 0) c *= texture(uTex, vUV);
  if ((uMode & 1) != 0 && c.a < .5) discard;
  if ((uMode & 16) != 0) { float l = dot(normalize(vN), vec3(.352, .754, .553)) * .5 + .5; c.rgb = min(c.rgb * mix(.84, 1.17, l), vec3(1.)); }
  if ((uMode & 64) != 0) { float f = 1. - abs(dot(normalize(vN), normalize(vV))); c.rgb *= 1. - .24 * f * f; }
  if ((uMode & 128) != 0 && uBlush > .003) { // 볼 → 콧등 → 얼굴 전체 순서로 붉어짐
    highp vec2 p = vec2(abs(vR.x), vR.y); highp vec2 q = (p - uFace.xy) * vec2(30., 44.); float cheek = exp(-dot(q, q));
    float nose = exp(-pow((vR.y - uFace.z) * 95., 2.)) * smoothstep(.062, .010, p.x); float all = smoothstep(uFace.w, uFace.w + .065, vR.y) * smoothstep(.02, .06, vR.z);
    float k = clamp(uBlush * (cheek * .62 + nose * .50 * smoothstep(.35, .8, uBlush) + all * .34 * smoothstep(.55, 1., uBlush)), 0., .80);
    c.rgb = mix(c.rgb, c.rgb * vec3(1.01, .58, .55) + vec3(.03, .0, .0), k);
  }
  if ((uMode & 128) != 0 && uDark > .003) { // 이마 쪽부터 그늘이 지고 눈동자만 빛남
    if (vUV.y < .325 && abs(vUV.x - .5) > .235) c.rgb = mix(c.rgb, min(c.rgb * 1.35 + vec3(.05, .16, .34), vec3(1.)), uDark);
    else c.rgb *= mix(vec3(1.), vec3(.40, .38, .60), uDark * smoothstep(uFace.z - .030, uFace.z + .045, vR.y) * .92);
  }
  if ((uMode & 256) != 0) { // 보는 각도에 따라 색이 도는 홀로그램 천. 까만 띠와 리본은 그대로
    highp vec3 fn = normalize(cross(dFdx(vV), dFdy(vV))); float f = abs(dot(fn, normalize(vV))), k = smoothstep(.34, .66, dot(c.rgb, vec3(.3, .59, .11)));
    vec3 h = .5 + .5 * cos(6.2832 * (vec3(0., .33, .67) + f * 1.3 + dot(fn, vec3(.62, .85, .34)) * .8)); h = mix(vec3(dot(h, vec3(.333))), h, .62);
    c.rgb = mix(c.rgb, c.rgb * (.88 + .24 * h), k * .60); c.rgb = min(c.rgb + k * .16 * pow(f, 16.) * h, vec3(1.));
  }
  if ((uMode & 2) == 0) c.a = 1.;
  c.a *= uFade; o = vec4(c.rgb * uTint * c.a, c.a);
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
unsigned glProgram(const char* v, const char* f) {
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

static const Shape SHAPES[2] = {
    {{0, 1.613f, .060f}, {0, 1.585f, .075f}, {.012f, 1.543f, .066f}, {.068f, 1.661f, .085f}, {0, 1.690f, -.005f}, {.036f, 1.585f, .058f}, {0, 1.605f, .080f}, {0, 1.625f, .010f}, .042f, .112f, .085f, {0, 0, 0}, {0, 0, 0}, {.041f, 1.5835f, 1.5895f, 1.535f}},
    {{0, 1.622f, .066f}, {0, 1.597f, .080f}, {.012f, 1.552f, .072f}, {.094f, 1.688f, .086f}, {0, 1.700f, -.005f}, {.038f, 1.598f, .064f}, {0, 1.602f, .092f}, {0, 1.636f, .008f}, .046f, .118f, .088f, {0, -.010f, 0}, {0, .010f, .006f}, {.043f, 1.5975f, 1.6010f, 1.545f}}};

bool Engine::load(const Reader& r, int who) {
    rd = r; who_ = who; sh_ = &SHAPES[who]; std::vector<uint8_t> d;
    if (!rd("model.bin", d) || d.size() < 20 || memcmp(d.data(), "CCH3", 4)) { LOGE("model.bin 을 읽지 못함"); return false; }
    const uint8_t* p = d.data() + 4;
    auto get = [&](void* o, size_t n) { memcpy(o, p, n); p += n; };
    auto str = [&]() { uint8_t n = *p++; std::string s((const char*)p, n); p += n; return s; };
    uint32_t nb, nt, nm, nmo; get(&nb, 4); get(&nt, 4); get(&nm, 4); get(&nmo, 4);
    if (nb != BONE_COUNT || nmo != MORPH_COUNT) { LOGE("모델과 코드의 뼈 개수가 다름"); return false; }
    for (int i = 0; i < BONE_COUNT; i++) { int32_t q; get(&q, 4); parent[i] = q; get(&rest[i], 12); pos[i] = rest[i]; }
    for (uint32_t i = 0; i < nt; i++) texName.push_back(str());
    mesh.resize(nm);
    for (auto& m : mesh) {
        m.name = str(); int32_t t; uint32_t f, v, k; get(&t, 4); get(&f, 4); get(m.col, 16); get(&v, 4); get(&k, 4); { uint32_t e; get(&e, 4); m.tail = e; }
        m.tex = t; m.flags = f | (t < 0 ? F_PLAIN : 0); m.nv = v; m.ni = k;
        if (m.name == "Tights" || m.name == "Feet") m.flags |= F_TIGHTS; if (m.name == "Face_1") m.flags |= F_FACE; if (who_ == GEM && m.name == "Jacket") m.flags |= F_HOLO;
        m.vb.assign(p, p + v * 32); p += v * 32; m.ib.resize(k); get(m.ib.data(), k * 2);
        uint32_t tn; get(&tn, 4); m.t.resize(tn);
        for (auto& q : m.t) { uint32_t c; get(&c, 4); q.i.resize(c); q.d.resize(c); get(q.i.data(), c * 2); get(q.d.data(), c * 12); }
        if (tn) m.delta.resize(v);
        uint32_t ln; get(&ln, 4); for (uint32_t i = 0; i < ln; i++) { float e; uint32_t c; get(&e, 4); get(&c, 4); int at = m.ni + (int)m.small.size(); m.lod.push_back({e, at, (int)c}); m.small.resize(m.small.size() + c); get(m.small.data() + (at - m.ni), c * 2); }
    }
    { // 앉는 포즈에 쓰는 동그란 의자
        auto cyl = [&](const char* name, float r0, float r1, float y0, float y1, float R_, float G_, float B_, bool line) {
            Mesh m; m.name = name; m.tex = -1; m.flags = F_PLAIN | (line ? F_LINE : F_LIT) | 0; m.col[0] = R_; m.col[1] = G_; m.col[2] = B_; m.col[3] = 1; const int N = 40; struct Vx { float p[3]; int8_t n[4]; float uv[2]; uint8_t j[4], w[4]; }; std::vector<Vx> v; std::vector<uint16_t> ix;
            const float cz = -.075f, bev = .012f; float pr[6][4] = {{0, y0, 0, -1}, {r0, y0, 0, -1}, {r0, y0, 1, 0}, {r1, y1 - bev, 1, 0}, {r1 - bev, y1, 0, 1}, {0, y1, 0, 1}}; // 반지름, 높이, 바깥, 위
            for (auto& q : pr) for (int i = 0; i <= N; i++) { float a = 2 * PI * i / N, e = line ? .0028f : 0; Vx x{}; x.p[0] = std::sin(a) * (q[0] + (q[0] > 0 ? e : 0)); x.p[1] = q[1] + (q[3]) * e; x.p[2] = cz + std::cos(a) * (q[0] + (q[0] > 0 ? e : 0)); x.n[0] = int8_t(std::sin(a) * q[2] * 127); x.n[1] = int8_t(q[3] * 127); x.n[2] = int8_t(std::cos(a) * q[2] * 127); x.j[0] = B_Root; x.w[0] = 255; v.push_back(x); }
            for (int k = 0; k < 5; k++) for (int i = 0; i < N; i++) { uint16_t a = k * (N + 1) + i, b = a + 1, c = a + N + 1, d_ = c + 1; if (line) { for (uint16_t t : {a, c, b, b, c, d_}) ix.push_back(t); } else for (uint16_t t : {a, b, c, b, d_, c}) ix.push_back(t); }
            m.nv = (int)v.size(); m.ni = (int)ix.size(); m.vb.assign((uint8_t*)v.data(), (uint8_t*)(v.data() + v.size())); m.ib = ix; mesh.push_back(m); };
        struct C3 { float r, g, b; }; const C3 K[2][4] = {{{.86f, .47f, .33f}, {.90f, .84f, .77f}, {.36f, .25f, .21f}, {.29f, .20f, .16f}}, {{.31f, .40f, .84f}, {.88f, .89f, .97f}, {.17f, .18f, .30f}, {.13f, .13f, .25f}}}; const C3* k = K[who_];   // 몸통, 방석, 받침, 선
        cyl("Seat1", .170f, .186f, .018f, .398f, k[0].r, k[0].g, k[0].b, false); cyl("Seat2", .196f, .196f, .398f, .448f, k[1].r, k[1].g, k[1].b, false); cyl("Seat3", .196f, .196f, .000f, .020f, k[2].r, k[2].g, k[2].b, false);
        cyl("Seat4", .170f, .186f, .018f, .398f, k[3].r, k[3].g, k[3].b, true); cyl("Seat5", .196f, .196f, .398f, .448f, k[3].r, k[3].g, k[3].b, true); }
    if (who_ == GEM) { // 튕기며 노는 홀로그램 조각: 위아래가 뾰족한 여섯모
        Mesh m; m.name = "Prop"; m.flags = F_PLAIN | F_LIT | F_HOLO; m.col[0] = .50f; m.col[1] = .74f; m.col[2] = 1; m.col[3] = 1; struct Vx { float p[3]; int8_t n[4]; float uv[2]; uint8_t j[4], w[4]; }; std::vector<Vx> v; std::vector<uint16_t> ix; const int N = 6; const float R = .024f, H_ = .054f;
        for (int i = 0; i < N; i++) for (int s = 0; s < 2; s++) { float a = 2 * PI * i / N, b = 2 * PI * (i + 1) / N, y = s ? -H_ : H_; V3 t[3] = {{0, y, 0}, {std::sin(s ? b : a) * R, 0, std::cos(s ? b : a) * R}, {std::sin(s ? a : b) * R, 0, std::cos(s ? a : b) * R}}, n_ = norm(cross(t[1] - t[0], t[2] - t[0])); for (V3 q : t) { Vx x{}; x.p[0] = q.x; x.p[1] = q.y; x.p[2] = q.z; x.n[0] = int8_t(n_.x * 127); x.n[1] = int8_t(n_.y * 127); x.n[2] = int8_t(n_.z * 127); x.j[0] = B_Prop; x.w[0] = 255; ix.push_back((uint16_t)v.size()); v.push_back(x); } }
        m.nv = (int)v.size(); m.ni = (int)ix.size(); m.vb.assign((uint8_t*)v.data(), (uint8_t*)(v.data() + v.size())); m.ib = ix; mesh.push_back(m);
        Mesh o = m; o.name = "Prop2"; o.flags = F_PLAIN | F_LINE; o.col[0] = .13f; o.col[1] = .17f; o.col[2] = .42f; for (int i = 0; i < o.nv; i++) { float p[3]; memcpy(p, &o.vb[(size_t)i * 32], 12); p[0] *= 1.10f; p[1] *= 1.07f; p[2] *= 1.10f; memcpy(&o.vb[(size_t)i * 32], p, 12); } for (size_t i = 0; i + 2 < o.ib.size(); i += 3) std::swap(o.ib[i + 1], o.ib[i + 2]); mesh.push_back(o); }
    // 흔들리는 뼈
    auto chain = [&](int b, float hz, float damp, float hang, float maxA, int kind) {
        int depth = 0;
        for (int i = b; i >= 0 && has(i);) {
            int nx = BONE_NEXT[i]; if (nx >= 0 && !has(nx)) nx = -1;
            Spring s{}; s.b = i; s.par = parent[i]; s.next = nx;
            s.d0 = nx >= 0 ? rest[nx] - rest[i] : (depth ? (rest[i] - rest[parent[i]]) * (kind == 3 ? 1.15f : .8f) : (kind == 2 ? V3{0, .055f, .02f} : V3{0, -.08f, 0}));
            s.L = len(s.d0); float f = hz * std::pow(.84f, (float)depth), w = 2 * PI * f; s.k = w * w; s.c = 2 * damp * w; s.hang = sat(hang * (1 + depth * .35f)); s.maxA = maxA; s.kind = kind; s.right = i == B_HairBack_RR1 || i == B_HairBack_RR2 || i == B_HairBack_R1 || i == B_HairBack_R2 || i == B_HairSide_R1 || i == B_HairSide_R2;
            sp.push_back(s); i = nx; depth++;
        }
    };
    for (int b : {B_HairBack_C1, B_HairBack_L1, B_HairBack_R1, B_HairBack_LL1, B_HairBack_RR1}) who_ == GEM ? chain(b, 3.0f, .32f, .22f, 30, 0) : chain(b, 2.3f, .30f, .28f, 42, 0);
    for (int b : {B_HairSide_L1, B_HairSide_R1}) who_ == GEM ? chain(b, 2.9f, .30f, .28f, 28, 1) : chain(b, 2.5f, .28f, .35f, 38, 1);
    chain(B_Ahoge, 3.4f, .10f, 0, 60, 2); chain(B_HairTail1, 2.6f, .28f, .25f, 34, 0);
    for (int b : {B_Bang_L, B_Bang_C, B_Bang_R}) chain(b, 3.8f, .30f, .18f, 13, 6);
    chain(B_Pin1, 2.1f, .24f, .45f, 44, 8);
    for (int b : {B_Skirt_F1, B_Skirt_FL1, B_Skirt_L1, B_Skirt_BL1, B_Skirt_B1, B_Skirt_BR1, B_Skirt_R1, B_Skirt_FR1}) chain(b, 3.2f, .45f, .10f, 24, 3);
    for (int b : {B_Jacket_B1, B_Jacket_BL1, B_Jacket_FL1, B_Jacket_BR1, B_Jacket_FR1}) chain(b, 2.6f, .40f, .12f, 28, 4);
    for (int b : {B_Strap1_L, B_Strap1_R}) chain(b, 2.2f, .22f, .55f, 60, 5);
    chain(B_Belt1, 2.3f, .26f, .40f, 36, 9); for (int b : {B_Tail_R1, B_Tail_L1, B_Tail_RS1, B_Tail_LS1, B_Tail_F1}) chain(b, 1.7f, .22f, .62f, 75, 7);
    bodyFront(); return true;
}
Engine::~Engine() { for (auto& i : ready_) stbi_image_free(i.p); }


Engine::Img Engine::decode(const std::vector<uint8_t>& d, int maxTex) {
    Img im; int n; im.p = stbi_load_from_memory(d.data(), (int)d.size(), &im.w, &im.h, &n, 4);
    while (im.p && std::max(im.w, im.h) > maxTex) { // 절반씩 줄이기
        int w = im.w / 2, h = im.h / 2;
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) for (int c = 0; c < 4; c++) {
            const uint8_t* a = im.p + ((y * 2) * im.w + x * 2) * 4 + c; im.p[(y * w + x) * 4 + c] = (a[0] + a[4] + a[im.w * 4] + a[im.w * 4 + 4] + 2) >> 2; }
        im.w = w; im.h = h;
    }
    return im;
}
Tex Engine::toGl(Img im) {
    Tex t; if (!im.p) return t; t.w = im.w; t.h = im.h; glGenTextures(1, &t.id); glBindTexture(GL_TEXTURE_2D, t.id);
    glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, im.w, im.h, 0, GL_RGBA, GL_UNSIGNED_BYTE, im.p); glGenerateMipmap(GL_TEXTURE_2D);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR_MIPMAP_LINEAR); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
    const char* e = (const char*)glGetString(GL_EXTENSIONS); if (e && strstr(e, "texture_filter_anisotropic")) glTexParameterf(GL_TEXTURE_2D, 0x84FE, 4.f);
    stbi_image_free(im.p); return t;
}

// 그림 파일을 여러 스레드로 풂. 맨발용은 처음 신발을 벗을 때 읽는다
void Engine::unpack(std::vector<Img>& im, int maxTex) {
    int nt = (int)texName.size(); im.assign(nt, {}); std::vector<std::vector<uint8_t>> raw(nt); std::vector<char> skip(nt, 0);
    for (auto& m : mesh) if (m.name == "Feet" && m.tex >= 0 && shoes_) skip[m.tex] = 1;
    int faceTex = -1; for (auto& m : mesh) if (m.flags & F_FACE) faceTex = m.tex; // 얼굴은 화면 가까이 올 때가 있어서 늘 선명하게
    for (int i = 0; i < nt; i++) if (!skip[i]) rd(texName[i], raw[i]);
    std::vector<std::thread> th; for (int k = 0; k < 4; k++) th.emplace_back([&, k] { for (int i = k; i < nt; i += 4) if (!skip[i]) im[i] = decode(raw[i], i == faceTex ? 4096 : maxTex); });
    for (auto& t : th) t.join();
}
void Engine::prep(int maxTex) { if (ready_.empty()) unpack(ready_, maxTex); }

bool Engine::glInit(int maxTex) {
    good = true; maxTex_ = maxTex; prog = glProgram(VS, FS); quad = glProgram(QVS, QFS); filmInit();
    uVP = glGetUniformLocation(prog, "uVP"); uTex = glGetUniformLocation(prog, "uTex"); uCol = glGetUniformLocation(prog, "uCol"); uMode = glGetUniformLocation(prog, "uMode");
    uGrow = glGetUniformLocation(prog, "uGrow"); uTint = glGetUniformLocation(prog, "uTint"); uEye = glGetUniformLocation(prog, "uEye"); uBlush = glGetUniformLocation(prog, "uBlush");
    uFace = glGetUniformLocation(prog, "uFace"); uDark = glGetUniformLocation(prog, "uDark"); uBias = glGetUniformLocation(prog, "uBias"); uFade = glGetUniformLocation(prog, "uFade");
    qRect = glGetUniformLocation(quad, "uRect"); qUV = glGetUniformLocation(quad, "uUV"); qA = glGetUniformLocation(quad, "uA"); qMode = glGetUniformLocation(quad, "uMode");
    glUseProgram(prog); glUniform1i(glGetUniformLocation(prog, "uB"), 1); glUniform1i(uTex, 0);
    glGenTextures(1, &bones_); glBindTexture(GL_TEXTURE_2D, bones_); glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA32F, BONE_COUNT * 3, 1, 0, GL_RGBA, GL_FLOAT, nullptr);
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
        glGenBuffers(1, &m.ibo); glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, m.ibo); glBufferData(GL_ELEMENT_ARRAY_BUFFER, (m.ni + m.small.size()) * 2, nullptr, GL_STATIC_DRAW); glBufferSubData(GL_ELEMENT_ARRAY_BUFFER, 0, m.ni * 2, m.ib.data()); if (!m.small.empty()) glBufferSubData(GL_ELEMENT_ARRAY_BUFFER, m.ni * 2, m.small.size() * 2, m.small.data());
    }
    glBindVertexArray(0);
    // 텍스처는 미리 풀어 둔 것이 있으면 그대로, 없으면 지금 풀어서 올린다
    std::vector<Img> im; im.swap(ready_); if (im.empty()) unpack(im, maxTex); tex.assign(texName.size(), {}); for (size_t i = 0; i < im.size(); i++) if (im[i].p) tex[i] = toGl(im[i]);
    gl = true; morphDirty = true; return good;
}

void Engine::glFree() {
    if (!gl) return; gl = false;
    for (auto& m : mesh) { glDeleteVertexArrays(1, &m.vao); unsigned b[3] = {m.vbo, m.ibo, m.dbo}; glDeleteBuffers(3, b); m.vao = m.vbo = m.ibo = m.dbo = 0; }
    for (auto& t : tex) if (t.id) glDeleteTextures(1, &t.id); tex.clear();
    for (auto& s : spr) if (s.t.id) { glDeleteTextures(1, &s.t.id); s = {}; }
    glDeleteProgram(prog); glDeleteProgram(quad); if (fprog) glDeleteProgram(fprog); fprog = 0; glDeleteTextures(1, &bones_); if (page_[0]) freePage(); pageMs = -1; glDeleteVertexArrays(1, &qvao);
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
void Engine::matrices(float* m) {
    if (film_ && !filmEnd) { filmMatrix(m); return; }
    float D = camD_, sx = 2 * ppm_ * D / W, sy = 2 * ppm_ * D / H, cx = ox_ / W * 2 - 1, cy = (oy_ + camY_ * ppm_) / H * 2 - 1, n = std::min(1.f, D * .22f), f = D + 6.5f;
    float A = (f + n) / (n - f), B = 2 * f * n / (n - f);
    // P * T(0,-camY,-D) * Ry(yaw), 열 우선
    float P[16] = {sx, 0, 0, 0, 0, sy, 0, 0, -cx, -cy, A, -1, 0, 0, B, 0}, c = std::cos((yaw_ + spin_) * D2R), s = std::sin((yaw_ + spin_) * D2R);
    for (int r = 0; r < 4; r++) { m[r] = P[r] * c - P[8 + r] * s; m[4 + r] = P[4 + r]; m[8 + r] = P[r] * s + P[8 + r] * c; m[12 + r] = P[4 + r] * -camY_ + P[8 + r] * -D + P[12 + r]; }
}
// 화면의 한 점을 지나는 시선 (몸 기준 좌표)
void Engine::ray(float x, float y, V3& o, V3& d) {
    V3 e{0, camY_, camD_}, t{(x - ox_) / ppm_, (H - y - oy_) / ppm_, 0}; o = unview(e); d = norm(unview(t) - o);
}
void Engine::screen(V3 p, float& x, float& y) const {
    V3 q = view(p); float s = camD_ / std::max(.05f, camD_ - q.z); x = ox_ + q.x * s * ppm_; y = H - (oy_ + (camY_ + (q.y - camY_) * s) * ppm_);
}
// ───────── 화면 쪽으로 튀어나오기: 얼굴이 갈 자리를 정하고 거기에 맞춰 카메라와 크기를 바꾼다 ─────────
void Engine::fly(int kind, bool now) { if (now && !kind) { fly_ = 0; flyK = flyFrom = 0; if (film_) { film_ = 0; snap_ = true; if (act_ == A_FALL) act_ = A_NONE; } return; } if (kind == fly_) return; if (kind) flown_ = kind; fly_ = kind; flyT = 0; flyFrom = flyK; }
void Engine::settle() {
    ox_ = bx_; oy_ = by_; ppm_ = bp_; camD_ = baseD_; camY_ = baseY_; float k = flyK; if (k <= 0) return;
    const float FY = sh_->face.y, FZ = sh_->face.z; auto sc = [&](float D, float z) { return D / std::max(.05f, D - z); };
    float s0 = sc(baseD_, FZ), X0 = bx_, Y0 = by_ + (baseY_ + (FY - baseY_) * s0) * bp_;                // 서 있을 때 얼굴 자리 (왼쪽 아래 기준)
    float X1, Y1, P1, D1, E1, S = W > H ? H * .78f : std::min((float)W, H * .60f);
    if (flown_ == 1) { X1 = W * .5f; Y1 = H * (W > H ? .52f : .475f); P1 = 6.2f * std::min((float)W, H * .60f); D1 = 1.30f; E1 = 1.56f; }
    else { X1 = W * aimX_; Y1 = H * (1 - aimY_); P1 = 1.70f * S; D1 = 1.90f; E1 = 1.45f; }   // 허벅지까지 보이게 바짝
    float g = std::max(0.f, k), arc = 4 * g * std::max(0.f, 1 - g) * .10f * H;
    ppm_ = bp_ * std::pow(P1 / bp_, k); camD_ = mix(baseD_, D1, sat(k)); camY_ = mix(baseY_, E1, sat(k)); float X = mix(X0, X1, k), Y = mix(Y0, Y1, k) + arc;
    // 뽀뽀는 얼굴을 끝까지 따라가고, 가로막기는 버티고 선 자세의 얼굴 자리에 맞춰 둠 (따라가면 몸이 흔들리는 게 안 보임)
    V3 now = view(skin(B_Head, {0, FY, FZ})); if (flown_ == 2) now = mix(now, sh_->braced, .85f);
    V3 q = mix(V3{0, FY, FZ}, now, smooth(.08f, .55f, k)); float s = sc(camD_, q.z);
    ox_ = X - q.x * s * ppm_; oy_ = Y - (camY_ + (q.y - camY_) * s) * ppm_;
}
void Engine::clear() { glViewport(0, 0, W, H); glDisable(GL_SCISSOR_TEST); glClearColor(0, 0, 0, 0); glDepthMask(1); glClear(GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT); }
// ───────── 따로 둔 그림에 그려서 나눠 붙이기 ─────────
// page_: 0 그리는 곳, 1 옮겨 담는 곳, 2 색 그림, 3 색(계단 줄이기용), 4 깊이
typedef void (*RbMs)(GLenum, GLsizei, GLenum, GLsizei, GLsizei); typedef void (*TexMs)(GLenum, GLenum, GLenum, GLuint, GLint, GLsizei);
static RbMs rbMs = nullptr; static TexMs texMs = nullptr;
bool Engine::drawInto() {
    if (!gl) return false; const int S = 4;
    if (pageMs < 0) { const char* e = (const char*)glGetString(GL_EXTENSIONS); pageMs = 0; if (e && strstr(e, "GL_EXT_multisampled_render_to_texture")) { rbMs = (RbMs)eglGetProcAddress("glRenderbufferStorageMultisampleEXT"); texMs = (TexMs)eglGetProcAddress("glFramebufferTexture2DMultisampleEXT"); if (rbMs && texMs) pageMs = 1; } }   // 1: 폰 그래픽 칩이 타일 안에서 바로 합쳐 주는 빠른 길
    if (W != pageW || H != pageH) {
        if (page_[0]) freePage(); glGenFramebuffers(2, page_); glGenTextures(1, page_ + 2); glGenRenderbuffers(2, page_ + 3); pageW = W; pageH = H;
        glBindTexture(GL_TEXTURE_2D, page_[2]); glTexStorage2D(GL_TEXTURE_2D, 1, GL_RGBA8, W, H); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
        glBindRenderbuffer(GL_RENDERBUFFER, page_[4]); if (pageMs) rbMs(GL_RENDERBUFFER, S, GL_DEPTH24_STENCIL8, W, H); else glRenderbufferStorageMultisample(GL_RENDERBUFFER, S, GL_DEPTH24_STENCIL8, W, H);
        glBindFramebuffer(GL_FRAMEBUFFER, page_[0]); glFramebufferRenderbuffer(GL_FRAMEBUFFER, GL_DEPTH_STENCIL_ATTACHMENT, GL_RENDERBUFFER, page_[4]);
        if (pageMs) texMs(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, page_[2], 0, S);
        else { glBindRenderbuffer(GL_RENDERBUFFER, page_[3]); glRenderbufferStorageMultisample(GL_RENDERBUFFER, S, GL_RGBA8, W, H); glFramebufferRenderbuffer(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_RENDERBUFFER, page_[3]); glBindFramebuffer(GL_FRAMEBUFFER, page_[1]); glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, page_[2], 0); }
        glBindFramebuffer(GL_FRAMEBUFFER, page_[0]); if (glCheckFramebufferStatus(GL_FRAMEBUFFER) != GL_FRAMEBUFFER_COMPLETE) { glBindFramebuffer(GL_FRAMEBUFFER, 0); freePage(); if (pageMs) { pageMs = 0; return drawInto(); } LOGE("따로 둔 그림을 만들지 못함"); return false; } }
    glBindFramebuffer(GL_FRAMEBUFFER, page_[0]); draw(true); GLenum dep = GL_DEPTH_STENCIL_ATTACHMENT, col = GL_COLOR_ATTACHMENT0;
    if (!pageMs) { glBindFramebuffer(GL_READ_FRAMEBUFFER, page_[0]); glBindFramebuffer(GL_DRAW_FRAMEBUFFER, page_[1]); glBlitFramebuffer(0, 0, W, H, 0, 0, W, H, GL_COLOR_BUFFER_BIT, GL_NEAREST); glInvalidateFramebuffer(GL_READ_FRAMEBUFFER, 1, &col); glInvalidateFramebuffer(GL_READ_FRAMEBUFFER, 1, &dep); }
    else glInvalidateFramebuffer(GL_FRAMEBUFFER, 1, &dep);
    glBindFramebuffer(GL_FRAMEBUFFER, 0); return true;
}
void Engine::freePage() { glDeleteFramebuffers(2, page_); glDeleteTextures(1, page_ + 2); glDeleteRenderbuffers(2, page_ + 3); for (unsigned& u : page_) u = 0; pageW = pageH = 0; }
void Engine::paste(int w, int h, float x, float y, float sw, float sh) {
    glViewport(0, 0, w, h); glDisable(GL_SCISSOR_TEST); glClearColor(0, 0, 0, 0); glClear(GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT | GL_STENCIL_BUFFER_BIT); if (!gl || !page_[2]) return;
    glDisable(GL_BLEND); glDisable(GL_DEPTH_TEST); glDisable(GL_CULL_FACE); glUseProgram(quad); glBindVertexArray(qvao); glActiveTexture(GL_TEXTURE0); glBindTexture(GL_TEXTURE_2D, page_[2]);
    glUniform4f(qRect, -1, -1, 1, 1); glUniform1f(qA, 1); glUniform1i(qMode, 0); glUniform4f(qUV, x / pageW, (y + sh) / pageH, (x + sw) / pageW, y / pageH); glDrawArrays(GL_TRIANGLE_STRIP, 0, 4); glBindVertexArray(0); glEnable(GL_BLEND);
}
void Engine::head(float& x, float& y, float& r) { screen(skin(B_Head, {0, 1.63f, 0}), x, y); r = .16f * ppm_; }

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
    if (clear) { glClearColor(0, 0, 0, 0); } glDepthMask(1); glStencilMask(255); glClear((clear ? GL_COLOR_BUFFER_BIT : 0) | GL_DEPTH_BUFFER_BIT | GL_STENCIL_BUFFER_BIT);
    if (!gl) return;
    glEnable(GL_BLEND); glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
    auto rect = [&](float x, float y, float w, float h, const Sprite* s, float a) { // 왼쪽 위 기준 px
        glUniform4f(qRect, x / W * 2 - 1, 1 - (y + h) / H * 2, (x + w) / W * 2 - 1, 1 - y / H * 2); glUniform1f(qA, a); glUniform1i(qMode, s ? 0 : 1);
        if (s) { glUniform4f(qUV, s->u0, s->v0, s->u1, s->v1); glBindTexture(GL_TEXTURE_2D, s->t.id); } glDrawArrays(GL_TRIANGLE_STRIP, 0, 4);
    };
    glDisable(GL_DEPTH_TEST); glDisable(GL_CULL_FACE); glUseProgram(quad); glBindVertexArray(qvao); glActiveTexture(GL_TEXTURE0);
    if (spr[0].t.id && spr[0].a > 0) rect(spr[0].x, spr[0].y, spr[0].w, spr[0].h, &spr[0], spr[0].a);
    const bool film = film_ && !filmEnd; if (film) { filmBack(); glUseProgram(quad); glBindVertexArray(qvao); }
    if (shadow_ > 0 && !hidden_ && flyK < .5f && !film) {
        V3 a = view(pos[B_Foot_L]), b = view(pos[B_Foot_R]); float cx = (a.x + b.x) / 2, w = shadowW_ + std::fabs(a.x - b.x) * .5f, lift = sat(1 - std::max(0.f, std::min(a.y, b.y) - .13f) * 4) * (1 - grabW);
        if (lift > .01f) rect(ox_ + (cx - w) * ppm_, H - oy_ - .062f * ppm_, 2 * w * ppm_, .115f * ppm_, nullptr, shadow_ * lift);
    }
    if (!hidden_) {
    uploadMorph(cur);
    static thread_local float bm[BONE_COUNT * 12];
    for (int i = 0; i < BONE_COUNT; i++) {
        V3 X = rot(g[i], {1, 0, 0}), Y = rot(g[i], {0, 1, 0}), Z = rot(g[i], {0, 0, 1}), t = pos[i] - rot(g[i], rest[i]); float* o = bm + i * 12; if (i == B_Prop) { X = X * propK; Y = Y * propK; Z = Z * propK; t = pos[i]; }
        o[0] = X.x; o[1] = Y.x; o[2] = Z.x; o[3] = t.x; o[4] = X.y; o[5] = Y.y; o[6] = Z.y; o[7] = t.y; o[8] = X.z; o[9] = Y.z; o[10] = Z.z; o[11] = t.z;
    }
    glActiveTexture(GL_TEXTURE1); glBindTexture(GL_TEXTURE_2D, bones_); glTexSubImage2D(GL_TEXTURE_2D, 0, 0, 0, BONE_COUNT * 3, 1, GL_RGBA, GL_FLOAT, bm); glActiveTexture(GL_TEXTURE0);
    glUseProgram(prog); float vp[16]; matrices(vp); glUniformMatrix4fv(uVP, 1, 0, vp); V3 eye = unview(lens()); glUniform3f(uEye, eye.x, eye.y, eye.z); glUniform1f(uBlush, clamp(cur.blush, 0, 1)); glUniform1f(uDark, clamp(cur.dark, 0, 1)); glUniform4fv(uFace, 1, sh_->blush); glUniform1f(uBias, 0); glUniform1f(uFade, 1); { float k = film ? mix(1, .34f, smooth(1.6f, 9, len(cam_.c - view(pos[B_Spine])))) : 1; glUniform3f(uTint, tint_[0] * k, tint_[1] * k, tint_[2] * mix(1, k, .85f)); }
    int sb = 0; if (who_ == GEM) glGetIntegerv(GL_STENCIL_BITS, &sb); bool see = sb > 0; if (see) { glEnable(GL_STENCIL_TEST); glStencilMask(255); glStencilOp(GL_KEEP, GL_KEEP, GL_REPLACE); }   // 머리카락이 맨 앞인 곳을 표시해 둠
    glEnable(GL_DEPTH_TEST); glDepthFunc(GL_LEQUAL);
    float grow = clamp(.92f / (film ? cam_.f / std::max(.3f, len(cam_.c - view(skin(B_Head, sh_->face)))) : ppm_) - .0008f, 0, film ? .0040f : .0020f);           // 작게 띄워도 선이 1px 정도는 되게
    // 화면에서 1픽셀이 안 되는 차이면 가벼운 모양으로 그림
    const float px = film ? cam_.f / std::max(.12f, len(cam_.c - view(pos[B_Spine])) - .55f) : ppm_ * camD_ / std::max(.3f, camD_ - .25f); drawn_ = 0;
    auto pick = [&](const Mesh& m) { Mesh::Lod r{0, 0, m.ni}; for (auto& l : m.lod) if (l.err * px <= detail_) r = l; return r; };
    for (auto& m : mesh) {
        bool feet = m.name[0] == 'F' && m.name[1] == 'e';
        if (m.name == "Shoes" && !shoes_ && who_ != GEM) continue; if (feet && shoes_) continue; if (m.name[0] == 'S' && m.name[1] == 'e' && seatK < .5f) continue; if (m.name[0] == 'P' && m.name[1] == 'r' && propK < .01f) continue;
        if (see) glStencilFunc(GL_ALWAYS, m.name[0] == 'H' && m.name[4] == '_' ? 1 : m.name == "Outline_4" ? 1 : 0, 255);
        if (m.tex >= 0 && !tex[m.tex].id) { std::vector<uint8_t> raw; if (rd(texName[m.tex], raw)) tex[m.tex] = toGl(decode(raw, maxTex_)); glUseProgram(prog); }
        if (m.flags & F_BLEND) { glEnable(GL_BLEND); glDepthMask(0); } else { glDisable(GL_BLEND); glDepthMask(1); }
        if (m.flags & F_TWO) glDisable(GL_CULL_FACE); else glEnable(GL_CULL_FACE);
        glUniform1i(uMode, m.flags); glUniform4fv(uCol, 1, m.col); glUniform1f(uGrow, m.flags & F_LINE ? grow : 0);
        if (m.tex >= 0) glBindTexture(GL_TEXTURE_2D, tex[m.tex].id);
        glBindVertexArray(m.vao); if (!m.dbo) glVertexAttrib3f(5, 0, 0, 0);
        const Mesh::Lod l = pick(m); drawn_ += l.n / 3; glDrawElements(GL_TRIANGLES, l.n, GL_UNSIGNED_SHORT, (void*)((size_t)l.at * 2));
    }
    if (see) { // 앞머리에 가린 눈썹과 속눈썹을 은은하게 비쳐 보이게
        for (auto& m : mesh) if (m.tail > 0) { glStencilFunc(GL_EQUAL, 1, 255); glStencilOp(GL_KEEP, GL_KEEP, GL_KEEP); glEnable(GL_BLEND); glDepthMask(0); glEnable(GL_CULL_FACE); glUniform1i(uMode, (m.flags & ~F_FACE) | F_BLEND); glUniform4fv(uCol, 1, m.col); glUniform1f(uGrow, 0); glUniform1f(uBias, .052f); glUniform1f(uFade, .46f); glBindTexture(GL_TEXTURE_2D, tex[m.tex].id); glBindVertexArray(m.vao);
            const Mesh::Lod l = pick(m); glDrawElements(GL_TRIANGLES, m.tail, GL_UNSIGNED_SHORT, (void*)((size_t)(l.at + l.n - m.tail) * 2)); }
        glDisable(GL_STENCIL_TEST); }
    }
    glDepthMask(1); glEnable(GL_BLEND); glDisable(GL_DEPTH_TEST); glDisable(GL_CULL_FACE); glUseProgram(quad); glBindVertexArray(qvao);
    for (int k = 1; k < 4; k++) if (spr[k].t.id && spr[k].a > 0) rect(spr[k].x, spr[k].y, spr[k].w, spr[k].h, &spr[k], spr[k].a);
    filmFront(); glBindVertexArray(0);
}
