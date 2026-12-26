// 작은 비전 트랜스포머(PE-Core-Tiny, 224x224) 실행기. 숫자 형식 F 만 바꿔서 두 번 컴파일한다: float, 그리고 되는 폰에서는 절반 정밀도(__fp16)
// 계산의 거의 전부가 '행렬 곱' 하나라서, 4줄 x 벡터 4개씩 곱하는 작은 커널 하나로 다 처리한다
// 주의: std 의 틀(vector, min 따위)을 쓰지 않는다. 쓰면 새 명령어로 컴파일된 쪽이 다른 파일과 합쳐져서, 옛날 폰에서 앱이 죽을 수 있다
#include "eye.h"
#include <cstdlib>
#include <cstring>

#include <chrono>
#include <cstdio>
namespace {
static double TT[12]; static double nw() { return std::chrono::duration<double, std::milli>(std::chrono::steady_clock::now().time_since_epoch()).count(); }
static double t0_; 
#define TIC t0_ = nw();
#define TOC(i) { double z = nw(); TT[i] += z - t0_; t0_ = z; }
#ifndef EYE_V
#define EYE_V 16      // 벡터 하나의 바이트 수
#endif
typedef EYE_F F;
constexpr int VL = EYE_V / sizeof(F), PW = VL * 4;  // 벡터 한 개의 칸 수, 묶음 하나의 너비
typedef F V __attribute__((vector_size(EYE_V)));
typedef float v4 __attribute__((vector_size(16)));
typedef int i4 __attribute__((vector_size(16)));
template <class T, class P> inline T ld(const P* p) { T v; memcpy(&v, p, sizeof v); return v; }
template <class T, class P> inline void st(P* p, T v) { memcpy(p, &v, sizeof v); }

template <class A, class B> inline A mn(A a, B b) { return b < a ? b : a; }
template <class A, class B> inline A mx(A a, B b) { return b > a ? b : a; }
template <class T> struct Buf { // 0 으로 채운 배열
    T* p = nullptr; size_t n = 0; Buf() {} explicit Buf(size_t m) { make(m); } Buf(const Buf&) = delete; void operator=(const Buf&) = delete; ~Buf() { free(p); }
    void make(size_t m) { free(p); p = (T*)calloc(m + 16, sizeof(T)); n = m; } T* data() { return p; } const T* data() const { return p; } T& operator[](size_t i) { return p[i]; } const T& operator[](size_t i) const { return p[i]; } };
typedef float Vf __attribute__((vector_size(EYE_V / sizeof(F) * 4)));
// 벡터 넷을 보통 정밀도 자리에 더함
inline void add(float* o, V a, V b, V c, V d) { st(o, ld<Vf>(o) + __builtin_convertvector(a, Vf)); st(o + VL, ld<Vf>(o + VL) + __builtin_convertvector(b, Vf)); st(o + VL * 2, ld<Vf>(o + VL * 2) + __builtin_convertvector(c, Vf)); st(o + VL * 3, ld<Vf>(o + VL * 3) + __builtin_convertvector(d, Vf)); }
struct Lin { int in = 0, out = 0, pn = 0; Buf<F> w, b; };   // w: [묶음][in][PW]

// Y[n][묶음*PW] = X[n][in] * W + b.  sx, sy 는 한 줄의 칸 수. in 은 VL 의 배수(모자라면 0 으로 채워 둠)
// 절반 정밀도로 길게 더하면 작은 값이 깎여 나가서, step 번마다 보통 정밀도 자리로 옮겨 담는다. O: 결과를 담을 형식
#if EYE_V == 16 && defined(EYE_HALF)
#define SPL(v, l) __builtin_shufflevector(v, v, l, l, l, l, l, l, l, l)
#define MORE STEP(4) STEP(5) STEP(6) STEP(7)
#elif EYE_V == 16
#define SPL(v, l) __builtin_shufflevector(v, v, l, l, l, l)
#define MORE
#else // 컴퓨터에서 많이 돌려 볼 때 (넓은 벡터)
#define SPL(v, l) (V{} + v[l])
#define MORE for (int l = 4; l < VL; l++) STEP(l)
#endif
#define ROW(r, l) a##r##0 += q0 * SPL(k##r, l); a##r##1 += q1 * SPL(k##r, l); a##r##2 += q2 * SPL(k##r, l); a##r##3 += q3 * SPL(k##r, l);
#define STEP(l) { V q0 = ld<V>(w), q1 = ld<V>(w + VL), q2 = ld<V>(w + VL * 2), q3 = ld<V>(w + VL * 3); w += PW; ROW(0, l) ROW(1, l) ROW(2, l) ROW(3, l) }
template <class O> void mul(int n, int in, int pn, const F* X, int sx, const F* W, const F* B, O* Y, int sy, int step) {
    float acc[4][PW]; for (int p = 0; p < pn; p++) { const F* w0 = W + (size_t)p * in * PW; const F* b = B ? B + p * PW : nullptr;
        for (int r = 0; r < n; r += 4) { int m = mn(4, n - r); const F *x0 = X + (size_t)r * sx, *x1 = x0 + (m > 1 ? sx : 0), *x2 = x0 + (m > 2 ? sx * 2 : 0), *x3 = x0 + (m > 3 ? sx * 3 : 0), *w = w0;
            for (int q = 0; q < 4; q++) for (int c = 0; c < PW; c++) acc[q][c] = b ? (float)b[c] : 0;
            for (int i = 0; i < in;) { V z{}, a00 = z, a01 = z, a02 = z, a03 = z, a10 = z, a11 = z, a12 = z, a13 = z, a20 = z, a21 = z, a22 = z, a23 = z, a30 = z, a31 = z, a32 = z, a33 = z; int e = mn(in, i + step);
                for (; i < e; i += VL) { V k0 = ld<V>(x0 + i), k1 = ld<V>(x1 + i), k2 = ld<V>(x2 + i), k3 = ld<V>(x3 + i); STEP(0) STEP(1) STEP(2) STEP(3) MORE }
                add(acc[0], a00, a01, a02, a03); add(acc[1], a10, a11, a12, a13); add(acc[2], a20, a21, a22, a23); add(acc[3], a30, a31, a32, a33); }
            for (int q = 0; q < m; q++) { O* y = Y + (size_t)(r + q) * sy + p * PW; for (int c = 0; c < PW; c++) y[c] = (O)acc[q][c]; } } }
}
constexpr int LONG = sizeof(F) < 4 ? 64 : 1 << 20, SHORT = sizeof(F) < 4 ? 16 : 1 << 20;
void run(const Lin& l, int n, const F* X, int sx, F* Y, int sy) { mul(n, l.in, l.pn, X, sx, l.w.data(), l.b.data(), Y, sy, LONG); }
// K[n][d] 를 뒤집어서 묶음 순서로 (Q * K^T 용)
void packT(const F* M, int s, int n, int d, F* W, int pn) { for (int p = 0; p < pn; p++) for (int j = 0; j < PW; j++) { int o = p * PW + j; F* w = W + (size_t)p * d * PW + j; const F* m = M + (size_t)o * s; if (o < n) for (int i = 0; i < d; i++) w[i * PW] = m[i]; else for (int i = 0; i < d; i++) w[i * PW] = 0; } }
// V[n][d] 를 묶음 순서로. 줄 수를 n8 로 맞춤 (남는 줄은 처음부터 0)
void packV(const F* M, int s, int n, int n8, int d, F* W, int pn) { for (int p = 0; p < pn; p++) for (int i = 0; i < n; i++) memcpy(W + ((size_t)p * n8 + i) * PW, M + (size_t)i * s + p * PW, mn(PW, d - p * PW) * sizeof(F)); }
inline v4 vexp(v4 x) { // e^x. 오차 1e-6 정도
    v4 z{}; x = x < z - 87.f ? z - 87.f : x; v4 f = x * 1.44269504f; i4 n = __builtin_convertvector(f + (f < z ? z - .5f : z + .5f), i4); v4 r = x - __builtin_convertvector(n, v4) * .693147181f;
    v4 y = z + 1.f / 720; y = y * r + 1.f / 120; y = y * r + 1.f / 24; y = y * r + 1.f / 6; y = y * r + .5f; y = y * r + 1.f; y = y * r + 1.f; i4 e = (n + 127) << 23; v4 s; memcpy(&s, &e, 16); return y * s;
}
template <class T> void softmax(T* a, int n) {
    float m = -1e9f; for (int i = 0; i < n; i++) m = mx(m, (float)a[i]); float q[256], s = 0; int n4 = (n + 3) & ~3; for (int i = 0; i < n4; i++) q[i] = i < n ? (float)a[i] - m : -87.f;
    for (int i = 0; i < n4; i += 4) { v4 v = vexp(ld<v4>(q + i)); st(q + i, v); } for (int i = 0; i < n; i++) s += q[i]; s = 1 / s; for (int i = 0; i < n; i++) a[i] = (T)(q[i] * s);
}
void gelu(F* a, int n) {
    static const float C[10] = {7.655612e-06f, 6.381476f, -16.96579f, 40.08718f, -72.36924f, 98.01077f, -95.80935f, 63.10644f, -24.79933f, 4.357699f};
    float t[64]; for (int i = 0; i < n; i += 64) { int m = mn(64, n - i); for (int k = 0; k < m; k++) t[k] = (float)a[i + k]; for (int k = m; k < 64; k++) t[k] = 0;
        for (int k = 0; k < 64; k += 4) { v4 z{}, x = ld<v4>(t + k), u = x * x * .0625f, r = z + C[9]; i4 big = u > z + 1.f; for (int j = 8; j >= 0; j--) r = r * u + C[j]; r = x * .5f + r; st(t + k, big ? (x > z ? x : z) : r); }
        for (int k = 0; k < m; k++) a[i + k] = (F)t[k]; }
}
struct Norm { Buf<float> w, b; };
void norm(const Norm& l, const F* X, F* Y, int n, int c) {
    float t[512]; for (int r = 0; r < n; r++, X += c, Y += c) { float m = 0, v = 0; for (int i = 0; i < c; i++) m += t[i] = (float)X[i]; m /= c; for (int i = 0; i < c; i++) { t[i] -= m; v += t[i] * t[i]; } v = 1 / __builtin_sqrtf(v / c + 1e-5f); for (int i = 0; i < c; i++) Y[i] = (F)(t[i] * v * l.w[i] + l.b[i]); }
}

struct Net : EyeNet { ~Net() { const char* nm[12] = {"준비", "patch", "norm", "qkv+proj", "rope", "pack", "attn mul", "softmax", "fc1", "gelu", "fc2", "pool"}; double a = 0; for (double v : TT) a += v; for (int i = 0; i < 12; i++) fprintf(stderr, "%s %.1f%%  ", nm[i], TT[i] / a * 100); fprintf(stderr, "\n합 %.1fms\n", a); delete[] bl; }
    int D, N, heads, hid, G, E, dep, ph; Lin patch, head, pq, pkv, pproj, pf1, pf2; Buf<float> cls, pos, rope, latent; Norm pre, post, pn;
    struct Block { Norm n1, n2; Lin qkv, proj, f1, f2; }; Block* bl = nullptr;

