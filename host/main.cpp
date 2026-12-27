// 데스크톱에서 같은 엔진을 돌려 그림으로 확인하는 도구
// 사용: chara <assets/chara 또는 assets/gem> <out.png|frames-dir> <스크립트...>
//   스크립트 단어: size W H | place X Y PPM | bg R G B | cols N | step S (S초 진행) | shot | film N FPS | reveal | cut (투명 PNG) | act N | mood N S T | look X Y S | pat X | unpat | grab | drop | shove X Y | shoes 0/1 | say 모음열 | sleep 0/1 | morph i v | seed N | energy E
#include "../app/src/main/cpp/engine.h"
#include <EGL/egl.h>
#include <EGL/eglext.h>
#include <GLES3/gl3.h>
#include <chrono>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <fstream>
#include <iterator>
#define STB_IMAGE_WRITE_IMPLEMENTATION
#include "stb_image_write.h"

int main(int argc, char** argv) {
    std::string dir = argv[1], out = argv[2];
    auto gpd = (PFNEGLGETPLATFORMDISPLAYEXTPROC)eglGetProcAddress("eglGetPlatformDisplayEXT");
    EGLDisplay d = gpd ? gpd(0x31DD /*SURFACELESS_MESA*/, EGL_DEFAULT_DISPLAY, nullptr) : eglGetDisplay(EGL_DEFAULT_DISPLAY);
    EGLint a, b; if (!eglInitialize(d, &a, &b)) { fprintf(stderr, "egl init 실패\n"); return 1; } eglBindAPI(EGL_OPENGL_ES_API);
    EGLint ca[] = {EGL_RENDERABLE_TYPE, EGL_OPENGL_ES3_BIT_KHR, EGL_SURFACE_TYPE, EGL_PBUFFER_BIT, EGL_NONE}; EGLConfig cf; EGLint n = 0; eglChooseConfig(d, ca, &cf, 1, &n);
    EGLint xa[] = {EGL_CONTEXT_CLIENT_VERSION, 3, EGL_NONE}; EGLContext cx = eglCreateContext(d, n ? cf : nullptr, EGL_NO_CONTEXT, xa); eglMakeCurrent(d, EGL_NO_SURFACE, EGL_NO_SURFACE, cx);
    Engine e; if (!e.load([&](const std::string& f, std::vector<uint8_t>& o) { std::ifstream i(dir + "/" + f, std::ios::binary); if (!i) return false; o.assign(std::istreambuf_iterator<char>(i), {}); return true; }, dir.find("gem") != std::string::npos ? GEM : CLAUDE)) return 1;
    int W = 420, H = 640, cols = 6; float bg[3] = {.875f, .89f, .918f}, ox = 210, oy = 24, ppm = 330; std::vector<std::vector<uint8_t>> shots; e.glInit(4096);
    unsigned fbo[2] = {}, rb[4] = {}; auto target = [&] {
        if (fbo[0]) { glDeleteFramebuffers(2, fbo); glDeleteRenderbuffers(3, rb); } glGenFramebuffers(2, fbo); glGenRenderbuffers(3, rb);
        for (int i = 0; i < 2; i++) { glBindFramebuffer(GL_FRAMEBUFFER, fbo[i]); glBindRenderbuffer(GL_RENDERBUFFER, rb[i]); if (i) glRenderbufferStorage(GL_RENDERBUFFER, GL_RGBA8, W, H); else glRenderbufferStorageMultisample(GL_RENDERBUFFER, 4, GL_RGBA8, W, H); glFramebufferRenderbuffer(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_RENDERBUFFER, rb[i]);
            if (!i) { glBindRenderbuffer(GL_RENDERBUFFER, rb[2]); glRenderbufferStorageMultisample(GL_RENDERBUFFER, 4, GL_DEPTH24_STENCIL8, W, H); glFramebufferRenderbuffer(GL_FRAMEBUFFER, GL_DEPTH_STENCIL_ATTACHMENT, GL_RENDERBUFFER, rb[2]); } } };
    auto grab = [&] { e.resize(W, H); e.place(ox, oy, ppm); glBindFramebuffer(GL_FRAMEBUFFER, fbo[0]); glColorMask(1, 1, 1, 1); e.draw(true); glBindFramebuffer(GL_READ_FRAMEBUFFER, fbo[0]); glBindFramebuffer(GL_DRAW_FRAMEBUFFER, fbo[1]); glBlitFramebuffer(0, 0, W, H, 0, 0, W, H, GL_COLOR_BUFFER_BIT, GL_NEAREST);
        glBindFramebuffer(GL_FRAMEBUFFER, fbo[1]); std::vector<uint8_t> p(W * H * 4), o(W * H * 3); glReadPixels(0, 0, W, H, GL_RGBA, GL_UNSIGNED_BYTE, p.data());
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) for (int c = 0; c < 3; c++) { const uint8_t* q = &p[((H - 1 - y) * W + x) * 4]; float v = q[c] + (255 - q[3]) * bg[c]; o[(y * W + x) * 3 + c] = (uint8_t)std::min(255.f, v + .5f); } return o; };
    auto step = [&](float s) { e.resize(W, H); e.place(ox, oy, ppm); for (float t = 0; t < s - 1e-4f; t += 1 / 30.f) e.update(std::min(1 / 30.f, s - t)); };
    target(); int filmN = 0; auto num = [&](int& i) { return (float)atof(argv[++i]); };
    for (int i = 3; i < argc; i++) { std::string c = argv[i];
        if (c == "size") { W = num(i); H = num(i); target(); } else if (c == "place") { ox = num(i); oy = num(i); ppm = num(i); } else if (c == "bg") { for (float& v : bg) v = num(i); } else if (c == "cols") cols = num(i);
        else if (c == "step") step(num(i)); else if (c == "shot") shots.push_back(grab()); else if (c == "act") e.play((int)num(i)); else if (c == "mood") { int m = num(i); float s = num(i), t = num(i); e.mood(m, s, t); }
        else if (c == "look") { float x = num(i), y = num(i), s = num(i); e.look(x, y, s); } else if (c == "pat") e.pat(true, num(i)); else if (c == "unpat") e.pat(false, 0); else if (c == "reveal") e.reveal(); else if (c == "grab") e.grab(true); else if (c == "drop") e.grab(false); else if (c == "shove") { float x = num(i), y = num(i); e.shove(x, y); }
        else if (c == "shoes") e.shoes(num(i) > 0); else if (c == "say") e.speak(argv[++i], .1f); else if (c == "sleep") e.sleep(num(i) > 0); else if (c == "seed") e.seed((unsigned)num(i)); else if (c == "energy") e.energy(num(i)); else if (c == "morph") { int k = num(i); e.dbg[k] = num(i); } else if (c == "shadow") e.shadow(num(i)); else if (c == "tint") { float r = num(i), g = num(i), b2 = num(i); e.tint(r, g, b2); }
        else if (c == "pose") e.pose((int)num(i), false); else if (c == "fly") e.fly((int)num(i)); else if (c == "aim") { float a = num(i), b = num(i), r = num(i), q = num(i); e.aim(a, b, r); e.heat(q); } else if (c == "cam") { float a = num(i), b = num(i); e.camera(a, b); } else if (c == "edit") { bool on = num(i) > 0; e.edit(on, num(i)); }
        else if (c == "drag") { int h = num(i); float x = num(i), y = num(i), x2 = num(i), y2 = num(i); e.resize(W, H); e.place(ox, oy, ppm); e.drag(h, x, y, true); for (int k = 1; k <= 10; k++) { e.drag(h, x + (x2 - x) * k / 10, y + (y2 - y) * k / 10, false); e.update(1 / 30.f); } }
        else if (c == "handles") { float q[HANDLES * 2]; e.resize(W, H); e.place(ox, oy, ppm); e.handles(q); for (int k = 0; k < HANDLES; k++) printf("h%d %.0f,%.0f  ", k, q[k * 2], q[k * 2 + 1]); puts(""); }
        else if (c == "set") { float v[POSE_N]; e.getPose(v); int k = num(i); v[k] = num(i); e.custom(v); } // 포즈 값 하나 바꾸기
        else if (c == "bounds") { for (int k = 1; k <= Engine::presets(); k++) { float b[6]; e.bounds(Engine::preset(k), b); printf("%.2ff, %.2ff, %.2ff, %.2ff, %.2ff, %.2ff,\n", b[0], b[1], b[2], b[3], b[4], b[5]); } }
        else if (c == "detail") e.detail(num(i)); else if (c == "tris") { grab(); printf("삼각형 %d\n", e.drawn()); }
        else if (c == "drawbench") { int N = num(i); glFinish(); auto t0 = std::chrono::steady_clock::now(); for (int k = 0; k < N; k++) { e.resize(W, H); e.place(ox, oy, ppm); glBindFramebuffer(GL_FRAMEBUFFER, fbo[0]); e.draw(true); glFinish(); } printf("draw %.2f ms\n", std::chrono::duration<double, std::milli>(std::chrono::steady_clock::now() - t0).count() / N); }
        else if (c == "extent") { // extent 초 간격 줄높이: 그동안 몸이 차지한 폭을 높이별로 (m). 창 크기를 정할 때. 줄높이가 0이면 전체만
            float T = num(i), D = num(i), Z = num(i); const int R = Z > 0 ? int(2.1f / Z) : 1; std::vector<float> lo(R, 9), hi(R, -9); float top = 0, low = 9, L = 9, Q = -9; std::vector<uint8_t> p(W * H * 4); e.shadow(0);
            for (float t = 0; t < T; t += D) { step(D); grab(); glReadPixels(0, 0, W, H, GL_RGBA, GL_UNSIGNED_BYTE, p.data()); for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) if (p[(y * W + x) * 4 + 3] > 40) { float X = (x + .5f - ox) / ppm, Y = (y + .5f - oy) / ppm; top = std::max(top, Y); low = std::min(low, Y); L = std::min(L, X); Q = std::max(Q, X); if (Z > 0) { int r = (int)std::floor(Y / Z) + 2; if (r >= 0 && r < R) { lo[r] = std::min(lo[r], X); hi[r] = std::max(hi[r], X); } } } }
            printf("ext %.3f %.3f %.3f %.3f\n", L, Q, low, top); if (Z > 0) for (int r = R - 1; r >= 0; r--) if (hi[r] > -9) printf("%.2f %.3f %.3f\n", (r - 2) * Z, lo[r], hi[r]); }
        else if (c == "paste") { // paste x y w h: 따로 둔 그림에 그려서 그 조각만 붙인 모습 (얇은 창 확인)
            float x = num(i), y = num(i), w = num(i), h = num(i); e.resize(W, H); e.place(ox, oy, ppm); printf("drawInto %d\n", e.drawInto()); glBindFramebuffer(GL_FRAMEBUFFER, fbo[1]); e.paste((int)w, (int)h, x, y, w, h); std::vector<uint8_t> p((size_t)w * (size_t)h * 4); glReadPixels(0, 0, (int)w, (int)h, GL_RGBA, GL_UNSIGNED_BYTE, p.data()); stbi_flip_vertically_on_write(1); stbi_write_png(out.c_str(), (int)w, (int)h, 4, p.data(), (int)w * 4); }
        else if (c == "stance") e.stance((int)num(i));
        else if (c == "nudge") { int q = num(i); e.resize(W, H); e.place(ox, oy, ppm); e.nudge(q, num(i)); }
        else if (c == "hit") { float x = num(i), y = num(i); printf("hit %.0f,%.0f = %d\n", x, y, e.hit(x, y)); }
        else if (c == "cut") { grab(); std::vector<uint8_t> p(W * H * 4), o(W * H * 4); glReadPixels(0, 0, W, H, GL_RGBA, GL_UNSIGNED_BYTE, p.data()); for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) { const uint8_t* q = &p[((H - 1 - y) * W + x) * 4]; uint8_t* r = &o[(y * W + x) * 4]; for (int k = 0; k < 3; k++) r[k] = q[3] ? std::min(255, q[k] * 255 / q[3]) : 0; r[3] = q[3]; } stbi_write_png(out.c_str(), W, H, 4, o.data(), W * 4); }
        else if (c == "film") { int N = num(i); float fps = num(i); for (int k = 0; k < N; k++) { step(1 / fps); auto o = grab(); char f[256]; snprintf(f, 256, "%s/%05d.png", out.c_str(), filmN++); stbi_write_png_compression_level = 1; stbi_write_png(f, W, H, 3, o.data(), W * 3); } }
        else if (c == "raw") { // raw N FPS: 배경 없이 RGBA 그대로 이어서 out 파일에 붙임 (다른 화면 위에 합성할 때)
            int N = num(i); float fps = num(i); FILE* q = fopen(out.c_str(), "ab"); for (int k = 0; k < N; k++) { step(1 / fps); grab(); std::vector<uint8_t> p(W * H * 4); glReadPixels(0, 0, W, H, GL_RGBA, GL_UNSIGNED_BYTE, p.data()); for (int y = H - 1; y >= 0; y--) fwrite(&p[(size_t)y * W * 4], 1, W * 4, q); } fclose(q); }
        else if (c == "lag") { float d = num(i); int N = num(i); float w = 0; for (int k = 0; k < N; k++) { e.resize(W, H); e.place(ox, oy, ppm); e.update(d); w = std::max(w, e.nod()); } printf("한 장 %.3f초 × %d: 고개가 가장 많이 돌아간 각도 %.1f\n", d, N, w); } // 느린 폰처럼 간격을 그대로 넣음
        else if (c == "bench") { int N = num(i); auto t0 = std::chrono::steady_clock::now(); for (int k = 0; k < N; k++) e.update(1 / 30.f); printf("update %.3f ms\n", std::chrono::duration<double, std::milli>(std::chrono::steady_clock::now() - t0).count() / N); }
        else { fprintf(stderr, "모르는 명령 %s\n", c.c_str()); return 1; } }
    if (!shots.empty()) { int r = (shots.size() + cols - 1) / cols, C = std::min<int>(cols, shots.size()); std::vector<uint8_t> o(size_t(C * W) * r * H * 3, 255); for (size_t k = 0; k < shots.size(); k++) for (int y = 0; y < H; y++) memcpy(&o[((k / cols * H + y) * size_t(C * W) + k % cols * W) * 3], &shots[k][y * W * 3], W * 3); stbi_write_png(out.c_str(), C * W, r * H, 3, o.data(), C * W * 3); }
    printf("gl error %x\n", glGetError()); return 0;
}
