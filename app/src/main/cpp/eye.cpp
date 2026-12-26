#define EYE_F float
#define EYE_MAKE makeEye32
#define EYE_RATE makeRate32
#include "eye_core.h"
#include <algorithm>
#include <cmath>
EyeNet::~EyeNet() {}
RateNet::~RateNet() {}
#if defined(__aarch64__) && defined(__linux__)
#include <sys/auxv.h>
EyeNet* makeEyeFast(); RateNet* makeRateFast();
static bool canFast() { unsigned long c = getauxval(16 /*AT_HWCAP*/); return (c >> 9 & 1) && (c >> 10 & 1); } // FPHP, ASIMDHP
#elif defined(__x86_64__) && defined(EYE_X86_FAST)
EyeNet* makeEyeFast(); RateNet* makeRateFast();
static bool canFast() { return __builtin_cpu_supports("avx2") && __builtin_cpu_supports("fma"); }
#elif defined(EYE_TEST16)
EyeNet* makeEyeFast(); RateNet* makeRateFast();
static bool canFast() { return true; }
#else
static EyeNet* makeEyeFast() { return nullptr; }
static RateNet* makeRateFast() { return nullptr; }
static bool canFast() { return false; }
#endif

bool Eye::load(const std::vector<uint8_t>& d, bool quick) {
    if (d.size() < 32 || memcmp(d.data(), "EYE3", 4)) return false;
    fast_ = quick && canFast(); net.reset(fast_ ? makeEyeFast() : makeEye32()); if (!net->load(d.data() + 4, d.size() - 4)) return false;
    const uint8_t *p = d.data() + 4 + net->used, *end = d.data() + d.size(); uint16_t n[3]; if (end - p < 6) return false; memcpy(n, p, 6); p += 6; nh = n[0]; nm = n[1]; ns = n[2]; size_t all = nh + nm + ns; if ((size_t)(end - p) < all * 4 + all * DIM + (DIM * 3 + 3) * 4 + 2) return false;
    std::vector<float> s(all); memcpy(s.data(), p, all * 4); p += all * 4; T.resize(all * DIM); for (size_t i = 0; i < all; i++) for (int k = 0; k < DIM; k++) T[i * DIM + k] = (int8_t)p[i * DIM + k] * s[i]; p += all * DIM;
    w.resize(DIM); mu.resize(DIM); memcpy(w.data(), p, DIM * 4); memcpy(mu.data(), p + DIM * 4, DIM * 4); memcpy(&k0, p + DIM * 8, 4); memcpy(&k1, p + DIM * 8 + 4, 4); p += DIM * 8 + 8; wd.resize(DIM); memcpy(wd.data(), p, DIM * 4); memcpy(&kd, p + DIM * 4, 4); p += DIM * 4 + 4;
    memcpy(n, p, 2); p += 2; if ((size_t)(end - p) != (size_t)(n[0] + 1) * DIM * 4) return false; base.resize(DIM); axes.resize((size_t)n[0] * DIM); memcpy(base.data(), p, DIM * 4); memcpy(axes.data(), p + DIM * 4, axes.size() * 4); return true;
}

bool Eye::loadRate(const std::vector<uint8_t>& d) { rate_.reset(fast_ ? makeRateFast() : makeRate32()); if (rate_->load(d.data(), d.size())) return true; rate_.reset(); return false; }

