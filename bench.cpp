// ARM 에서 곱셈 핵심부가 얼마나 나오는지
#define EYE_F __fp16
#define EYE_HALF
#define EYE_MAKE makeB
#include "eye_core.h"
#include <arm_neon.h>
static double nws() { return std::chrono::duration<double>(std::chrono::steady_clock::now().time_since_epoch()).count(); }
EyeNet::~EyeNet() {}
template <int KIND> static double peak() { // 서로 기대지 않는 fmla 만
    float16x8_t a[20]; for (auto& v : a) v = vdupq_n_f16(.1f); float16x8_t w = vdupq_n_f16(.5f), k = vdupq_n_f16(.3f); double t = nws(); const int R = 4000000;
    float16x8_t a0=a[0],a1=a[1],a2=a[2],a3=a[3],a4=a[4],a5=a[5],a6=a[6],a7=a[7],a8=a[8],a9=a[9],aa=a[10],ab=a[11],ac=a[12],ad=a[13],ae=a[14],af=a[15];
    for (int i = 0; i < R; i++) {
        #define Q(x) if (KIND) x = vfmaq_laneq_f16(x, w, k, 3); else x = vfmaq_f16(x, w, k);
        Q(a0)Q(a1)Q(a2)Q(a3)Q(a4)Q(a5)Q(a6)Q(a7)Q(a8)Q(a9)Q(aa)Q(ab)Q(ac)Q(ad)Q(ae)Q(af)
        asm volatile("" : "+w"(a0), "+w"(a1), "+w"(a2), "+w"(a3), "+w"(a4), "+w"(a5), "+w"(a6), "+w"(a7)); asm volatile("" : "+w"(a8), "+w"(a9), "+w"(aa), "+w"(ab), "+w"(ac), "+w"(ad), "+w"(ae), "+w"(af));
    }
    t = nws() - t; volatile float s = vgetq_lane_f16(a0, 0) + vgetq_lane_f16(af, 1); (void)s; return R * 16.0 * 8 / t / 1e9;
}
int main() {
    printf("최고 속도: 벡터 %.1f, 칸 지정 %.1f GMAC/s\n", peak<0>(), peak<1>());
    struct { int n, in, pn, step; } S[] = {{197, 192, 18, 64}, {197, 192, 24, 64}, {197, 768, 6, 64}, {197, 64, 7, 16}, {197, 192, 24, 1 << 20}, {197, 768, 6, 1 << 20}};
    for (auto& s : S) { Buf<F> X((size_t)s.n * s.in), W((size_t)s.in * s.pn * PW), Y((size_t)s.n * s.pn * PW); for (size_t i = 0; i < X.n; i++) X[i] = (F)((i * 7 % 13) * .01f); for (size_t i = 0; i < W.n; i++) W[i] = (F)((i * 5 % 11) * .01f - .05f); double t = nws(); int R = 60; for (int k = 0; k < R; k++) mul(s.n, s.in, s.pn, X.data(), s.in, W.data(), nullptr, Y.data(), s.pn * PW, s.step); t = nws() - t; printf("n=%d in=%d 폭=%d step=%d: %.1f GMAC/s\n", s.n, s.in, s.pn * PW, s.step, (double)R * s.n * s.in * s.pn * PW / t / 1e9); }
}