    const uint8_t *p, *end; bool bad = false;
    template <class T> void get(T* o, size_t n) { if (bad || (size_t)(end - p) < n * sizeof(T)) { bad = true; return; } memcpy(o, p, n * sizeof(T)); p += n * sizeof(T); }
    void vec(Buf<float>& v, size_t n) { v.make(n); get(v.data(), n); }
    void nrm(Norm& n) { vec(n.w, D); vec(n.b, D); }
    void lin(Lin& l) { uint16_t h[3] = {}; get(h, 3); l.out = h[0]; l.in = h[1]; if (bad) return; Buf<float> s, b; vec(s, l.out); size_t m = (size_t)l.out * l.in; if ((size_t)(end - p) < m) { bad = true; return; } const int8_t* q = (const int8_t*)p; p += m; if (h[2]) vec(b, l.out);
        l.pn = (l.out + PW - 1) / PW; l.w.make((size_t)l.pn * PW * l.in); for (int o = 0; o < l.out; o++) for (int i = 0; i < l.in; i++) l.w[((size_t)(o / PW) * l.in + i) * PW + o % PW] = (F)(q[(size_t)o * l.in + i] * s[o]); if (h[2]) { l.b.make(l.pn * PW); for (int o = 0; o < l.out; o++) l.b[o] = (F)b[o]; } }

