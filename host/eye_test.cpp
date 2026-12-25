// 판별기 확인: eye_test <eye.dat> <그림...>  (그림은 PNG/JPEG)
#include "../app/src/main/cpp/eye.h"
#include <chrono>
#include <cstdio>
#include <fstream>
#include <iterator>
#define STB_IMAGE_IMPLEMENTATION
#include "../app/src/main/cpp/stb_image.h"
int main(int c, char** v) {
    std::ifstream i(v[1], std::ios::binary); std::vector<uint8_t> d(std::istreambuf_iterator<char>(i), {}); Eye e; if (!e.load(d)) return puts("모델 읽기 실패"), 1;
    for (int k = 2; k < c; k++) { int w, h, n; uint8_t* p = stbi_load(v[k], &w, &h, &n, 4); if (!p) continue; float o[5]; auto t = std::chrono::steady_clock::now(); e.look(p, w * 4, 0, 0, w, h, o); printf("%s %.5f %.5f %.5f %.5f %.5f  %.0fms\n", v[k], o[0], o[1], o[2], o[3], o[4], std::chrono::duration<double, std::milli>(std::chrono::steady_clock::now() - t).count()); stbi_image_free(p); }
}
