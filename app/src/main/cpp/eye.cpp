#include "eye.h"
#include <algorithm>
#include <cmath>
#include <cstring>

typedef float v4 __attribute__((vector_size(16)));
static inline v4 ld(const float* p) { v4 r; memcpy(&r, p, 16); return r; }
static inline void st(float* p, v4 v) { memcpy(p, &v, 16); }
static inline v4 all(float f) { return v4{f, f, f, f}; }
static inline v4 lo(v4 a, v4 b) { return a < b ? a : b; }
static inline v4 hi(v4 a, v4 b) { return a > b ? a : b; }

bool Eye::load(const std::vector<uint8_t>& d) {
    if (d.size() < 18 || memcmp(d.data(), "EYE1", 4)) return false;
    const uint8_t* p = d.data() + 4, *end = d.data() + d.size(); uint16_t n[3]; memcpy(&mul, p, 4); memcpy(&sub, p + 4, 4); memcpy(n, p + 8, 6); p += 14; L.resize(n[0]);
    for (auto& l : L) {
        if (end - p < 16) return false; uint16_t c[2]; float q[2]; l.dw = p[0]; l.k = p[1] & 15; l.st = p[1] >> 4; l.relu = p[2]; l.res = p[3]; memcpy(c, p + 4, 4); memcpy(q, p + 8, 8); p += 16; l.ci = c[0]; l.co = c[1];
        size_t kk = l.k * l.k, m = kk * l.ci * (l.dw ? 1 : l.co); if ((size_t)(end - p) < m + l.co * 4) return false;
        int bl = (l.co + 7) / 8; auto val = [&](size_t i) { return p[i] * q[1] + q[0]; };
        if (l.dw) {
            l.w.assign(kk * bl * 8, 0); for (size_t i = 0; i < kk; i++) for (int c_ = 0; c_ < l.co; c_++) l.w[i * bl * 8 + c_] = val(i * l.ci + c_);
        }
        else { l.w.assign((size_t)bl * kk * l.ci * 8, 0); for (size_t i = 0; i < kk * l.ci; i++) for (int o = 0; o < l.co; o++) l.w[(size_t)(o / 8) * kk * l.ci * 8 + i * 8 + o % 8] = val(i * l.co + o); } // 출력 8개씩 묶어서 재배열
        p += m; l.b.assign(bl * 8, 0); memcpy(l.b.data(), p, l.co * 4); p += l.co * 4;
    }
    fi = n[1]; fo = n[2]; if ((size_t)(end - p) != (size_t)(fi * fo + fo) * 4) return false; fw.resize(fi * fo); fb.resize(fo); memcpy(fw.data(), p, fi * fo * 4); memcpy(fb.data(), p + fi * fo * 4, fo * 4); return true;
}