    bool load(const uint8_t* d, size_t n) override {
        p = d; end = d + n; uint16_t h[7]; get(h, 7); if (bad) return false; D = h[0]; dep = h[1]; heads = h[2]; hid = h[3]; G = h[4]; E = h[5]; ph = h[6]; N = G * G + 1; if (D > 512 || N > 256 || dep > 64 || heads < 1 || ph < 1) return false;
        lin(patch); vec(cls, D); vec(pos, (size_t)N * D); vec(rope, (size_t)(N - 1) * (D / heads) * 2); nrm(pre); bl = new Block[dep]; for (int i = 0; i < dep; i++) { Block& b = bl[i]; nrm(b.n1); lin(b.qkv); lin(b.proj); nrm(b.n2); lin(b.f1); lin(b.f2); }
        nrm(post); vec(latent, D); lin(pq); lin(pkv); lin(pproj); nrm(pn); lin(pf1); lin(pf2); lin(head); used = p - d; return !bad;
    }

    // rgb: [G*G][16*16*3] 로 잘라 놓은 -1~1 값. e: 뜻 벡터(E칸, 길이 1). near(e) 가 참이면 칸마다의 뜻 벡터도 tok 에 채움(G*G*E)
    bool run(const float* rgb, float* e, float* tok, bool (*near)(void*, const float*), void* arg) override {
        TIC const int d = D / heads, ps = 768, NP = (N + PW - 1) / PW * PW, N8 = (N + VL - 1) / VL * VL; Buf<float> L((size_t)N * NP); Buf<F> in((size_t)(N - 1) * ps), x((size_t)N * D), t((size_t)N * D), q((size_t)N * D * 3), h((size_t)N * hid), A((size_t)N * NP), kp((size_t)NP * d), vp((size_t)N8 * ((d + PW - 1) / PW * PW)), y((size_t)N * ((d + PW - 1) / PW * PW));
        for (size_t i = 0; i < in.n; i++) in[i] = (F)rgb[i]; TOC(0) ::run(patch, N - 1, in.data(), ps, x.data() + D, D); TOC(1)
        for (int i = 0; i < D; i++) x[i] = (F)cls[i]; for (size_t i = 0; i < x.n; i++) x[i] = (F)((float)x[i] + pos[i]); norm(pre, x.data(), x.data(), N, D);
        for (int l = 0; l < dep; l++) { const Block& b = bl[l];
            TOC(0) norm(b.n1, x.data(), t.data(), N, D); TOC(2) ::run(b.qkv, N, t.data(), D, q.data(), D * 3); TOC(3) float sc = 1 / __builtin_sqrtf((float)d);
            for (int k = 0; k < heads; k++) {
                F *Q = &q[k * d], *K = &q[D + k * d], *Vv = &q[D * 2 + k * d]; int S = D * 3;
                for (int r = 1; r < N; r++) { const float *s = &rope[(size_t)(r - 1) * d * 2], *c = s + d; for (F* z : {Q + (size_t)r * S, K + (size_t)r * S}) for (int i = 0; i < d; i += 2) { float a = (float)z[i], g = (float)z[i + 1]; z[i] = (F)(a * c[i] - g * s[i]); z[i + 1] = (F)(g * c[i + 1] + a * s[i + 1]); } }
                for (int r = 0; r < N; r++) for (int i = 0; i < d; i++) Q[(size_t)r * S + i] = (F)((float)Q[(size_t)r * S + i] * sc);
                TOC(4) packT(K, S, N, d, kp.data(), NP / PW); TOC(5) mul(N, d, NP / PW, Q, S, kp.data(), nullptr, L.data(), NP, SHORT); TOC(6) for (int r = 0; r < N; r++) { float* a = &L[(size_t)r * NP]; softmax(a, N); F* o = &A[(size_t)r * NP]; for (int i = 0; i < N; i++) o[i] = (F)a[i]; }
                TOC(7) int vn = (d + PW - 1) / PW; packV(Vv, S, N, N8, d, vp.data(), vn); mul(N, N8, vn, A.data(), NP, vp.data(), nullptr, y.data(), vn * PW, LONG); TOC(6) for (int r = 0; r < N; r++) memcpy(&t[(size_t)r * D + k * d], &y[(size_t)r * vn * PW], d * sizeof(F));
            }
            TOC(5) ::run(b.proj, N, t.data(), D, q.data(), D); TOC(3) for (size_t i = 0; i < x.n; i++) x[i] += q[i];
            norm(b.n2, x.data(), t.data(), N, D); TOC(2) ::run(b.f1, N, t.data(), D, h.data(), hid); TOC(8) gelu(h.data(), N * hid); TOC(9) ::run(b.f2, N, h.data(), hid, t.data(), D); TOC(10) for (size_t i = 0; i < x.n; i++) x[i] += t[i];
        }
        norm(post, x.data(), x.data(), N, D);
        // 전체를 하나로 모으기
        Buf<F> lq(D), lt(D), kv((size_t)N * D * 2); for (int i = 0; i < D; i++) lt[i] = (F)latent[i]; ::run(pq, 1, lt.data(), D, lq.data(), D); ::run(pkv, N, x.data(), D, kv.data(), D * 2); const int d2 = D / ph; float sc = 1 / __builtin_sqrtf((float)d2);
        for (int k = 0; k < ph; k++) { Buf<F> a(N); for (int r = 0; r < N; r++) { float s = 0; for (int i = 0; i < d2; i++) s += (float)lq[k * d2 + i] * (float)kv[(size_t)r * D * 2 + k * d2 + i]; a[r] = (F)(s * sc); } softmax(a.data(), N); float o[256] = {}; for (int r = 0; r < N; r++) for (int i = 0; i < d2; i++) o[i] += (float)a[r] * (float)kv[(size_t)r * D * 2 + D + k * d2 + i]; for (int i = 0; i < d2; i++) lt[k * d2 + i] = (F)o[i]; }
        tail(lt.data(), D, 1, e); TOC(11) if (!tok || !near(arg, e)) return false;
        { Buf<F> v((size_t)(N - 1) * D); for (int r = 1; r < N; r++) memcpy(&v[(size_t)(r - 1) * D], &kv[(size_t)r * D * 2 + D], D * sizeof(F)); tail(v.data(), D, N - 1, tok); } return true;
    }
    void tail(const F* v, int s, int n, float* e) {
        Buf<F> a((size_t)n * D), b((size_t)n * D), h((size_t)n * hid), o((size_t)n * E); ::run(pproj, n, v, s, a.data(), D); norm(pn, a.data(), b.data(), n, D); ::run(pf1, n, b.data(), D, h.data(), hid); gelu(h.data(), n * hid); ::run(pf2, n, h.data(), hid, b.data(), D); for (size_t i = 0; i < a.n; i++) a[i] += b[i]; ::run(head, n, a.data(), D, o.data(), E);
        for (int r = 0; r < n; r++) { float m = 0; for (int i = 0; i < E; i++) { float z = (float)o[(size_t)r * E + i]; m += z * z; } m = 1 / __builtin_sqrtf(m + 1e-12f); for (int i = 0; i < E; i++) e[(size_t)r * E + i] = (float)o[(size_t)r * E + i] * m; }
    }
};
}
EyeNet* EYE_MAKE() { return new Net; }
