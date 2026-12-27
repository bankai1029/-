// 폰이 버벅여도 몸이 튕기지 않는지 확인. 화면 없이 계산만 함: lag_test <chara 폴더>
#include "../app/src/main/cpp/engine.h"
#include <cmath>
#include <cstdio>
#include <fstream>
#include <iterator>

int main(int argc, char** argv) {
    std::string dir = argc > 1 ? argv[1] : "app/src/main/assets/chara"; int bad = 0;
    auto make = [&](Engine& e, unsigned seed) {
        if (!e.load([&](const std::string& f, std::vector<uint8_t>& o) { std::ifstream i(dir + "/" + f, std::ios::binary); if (!i) return false; o.assign(std::istreambuf_iterator<char>(i), {}); return true; }, dir.find("gem") != std::string::npos ? GEM : CLAUDE)) { fprintf(stderr, "모델을 못 읽음\n"); exit(2); }
        e.resize(420, 640); e.place(210, 24, 330); e.seed(seed); for (int k = 0; k < 40; k++) e.update(1 / 30.f);
    };
    // 간격 하나로 계속 돌리기 + 잠깐만 버벅이기. 동작마다, 그리고 시선·들기까지
    for (float dt : {.034f, .05f, .08f, .12f, .15f, .2f, .28f, .45f, .8f}) for (int once = 0; once < 2; once++) {
        float nod = 0, move = 0; Engine e; make(e, 3);
        for (int act = 0; act < A_COUNT; act++) {
            e.play(act); e.look(act % 2 ? 30 : 390, 180, act % 3 ? 1 : 0); if (act % 5 == 4) { e.grab(true); e.shove(act % 2 ? 900 : -900, 200); }
            int n = (int)std::ceil(3.f / dt); if (once) n = 45;
            for (int k = 0; k < n; k++) { float d = !once ? dt : k % 15 < 3 ? dt : 1 / 30.f; e.update(d); float hx, hy, hr; e.head(hx, hy, hr); nod = std::max(nod, e.nod()); if (!(std::fabs(hx) < 1e5f)) move = 1e9f; else move = std::max(move, std::fabs(hx - 210)); if (k == n / 2) { e.shove(0, 0); e.grab(false); } }
        }
        bool ok = nod < 30 && move < 70; bad += !ok; printf("%s 간격 %.3f초: 고개 최대 %.1f도, 머리가 옆으로 벗어난 거리 최대 %.0fpx %s\n", once ? "가끔 버벅임" : "계속 느림  ", dt, nod, move, ok ? "" : "← 튐");
    }
    puts(bad ? "느린 화면에서 튀는 곳이 있음" : "느린 화면에서도 튀지 않음"); return bad ? 1 : 0;
}