// 그림은 높이*너비*채널 순서, 채널은 8의 배수로 채워서 담는다
void Eye::run(const float* rgb, float out[5]) {
    int S = 224, C = 3, pad = 8; A.assign((size_t)S * S * pad, 0); for (int i = 0; i < S * S; i++) for (int c = 0; c < 3; c++) A[i * pad + c] = rgb[i * 3 + c] * mul - sub;
    std::vector<float> keep; int keepC = 0;
    for (size_t li = 0; li < L.size(); li++) {
        const Layer& l = L[li]; int s1 = (S + l.st - 1) / l.st, bl = (l.co + 7) / 8, p1 = bl * 8, tot = std::max(0, (s1 - 1) * l.st + l.k - S), pb = tot / 2; B.resize((size_t)s1 * s1 * p1);
        // 블록의 첫 층이면 입력을 기억해 둠 (끝에서 더할 것)
        if (!l.dw && l.k == 1 && l.relu && li + 2 < L.size() && L[li + 2].res) { keep = A; keepC = pad; }
        v4 six = all(6), zero = all(0);
        if (l.dw) {
            for (int y = 0; y < s1; y++) for (int x = 0; x < s1; x++) { float* o = &B[((size_t)y * s1 + x) * p1]; int y0 = y * l.st - pb, x0 = x * l.st - pb; const float* src[9]; const float* wt[9]; int n = 0;
                for (int j = 0; j < 3; j++) for (int i = 0; i < 3; i++) { int yy = y0 + j, xx = x0 + i; if (yy < 0 || xx < 0 || yy >= S || xx >= S) continue; src[n] = &A[((size_t)yy * S + xx) * pad]; wt[n++] = &l.w[(j * 3 + i) * p1]; }
                for (int c = 0; c < p1; c += 4) { v4 a = ld(&l.b[c]); for (int k = 0; k < n; k++) a += ld(src[k] + c) * ld(wt[k] + c); st(o + c, l.relu ? hi(zero, lo(six, a)) : a); } }
        } else {
            // 필요한 이웃을 한 줄로 모은 뒤 행렬 곱. 4픽셀 x 8채널씩
            int in = l.k * l.k * l.ci; const int R = 4; K.resize((size_t)R * in);
            for (int px = 0; px < s1 * s1; px += R) { int r = std::min(R, s1 * s1 - px); const float* q[R];
                for (int t = 0; t < r; t++) { int y = (px + t) / s1, x = (px + t) % s1; if (l.k == 1) { q[t] = &A[((size_t)(y * l.st) * S + x * l.st) * pad]; continue; }
                    float* d = &K[(size_t)t * in]; q[t] = d; for (int j = 0; j < l.k; j++) for (int i = 0; i < l.k; i++, d += l.ci) { int yy = y * l.st - pb + j, xx = x * l.st - pb + i; if (yy < 0 || xx < 0 || yy >= S || xx >= S) memset(d, 0, l.ci * 4); else memcpy(d, &A[((size_t)yy * S + xx) * pad], l.ci * 4); } }
                for (int t = r; t < R; t++) q[t] = q[0];
                for (int o = 0; o < bl; o++) { const float* w = &l.w[(size_t)o * in * 8]; v4 b0 = ld(&l.b[o * 8]), b1 = ld(&l.b[o * 8 + 4]), a[8] = {b0, b1, b0, b1, b0, b1, b0, b1};
                    for (int i = 0; i < in; i++, w += 8) { v4 w0 = ld(w), w1 = ld(w + 4), x0 = all(q[0][i]), x1 = all(q[1][i]), x2 = all(q[2][i]), x3 = all(q[3][i]); a[0] += x0 * w0; a[1] += x0 * w1; a[2] += x1 * w0; a[3] += x1 * w1; a[4] += x2 * w0; a[5] += x2 * w1; a[6] += x3 * w0; a[7] += x3 * w1; }
                    for (int t = 0; t < r; t++) { float* d = &B[(size_t)(px + t) * p1 + o * 8]; for (int h = 0; h < 2; h++) { v4 v = a[t * 2 + h]; st(d + h * 4, l.relu ? hi(zero, lo(six, v)) : v); } } } }
        }
        if (l.res && keepC == p1) for (size_t i = 0; i < B.size(); i += 4) st(&B[i], ld(&B[i]) + ld(&keep[i]));
        A.swap(B); S = s1; C = l.co; pad = p1;
    }
    std::vector<float> f(C, 0); for (int i = 0; i < S * S; i++) for (int c = 0; c < C; c++) f[c] += A[(size_t)i * pad + c]; float m = -1e9f, sum = 0; for (float& v : f) v /= S * S;
    for (int o = 0; o < fo && o < 5; o++) { float v = fb[o]; for (int i = 0; i < fi; i++) v += f[i] * fw[(size_t)i * fo + o]; out[o] = v; m = std::max(m, v); } for (int o = 0; o < 5; o++) sum += out[o] = std::exp(out[o] - m); for (int o = 0; o < 5; o++) out[o] /= sum;
}