float Eye::rate(const uint8_t* px, int stride, int x, int y, int w_, int h_, float* all) const {
    if (!rate_) return -1; const int S = 384; std::vector<float> in((size_t)S * S * 3), row; float o[3];
    // 이 신경망이 배울 때와 똑같이 줄임(가운데로 갈수록 무거운 세모꼴 평균). 줄이는 법이 다르면 등급이 꽤 달라짐
    struct Taps { std::vector<int> a, n; std::vector<float> w; int m; }; auto taps = [&](int n) { Taps t; float k = (float)n / S, r = std::max(k, 1.f); t.m = (int)std::ceil(r) * 2 + 1; t.a.resize(S); t.n.resize(S); t.w.assign((size_t)S * t.m, 0); for (int i = 0; i < S; i++) { float c = (i + .5f) * k, sum = 0; int a = std::max(0, (int)(c - r + .5f)), b = std::min(n, (int)(c + r + .5f)); b = std::min(std::max(b, a + 1), a + t.m); float* w = &t.w[(size_t)i * t.m]; for (int q = a; q < b; q++) sum += w[q - a] = std::max(0.f, 1 - std::fabs((q + .5f - c) / r)); if (sum <= 0) sum = w[0] = 1; for (int q = 0; q < b - a; q++) w[q] /= sum; t.a[i] = a; t.n[i] = b - a; } return t; };
    Taps tx = taps(w_), ty = taps(h_); row.resize((size_t)h_ * S * 3);
    for (int j = 0; j < h_; j++) { const uint8_t* p = px + (size_t)(y + j) * stride + (size_t)x * 4; float* t = &row[(size_t)j * S * 3]; for (int i = 0; i < S; i++, t += 3) { const uint8_t* q = p + (size_t)tx.a[i] * 4; const float* w = &tx.w[(size_t)i * tx.m]; float s0 = 0, s1 = 0, s2 = 0; for (int k = 0; k < tx.n[i]; k++, q += 4) { s0 += q[0] * w[k]; s1 += q[1] * w[k]; s2 += q[2] * w[k]; } t[0] = s0; t[1] = s1; t[2] = s2; } }
    for (int j = 0; j < S; j++) { float* t = &in[(size_t)j * S * 3]; for (int i = 0; i < S * 3; i++) t[i] = -1; for (int k = 0; k < ty.n[j]; k++) { const float *q = &row[(size_t)(ty.a[j] + k) * S * 3], w = ty.w[(size_t)j * ty.m + k] / 127.5f; for (int i = 0; i < S * 3; i++) t[i] += q[i] * w; } }
    rate_->run(in.data(), o); if (all) for (int i = 0; i < 3; i++) all[i] = o[i]; return o[2];
}

float Eye::same(const float* a, const float* b) const {
    float x[DIM], y[DIM], xy = 0, xx = 0, yy = 0; auto bare = [&](const float* s, float* o) { for (int k = 0; k < DIM; k++) o[k] = s[k] - base[k]; for (size_t i = 0; i < axes.size(); i += DIM) { const float* u = &axes[i]; float d = 0; for (int k = 0; k < DIM; k++) d += o[k] * u[k]; for (int k = 0; k < DIM; k++) o[k] -= d * u[k]; } };
    bare(a, x); bare(b, y); for (int k = 0; k < DIM; k++) { xy += x[k] * y[k]; xx += x[k] * x[k]; yy += y[k] * y[k]; } return xy / std::sqrt(std::max(1e-12f, xx * yy));
}

float Eye::judge(const float* e, float* hot, float* art) const {
    auto lse = [&](int a, int b) { float v[256], m = -1e9f, s = 0; for (int i = a; i < b; i++) { float z = 0; const float* t = &T[(size_t)i * DIM]; for (int k = 0; k < DIM; k++) z += e[k] * t[k]; m = std::max(m, v[i - a] = z * 100); } for (int i = 0; i < b - a; i++) s += std::exp(v[i] - m); return m + std::log(s); };
    float h = lse(0, nh), m = lse(nh, nh + nm), n = lse(nh + nm, nh + nm + ns), hi = std::max(h, m), r = 0; for (int k = 0; k < DIM; k++) r += (e[k] - mu[k]) * w[k]; if (hot) *hot = h - m;
    // 노골적인 만화나 애니 그림은 따로 맞춘 기준으로 봄. 사진 위주로 맞춘 앞의 기준은 그림체만 보고도 평범한 쪽으로 여김
    if (art) { float a = kd + lean_; for (int k = 0; k < DIM; k++) a += e[k] * wd[k]; *art = a; }
    return (hi + std::log(std::exp(h - hi) + std::exp(m - hi)) - n) * k0 + r + k1;
}

