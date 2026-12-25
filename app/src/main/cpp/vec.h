// 아주 작은 수학 도구. 오른손 좌표계, Y가 위, 캐릭터는 +Z를 보고 왼쪽이 +X.
#pragma once
#include <cmath>
#include <algorithm>

constexpr float PI = 3.14159265f, D2R = PI / 180.f, R2D = 180.f / PI;

struct V3 { float x = 0, y = 0, z = 0; };
inline V3 operator+(V3 a, V3 b) { return {a.x + b.x, a.y + b.y, a.z + b.z}; }
inline V3 operator-(V3 a, V3 b) { return {a.x - b.x, a.y - b.y, a.z - b.z}; }
inline V3 operator-(V3 a) { return {-a.x, -a.y, -a.z}; }
inline V3 operator*(V3 a, float s) { return {a.x * s, a.y * s, a.z * s}; }
inline V3& operator+=(V3& a, V3 b) { a = a + b; return a; }
inline float dot(V3 a, V3 b) { return a.x * b.x + a.y * b.y + a.z * b.z; }
inline V3 cross(V3 a, V3 b) { return {a.y * b.z - a.z * b.y, a.z * b.x - a.x * b.z, a.x * b.y - a.y * b.x}; }
inline float len(V3 a) { return std::sqrt(dot(a, a)); }
inline V3 norm(V3 a) { float l = len(a); return l > 1e-9f ? a * (1 / l) : V3{0, 1, 0}; }
inline float mix(float a, float b, float t) { return a + (b - a) * t; }
inline V3 mix(V3 a, V3 b, float t) { return a + (b - a) * t; }
inline float clamp(float x, float a, float b) { return std::min(std::max(x, a), b); }
inline float sat(float x) { return clamp(x, 0, 1); }
inline float smooth(float a, float b, float x) { x = sat((x - a) / (b - a)); return x * x * (3 - 2 * x); }

struct Q { float x = 0, y = 0, z = 0, w = 1; };
inline Q operator*(Q a, Q b) {
    return {a.w * b.x + a.x * b.w + a.y * b.z - a.z * b.y, a.w * b.y - a.x * b.z + a.y * b.w + a.z * b.x,
            a.w * b.z + a.x * b.y - a.y * b.x + a.z * b.w, a.w * b.w - a.x * b.x - a.y * b.y - a.z * b.z};
}
inline Q conj(Q q) { return {-q.x, -q.y, -q.z, q.w}; }
inline Q norm(Q q) { float l = 1 / std::sqrt(q.x * q.x + q.y * q.y + q.z * q.z + q.w * q.w); return {q.x * l, q.y * l, q.z * l, q.w * l}; }
inline V3 rot(Q q, V3 v) { V3 u{q.x, q.y, q.z}; V3 t = cross(u, v) * 2; return v + t * q.w + cross(u, t); }
inline Q axis(V3 a, float rad) { a = norm(a); float s = std::sin(rad / 2); return {a.x * s, a.y * s, a.z * s, std::cos(rad / 2)}; }
// 도 단위. 앞으로 숙이기(pitch +), 캐릭터의 왼쪽으로 돌기(yaw +), 캐릭터의 오른쪽으로 기울기(roll +)
inline Q eul(float pitch, float yaw, float roll) {
    return axis({0, 1, 0}, yaw * D2R) * axis({1, 0, 0}, pitch * D2R) * axis({0, 0, 1}, roll * D2R);
}
inline Q slerp(Q a, Q b, float t) {
    float d = a.x * b.x + a.y * b.y + a.z * b.z + a.w * b.w;
    if (d < 0) { b = {-b.x, -b.y, -b.z, -b.w}; d = -d; }
    if (d > .9995f) return norm(Q{mix(a.x, b.x, t), mix(a.y, b.y, t), mix(a.z, b.z, t), mix(a.w, b.w, t)});
    float th = std::acos(d), s = 1 / std::sin(th), A = std::sin((1 - t) * th) * s, B = std::sin(t * th) * s;
    return {a.x * A + b.x * B, a.y * A + b.y * B, a.z * A + b.z * B, a.w * A + b.w * B};
}
inline Q fromTo(V3 a, V3 b) {
    a = norm(a); b = norm(b); float d = dot(a, b);
    if (d < -.9999f) { V3 p = std::fabs(a.x) < .9f ? V3{1, 0, 0} : V3{0, 1, 0}; return axis(cross(a, p), PI); }
    V3 c = cross(a, b); return norm(Q{c.x, c.y, c.z, 1 + d});
}
inline Q fromMat(V3 X, V3 Y, V3 Z) { // 열벡터로 이루어진 회전행렬
    float t = X.x + Y.y + Z.z;
    if (t > 0) { float s = std::sqrt(t + 1) * 2; return norm(Q{(Y.z - Z.y) / s, (Z.x - X.z) / s, (X.y - Y.x) / s, s / 4}); }
    if (X.x > Y.y && X.x > Z.z) { float s = std::sqrt(1 + X.x - Y.y - Z.z) * 2; return norm(Q{s / 4, (Y.x + X.y) / s, (Z.x + X.z) / s, (Y.z - Z.y) / s}); }
    if (Y.y > Z.z) { float s = std::sqrt(1 + Y.y - X.x - Z.z) * 2; return norm(Q{(Y.x + X.y) / s, s / 4, (Z.y + Y.z) / s, (Z.x - X.z) / s}); }
    float s = std::sqrt(1 + Z.z - X.x - Y.y) * 2; return norm(Q{(Z.x + X.z) / s, (Z.y + Y.z) / s, s / 4, (X.y - Y.x) / s});
}
// (d0,h0) 틀을 (d1,h1) 틀로 옮기는 회전. d는 뼈 방향, h는 관절 축
inline Q frame(V3 d0, V3 h0, V3 d1, V3 h1) {
    auto mk = [](V3 d, V3 h, V3& X, V3& Y, V3& Z) { X = norm(d); Z = norm(cross(X, h)); Y = cross(Z, X); };
    V3 a, b, c, e, f, g; mk(d0, h0, a, b, c); mk(d1, h1, e, f, g);
    return fromMat(e, f, g) * conj(fromMat(a, b, c));
}
struct Rng { unsigned s = 12345; float f() { s = s * 1664525u + 1013904223u; return (s >> 8) / 16777216.f; } float r(float a, float b) { return a + (b - a) * f(); } int i(int n) { return int(f() * n) % n; } };