void Eye::look(const uint8_t* px, int stride, int x, int y, int w, int h, float out[5]) {
    const int S = 224; std::vector<float> in(S * S * 3); // 넓게 평균 내며 줄임
    for (int j = 0; j < S; j++) { int y0 = y + j * h / S, y1 = std::max(y0 + 1, y + (j + 1) * h / S); for (int i = 0; i < S; i++) { int x0 = x + i * w / S, x1 = std::max(x0 + 1, x + (i + 1) * w / S); int s[3] = {}, n = (y1 - y0) * (x1 - x0);
        for (int b = y0; b < y1; b++) { const uint8_t* p = px + (size_t)b * stride + x0 * 4; for (int a = x0; a < x1; a++, p += 4) { s[0] += p[0]; s[1] += p[1]; s[2] += p[2]; } } for (int c = 0; c < 3; c++) in[(j * S + i) * 3 + c] = s[c] / (255.f * n); } }
    run(in.data(), out);
}

static inline bool fleshy(const uint8_t* p) { float r = p[0], g = p[1], c = p[2], cb = 128 - .1687f * r - .3313f * g + .5f * c, cr = 128 + .5f * r - .4187f * g - .0813f * c; return r > 70 && cr > 134 && cr < 175 && cb > 78 && cb < 128 && r > c; }
float Eye::skin(const uint8_t* px, int stride, int x, int y, int w, int h) {
    int n = 0, k = 0, st = std::max(2, w / 90); for (int b = y; b < y + h; b += st) { const uint8_t* p = px + (size_t)b * stride + x * 4; for (int a = 0; a < w; a += st, k++) if (fleshy(p + a * 4)) n++; }
    return k ? n / (float)k : 0;
}
bool Eye::focus(const uint8_t* px, int stride, int W, int H, int box[4]) {
    int st = std::max(2, std::min(W, H) / 90), gw = W / st, gh = H / st, n = 0; std::vector<int> cx(gw), cy(gh);
    for (int y = 0; y < gh; y++) for (int x = 0; x < gw; x++) if (fleshy(px + (size_t)(y * st) * stride + x * st * 4)) { cx[x]++; cy[y]++; n++; }
    if (n < gw * gh * .02f) return false;
    auto span = [&](const std::vector<int>& c, int& a, int& b) { int m = 0, i = 0, cut = n / 20; while (i < (int)c.size() && (m += c[i]) < cut) i++; a = i; m = 0; i = (int)c.size() - 1; while (i > a && (m += c[i]) < cut) i--; b = i + 1; }; // 양 끝 5% 는 버림
    int x0, x1, y0, y1; span(cx, x0, x1); span(cy, y0, y1); int mx = (x1 - x0) * 12 / 100 + 2, my = (y1 - y0) * 12 / 100 + 2; x0 = std::max(0, x0 - mx); x1 = std::min(gw, x1 + mx); y0 = std::max(0, y0 - my); y1 = std::min(gh, y1 + my);
    int w = (x1 - x0) * st, h = (y1 - y0) * st; if (w < W / 6 || h < H / 12 || (float)w * h > .62f * W * H) return false; box[0] = x0 * st; box[1] = y0 * st; box[2] = w; box[3] = h; return true;
}
void Eye::hide(uint8_t* px, int stride, int W, int H, int x0, int y0, int x1, int y1) {
    y0 = std::max(0, y0); y1 = std::min(H, y1); int a = std::max(0, x0), b = std::min(W, x1); if (b <= a) return;
    for (int y = y0; y < y1; y++) { uint8_t* p = px + (size_t)y * stride; const uint8_t *l = a > 0 ? p + (a - 1) * 4 : b < W ? p + b * 4 : nullptr, *r = b < W ? p + b * 4 : l; if (!l) return; uint8_t c0[3] = {l[0], l[1], l[2]}, c1[3] = {r[0], r[1], r[2]}; for (int x = a; x < b; x++) for (int c = 0; c < 3; c++) p[x * 4 + c] = (c0[c] * (b - x) + c1[c] * (x - a)) / (b - a); }
}