void Eye::look(const uint8_t* px, int stride, int x, int y, int w_, int h_, bool flip, float need, Look& o) const {
    const int S = G * 16; std::vector<float> in(S * S * 3), tok((size_t)G * G * DIM); // 넓게 평균 내며 224x224 로 줄이고, 16x16 조각 순서로 담음
    for (int j = 0; j < S; j++) { int y0 = y + j * h_ / S, y1 = std::max(y0 + 1, y + (j + 1) * h_ / S); for (int i = 0; i < S; i++) { int x0 = x + i * w_ / S, x1 = std::max(x0 + 1, x + (i + 1) * w_ / S), s[3] = {}, n = (y1 - y0) * (x1 - x0), t = flip ? S - 1 - i : i;
        for (int b = y0; b < y1; b++) { const uint8_t* p = px + (size_t)b * stride + x0 * 4; for (int a = x0; a < x1; a++, p += 4) { s[0] += p[0]; s[1] += p[1]; s[2] += p[2]; } } float* q = &in[((size_t)(j / 16 * G + t / 16) * 256 + (j % 16) * 16 + t % 16) * 3]; for (int c = 0; c < 3; c++) q[c] = s[c] / (127.5f * n) - 1; } }
    o.box[0] = x; o.box[1] = y; o.box[2] = w_; o.box[3] = h_; struct Ask { const Eye* me; Look* o; float need; } ask{this, &o, need}; if (!net->run(in.data(), o.e, tok.data(), [](void* a, const float* e) { auto* q = (Ask*)a; q->o->score = q->me->judge(e, &q->o->hot, &q->o->art); return q->need < 1e8f && (q->o->score > q->need || q->o->art > DOUBT); }, &ask)) return;
    // 칸마다 따로 물어봐서 야한 쪽 칸들이 모인 네모를 찾음 (양끝 10% 는 버림)
    float v[G * G], m = -1e9f, sum = 0, cx[G] = {}, cy[G] = {}; for (int i = 0; i < G * G; i++) m = std::max(m, v[i] = judge(&tok[(size_t)i * DIM])); for (int i = 0; i < G * G; i++) { float k = std::max(0.f, v[i] - m + 6); k *= k; cx[flip ? G - 1 - i % G : i % G] += k; cy[i / G] += k; sum += k; }
    auto span = [&](const float* c, int& a, int& b) { float t = 0; a = 0; while (a < G - 1 && (t += c[a]) < sum * .1f) a++; t = 0; b = G - 1; while (b > a && (t += c[b]) < sum * .1f) b--; }; int a, b, c, d; span(cx, a, b); span(cy, c, d); o.box[0] = x + a * w_ / G; o.box[2] = (b + 1 - a) * w_ / G; o.box[1] = y + c * h_ / G; o.box[3] = (d + 1 - c) * h_ / G;
}

// ───────── 바뀐 곳 찾기 ─────────
void Scene::keep() { memcpy(old, cur, sizeof cur); memset(diff, 0, sizeof diff); has = true; }
float Scene::dark() const { int n = 0, a = GX * GY / 16, b = GX * GY - a; for (int i = a; i < b; i++) n += cur[i * 3] < 2 && cur[i * 3 + 1] < 2 && cur[i * 3 + 2] < 2; return (float)n / (b - a); }
float Scene::see(const uint8_t* px, int stride, int W, int H) {
    if (W != W_ || H != H_) { has = false; W_ = W; H_ = H; } int gx = W < H ? GX : GY, gy = W < H ? GY : GX, n = 0, z = 0; const int K = 5;
    for (int j = 0; j < gy; j++) for (int i = 0; i < gx; i++) { int s[3] = {}; for (int b = 0; b < K; b++) for (int a = 0; a < K; a++) { const uint8_t* p = px + (size_t)((j * K + b) * 2 + 1) * H / (gy * K * 2) * stride + (size_t)((i * K + a) * 2 + 1) * W / (gx * K * 2) * 4; for (int c = 0; c < 3; c++) s[c] += p[c]; }
        uint8_t* q = cur + (j * gx + i) * 3; const uint8_t* o = old + (j * gx + i) * 3; int d = 0, e = 0; for (int c = 0; c < 3; c++) { int v = s[c] / (K * K); e = std::max(e, std::abs(q[c] - v)); q[c] = v; d = std::max(d, std::abs(v - o[c])); } n += diff[j * gx + i] = !has || d > 9; z += e > 9; }
    jump = has ? (float)z / (gx * gy) : 1; return (float)n / (gx * gy);
}
float Scene::peek(const uint8_t* px, int stride, int W, int H) const { if (W != W_ || H != H_) return 1; Scene t; t.W_ = W; t.H_ = H; memcpy(t.old, cur, sizeof cur); t.has = true; return t.see(px, stride, W, H); }
float Scene::moved(int x, int y, int w, int h) const {
    int gx = W_ < H_ ? GX : GY, gy = W_ < H_ ? GY : GX, x0 = x * gx / W_, x1 = std::min(gx, ((x + w) * gx + W_ - 1) / W_), y0 = y * gy / H_, y1 = std::min(gy, ((y + h) * gy + H_ - 1) / H_), n = 0, m = 0; for (int j = y0; j < y1; j++) for (int i = x0; i < x1; i++) { n += diff[j * gx + i]; m++; } return m ? (float)n / m : 0;
}

