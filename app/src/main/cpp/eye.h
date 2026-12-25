// 화면 그림이 야한지 폰 안에서만 판별하는 작은 신경망 실행기 (MobileNetV2, NSFWJS 모델)
#pragma once
#include <cstdint>
#include <vector>

class Eye {
public:
    bool load(const std::vector<uint8_t>& d);
    // rgba 그림의 (x, y, w, h) 부분을 224x224 로 줄여서 판별. out: 그림, 야한 그림, 평범, 야한 사진, 아슬아슬
    void look(const uint8_t* rgba, int stride, int x, int y, int w, int h, float out[5]);
    void run(const float* rgb, float out[5]);        // 224*224*3, 0~1
    // 살색으로 보이는 점의 비율
    static float skin(const uint8_t* rgba, int stride, int x, int y, int w, int h);
    // 살색이 몰려 있는 네모 (x, y, 폭, 높이). 거의 없거나 화면 대부분이면 false
    static bool focus(const uint8_t* rgba, int stride, int W, int H, int box[4]);
    // 클로드짱이 서 있는 네모를 양옆 색으로 메워서 판별에서 뺌
    static void hide(uint8_t* rgba, int stride, int W, int H, int x0, int y0, int x1, int y1);
private:
    struct Layer { int dw, k, st, relu, res, ci, co; std::vector<float> w, b; };
    std::vector<Layer> L; std::vector<float> fw, fb; int fi = 0, fo = 0; float mul = 2, sub = 1; std::vector<float> A, B, K;
};
