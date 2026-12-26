// 판별기 확인: eye_test <eye.dat> [-w] [-f] [-b] <그림...>   -w: 야한 부분 찾기, -f: 뒤집어서, -b: 화면으로 보고 앱이 살피는 곳마다, -g rate.dat: 그림 등급(전체, 15금, 18금)
#include "../app/src/main/cpp/eye.h"
#include <algorithm>
#include <chrono>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <fstream>
#include <iterator>
#define STB_IMAGE_IMPLEMENTATION
#include "../app/src/main/cpp/stb_image.h"
// 살필 곳만 골라서 네모로 (-p 폭 높이)
static int places(int w, int h) { std::vector<uint8_t> p((size_t)w * h * 4); while (fread(p.data(), 1, p.size(), stdin) == p.size()) { int b[4 * 24]; auto t = std::chrono::steady_clock::now(); int n = Eye::plan(p.data(), w * 4, w, h, b, 24); fprintf(stderr, "%.1fms ", std::chrono::duration<double, std::milli>(std::chrono::steady_clock::now() - t).count()); fwrite(&n, 4, 1, stdout); fwrite(b, 16, n, stdout); fflush(stdout); } return 0; }
// 이어지는 화면 그림들(-r 폭 높이, 표준 입력으로 RGBA)을 앱과 똑같은 순서로 살펴서 결과를 이진수로 내보냄: 개수, 그리고 네모마다 x y 폭 높이 점수 노골 뜻벡터
static int screens(const Eye& e, int w, int h) {
    std::vector<uint8_t> p((size_t)w * h * 4); while (fread(p.data(), 1, p.size(), stdin) == p.size()) { int b[4 * 24], n = Eye::plan(p.data(), w * 4, w, h, b, 24); fwrite(&n, 4, 1, stdout); for (int i = 0; i < n; i++) { Eye::Look o; e.look(p.data(), w * 4, b[i * 4], b[i * 4 + 1], b[i * 4 + 2], b[i * 4 + 3], false, 1e9f, o); fwrite(b + i * 4, 4, 4, stdout); fwrite(&o.score, 4, 2, stdout); fwrite(o.e, 4, Eye::DIM, stdout); } fflush(stdout); } return 0;
}
int main(int c, char** v) {
    auto read = [](const char* f) { std::ifstream i(f, std::ios::binary); return std::vector<uint8_t>(std::istreambuf_iterator<char>(i), {}); }; std::vector<uint8_t> d = read(v[1]); Eye e; bool rate = false; bool quick = !(c > 2 && !strcmp(v[2], "-32")); if (!e.load(d, quick)) return puts("모델 읽기 실패"), 1; fprintf(stderr, "%s\n", e.fast() ? "빠른 쪽" : "보통"); bool where = false, bx = false, flip = false; if (c > 4 && !strcmp(v[2], "-p")) return places(atoi(v[3]), atoi(v[4])); if (c > 4 && !strcmp(v[2], "-r")) return screens(e, atoi(v[3]), atoi(v[4]));
    for (int k = 2; k < c; k++) { if (!strcmp(v[k], "-g") && k + 1 < c) { if (!(rate = e.loadRate(read(v[++k])))) return puts("등급 신경망 읽기 실패"), 1; continue; } if (v[k][0] == '-') { where |= v[k][1] == 'w'; bx |= v[k][1] == 'b'; flip |= v[k][1] == 'f'; continue; } int w, h, n; uint8_t* p = stbi_load(v[k], &w, &h, &n, 4); if (!p) continue; if (rate) { float o[3]; auto t = std::chrono::steady_clock::now(); e.rate(p, w * 4, 0, 0, w, h, o); printf("%s %.3f %.3f %.3f %.0fms\n", v[k], o[0], o[1], o[2], std::chrono::duration<double, std::milli>(std::chrono::steady_clock::now() - t).count()); stbi_image_free(p); continue; } int b[4 * 24] = {0, 0, w, h}, m = 1; if (bx) m = Eye::plan(p, w * 4, w, h, b, 24);
        for (int q = 0; q < m; q++) { Eye::Look o; auto t = std::chrono::steady_clock::now(); e.look(p, w * 4, b[q * 4], b[q * 4 + 1], b[q * 4 + 2], b[q * 4 + 3], flip, where ? -1e9f : 1e9f, o); printf("%s %.3f %.3f %d %d %d %d %.0fms\n", v[k], std::max(o.score, o.art), o.hot, o.box[0], o.box[1], o.box[2], o.box[3], std::chrono::duration<double, std::milli>(std::chrono::steady_clock::now() - t).count()); } stbi_image_free(p); }
}