// 한 줄(또는 한 칸 폭의 세로줄)이 통째로 같은 색이면 거기서 자르고, 남은 덩어리를 다시 자름
namespace {
struct Cut { std::vector<uint8_t> b; int W, H; std::vector<int> out;
    void go(int x0, int y0, int x1, int y1, int depth, bool hz, bool tried) {
        int n = hz ? y1 - y0 : x1 - x0, m = hz ? x1 - x0 : y1 - y0; if (n <= 0 || m <= 0) return; std::vector<uint8_t> lo(n * 3, 255), hi(n * 3, 0);
        if (hz) for (int i = 0; i < n; i++) { const uint8_t* p = &b[((size_t)(y0 + i) * W + x0) * 3]; for (int k = 0; k < m; k += 2) for (int c = 0; c < 3; c++) { uint8_t v = p[k * 3 + c]; lo[i * 3 + c] = std::min(lo[i * 3 + c], v); hi[i * 3 + c] = std::max(hi[i * 3 + c], v); } }
        else for (int k = 0; k < m; k += 2) { const uint8_t* p = &b[((size_t)(y0 + k) * W + x0) * 3]; for (int i = 0; i < n * 3; i++) { lo[i] = std::min(lo[i], p[i]); hi[i] = std::max(hi[i], p[i]); } }
        std::vector<int> r; for (int i = 0; i < n; i++) { bool flat = hi[i * 3] - lo[i * 3] < 16 && hi[i * 3 + 1] - lo[i * 3 + 1] < 16 && hi[i * 3 + 2] - lo[i * 3 + 2] < 16; if (flat) continue; if (!r.empty() && i - r.back() < 2) r.back() = i + 1; else { r.push_back(i); r.push_back(i + 1); } } // 2칸(4px) 이상 벌어져야 자름
        bool whole = r.size() == 2 && r[0] <= 1 && r[1] >= n - 1; if ((whole && tried) || !depth) { out.insert(out.end(), {x0, y0, x1, y1}); return; }
        for (size_t i = 0; i < r.size(); i += 2) { if (r[i + 1] - r[i] < (hz ? 24 : 36)) continue; if (hz) go(x0, y0 + r[i], x1, y0 + r[i + 1], depth - !whole, false, whole); else go(x0 + r[i], y0, x0 + r[i + 1], y1, depth - !whole, true, whole); }
    } };
}
// 넓게 깔린 단색(바탕색)을 알아내고, 바탕이 아닌 것으로 꽉 찬 덩어리를 찾음. 글자는 사이사이로 바탕이 비쳐서 걸러짐
static void blobs(const Cut& c, std::vector<int>& out) {
    const int W = c.W, H = c.H, B = 4, gw = W / B, gh = H / B; static thread_local std::vector<int> cnt; cnt.assign(1 << 18, 0); auto id = [](const uint8_t* p) { return p[0] >> 2 << 12 | p[1] >> 2 << 6 | p[2] >> 2; };
    for (int y = 0; y + 1 < H; y++) { const uint8_t *p = &c.b[(size_t)y * W * 3], *q = p + W * 3; for (int x = 0; x + 1 < W; x++, p += 3, q += 3) if (p[0] == p[3] && p[1] == p[4] && p[2] == p[5] && p[0] == q[0] && p[1] == q[1] && p[2] == q[2]) cnt[id(p)]++; }
    int bg[5], n = 0; for (int k = 0; k < 5; k++) { int m = std::max_element(cnt.begin(), cnt.end()) - cnt.begin(); if (cnt[m] < W * H / 40) break; bg[n++] = m; cnt[m] = 0; } if (!n) return;
    std::vector<uint8_t> s(gw * gh); std::vector<int> st; auto far = [&](const uint8_t* p) { for (int k = 0; k < n; k++) if (std::abs(p[0] - ((bg[k] >> 12) * 4 + 2)) < 7 && std::abs(p[1] - ((bg[k] >> 6 & 63) * 4 + 2)) < 7 && std::abs(p[2] - ((bg[k] & 63) * 4 + 2)) < 7) return 0; return 1; };
    for (int y = 0; y < gh; y++) for (int x = 0; x < gw; x++) { int m = 0; for (int b = 0; b < B; b++) { const uint8_t* p = &c.b[((size_t)(y * B + b) * W + x * B) * 3]; for (int a = 0; a < B; a++) m += far(p + a * 3); } s[y * gw + x] = m >= 13; }
    for (int k = 0; k < gw * gh; k++) if (s[k] == 1) { int x0 = gw, x1 = 0, y0 = gh, y1 = 0, m = 0; st.assign(1, k); s[k] = 2; while (!st.empty()) { int q = st.back(), x = q % gw, y = q / gw; st.pop_back(); m++; x0 = std::min(x0, x); x1 = std::max(x1, x); y0 = std::min(y0, y); y1 = std::max(y1, y); auto go = [&](int r) { if (s[r] == 1) { s[r] = 2; st.push_back(r); } }; if (x) go(q - 1); if (x + 1 < gw) go(q + 1); if (y) go(q - gw); if (y + 1 < gh) go(q + gw); }
        if (m > (x1 + 1 - x0) * (y1 + 1 - y0) * .35f) out.insert(out.end(), {std::max(0, x0 * B - 1), std::max(0, y0 * B - 1), std::min(W, (x1 + 1) * B + 1), std::min(H, (y1 + 1) * B + 1)}); }
}
int Eye::boxes(const uint8_t* px, int stride, int W, int H, int* o, int max) {
    Cut c; c.W = W / 2; c.H = H / 2; c.b.resize((size_t)c.W * c.H * 3); for (int y = 0; y < c.H; y++) { const uint8_t* p = px + (size_t)y * 2 * stride; uint8_t* q = &c.b[(size_t)y * c.W * 3]; for (int x = 0; x < c.W; x++) { q[x * 3] = p[x * 8]; q[x * 3 + 1] = p[x * 8 + 1]; q[x * 3 + 2] = p[x * 8 + 2]; } }
    blobs(c, c.out); c.go(0, 0, c.W, c.H, 6, true, false); struct R { int a, x, y, w, h; }; std::vector<R> r; float s = std::min(c.W, c.H), l = std::max(c.W, c.H);
    for (size_t i = 0; i < c.out.size(); i += 4) { int x = c.out[i], y = c.out[i + 1], w = c.out[i + 2] - x, h = c.out[i + 3] - y; if (std::min(w, h) < s * .16f || w * h < s * l * .02f) continue; bool dup = false; for (auto& q : r) { float ix = std::min(x + w, (q.x + q.w) / 2) - std::max(x, q.x / 2), iy = std::min(y + h, (q.y + q.h) / 2) - std::max(y, q.y / 2), a = std::max(0.f, ix) * std::max(0.f, iy); dup |= a > .75f * (w * h + q.a - a); } if (!dup) r.push_back({w * h, x * 2, y * 2, w * 2, h * 2}); }
    std::sort(r.begin(), r.end(), [](const R& a, const R& b) { return a.a > b.a; }); int n = std::min<int>(max, r.size()); for (int i = 0; i < n; i++) { o[i * 4] = r[i].x; o[i * 4 + 1] = r[i].y; o[i * 4 + 2] = r[i].w; o[i * 4 + 3] = r[i].h; } return n;
}

