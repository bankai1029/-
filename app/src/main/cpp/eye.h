// 화면 그림이 야한지 폰 안에서만 판별. 그림의 '뜻'을 숫자로 바꾸는 작은 신경망(PE-Core-Tiny)에 뜻이 적힌 문장들을 대어 본다
#pragma once
#include <atomic>
#include <cstddef>
#include <cstdint>
#include <memory>
#include <vector>

struct EyeNet { virtual ~EyeNet(); size_t used = 0; virtual bool load(const uint8_t* d, size_t n) = 0; virtual bool run(const float* rgb, float* e, float* tok, bool (*near)(void*, const float*), void* arg) = 0; };
struct RateNet { virtual ~RateNet(); virtual bool load(const uint8_t* d, size_t n) = 0; virtual void run(const float* rgb, float* o) = 0; };

class Eye {
public:
    static constexpr int DIM = 512, G = 14;
    struct Look { float score = -99, hot = -99, art = -99, e[DIM]; int box[4]; };    // score: 야한 정도(0 이면 반반), hot: 0 보다 크면 살짝이 아니라 노골적인 쪽, art: 노골적인 만화나 애니 그림만 보는 기준의 점수(눈금은 score 와 같음), box: 야한 부분
    static constexpr float DOUBT = -4;                                  // art 가 이만큼은 돼야 의심해 볼 만함. 평범한 그림은 칸 열여섯에 하나쯤 넘음
    bool load(const std::vector<uint8_t>& d, bool quick = true);        // quick: 되는 기기면 빠른 명령어로
    bool fast() const { return fast_; }
    // 애니 그림의 등급을 매기는 신경망(rate.dat). load 다음에 부름
    bool loadRate(const std::vector<uint8_t>& d);
    // 이 부분이 18금 그림일 확률. 등급 신경망이 없으면 -1. all: 전체, 15금, 18금
    float rate(const uint8_t* rgba, int stride, int x, int y, int w, int h, float* all = nullptr) const;
    // rgba 그림의 (x, y, w, h) 부분을 살핌. 점수가 need 를 넘거나 그림 기준이 의심하면 어느 부분이 야한지도 찾음. flip: 좌우를 뒤집어서. 여러 스레드에서 동시에 불러도 됨
    void look(const uint8_t* rgba, int stride, int x, int y, int w, int h, bool flip, float need, Look& o) const;
    // 그림 전용 기준을 이만큼 후하게(+) 또는 깐깐하게(-)
    void lean(float v) { lean_ = v; }
    // 같은 그림을 조금 다르게 잘라 본 것인지. 1 이면 똑같음. 그림체가 같으면 뜻도 비슷해지므로, 흔한 방향들은 빼고 잼
    float same(const float* a, const float* b) const;
    // 화면에서 사진이나 영상처럼 보이는 네모들을 큰 것부터. out: x, y, 폭, 높이 순서
    static int boxes(const uint8_t* rgba, int stride, int W, int H, int* out, int max);
    // 살펴볼 곳을 중요한 순서로: 사진처럼 보이는 네모들, 화면 전체, 겹치는 정사각형들
    static int plan(const uint8_t* rgba, int stride, int W, int H, int* out, int max);
    // 클로드짱이 서 있는 네모를 양옆 색으로 메워서 판별에서 뺌
    static void hide(uint8_t* rgba, int stride, int W, int H, int x0, int y0, int x1, int y1);
private:
    float judge(const float* e, float* hot = nullptr, float* art = nullptr) const;
    std::atomic<float> lean_{0};
    std::unique_ptr<RateNet> rate_; std::unique_ptr<EyeNet> net; int nh = 0, nm = 0, ns = 0; bool fast_ = false; std::vector<float> T, w, mu, wd, base, axes; float k0 = 1, k1 = 0, kd = 0;   // w: 사진 위주로 맞춘 보정값, wd: 노골적인 그림만 보는 기준, base 와 axes: 그림들의 평균과 흔한 방향
};

// 화면이 바뀐 곳을 기억해서, 바뀐 곳만 다시 보게 함
class Scene {
public:
    static constexpr int GX = 18, GY = 40;
    float see(const uint8_t* rgba, int stride, int W, int H);            // 지금 화면을 칸칸이 요약하고, 마지막으로 다 살핀 화면과 다른 칸의 비율을 돌려줌
    float jump = 1;                                                      // 바로 앞에 see 로 본 화면과 다른 칸의 비율
    float peek(const uint8_t* rgba, int stride, int W, int H) const;     // see 로 본 화면에서 얼마나 바뀌었는지만 봄
    float moved(int x, int y, int w, int h) const;                       // 이 네모 안에서 바뀐 칸의 비율
    float dark() const;                                                  // 새까만 칸의 비율 (캡처를 막은 앱은 새까맣게 나옴)
    void keep();                                                         // 지금 화면은 다 살펴봄
    void forget() { has = false; }
private:
    uint8_t cur[GX * GY * 3] = {}, old[GX * GY * 3] = {}, diff[GX * GY] = {}; bool has = false; int W_ = 1, H_ = 1;
};