int Eye::plan(const uint8_t* px, int stride, int W, int H, int* o, int max) {
    int b[4 * 20], nb = boxes(px, stride, W, H, b, 20), n = 0; auto put = [&](int x, int y, int w, int h) { if (n >= max) return; for (int i = 0; i < n; i++) { const int* q = o + i * 4; float ix = std::min(x + w, q[0] + q[2]) - std::max(x, q[0]), iy = std::min(y + h, q[1] + q[3]) - std::max(y, q[1]), a = std::max(0.f, ix) * std::max(0.f, iy); if (a > .8f * ((float)w * h + (float)q[2] * q[3] - a)) return; } int* q = o + n++ * 4; q[0] = x; q[1] = y; q[2] = w; q[3] = h; };
    int s = std::min(W, H), l = std::max(W, H), m = std::max(1, (int)std::ceil((float)l / s + .3f)); auto sq = [&](int i) { int a = m == 1 ? 0 : (l - s) * i / (m - 1); W < H ? put(0, a, s, s) : put(a, 0, s, s); }; auto box = [&](int i) { if (i < nb) put(b[i * 4], b[i * 4 + 1], b[i * 4 + 2], b[i * 4 + 3]); };
    box(0); put(0, 0, W, H); box(1); sq(m / 2); box(2); box(3); for (int i = 0; i < m; i++) if (i != m / 2) sq(i); for (int i = 4; i < nb; i++) box(i); return n;
}

void Eye::hide(uint8_t* px, int stride, int W, int H, int x0, int y0, int x1, int y1) {
    y0 = std::max(0, y0); y1 = std::min(H, y1); int a = std::max(0, x0), b = std::min(W, x1); if (b <= a) return;
    for (int y = y0; y < y1; y++) { uint8_t* p = px + (size_t)y * stride; const uint8_t *l = a > 0 ? p + (a - 1) * 4 : b < W ? p + b * 4 : nullptr, *r = b < W ? p + b * 4 : l; if (!l) return; uint8_t c0[3] = {l[0], l[1], l[2]}, c1[3] = {r[0], r[1], r[2]}; for (int x = a; x < b; x++) for (int c = 0; c < 3; c++) p[x * 4 + c] = (c0[c] * (b - x) + c1[c] * (x - a)) / (b - a); }
}
