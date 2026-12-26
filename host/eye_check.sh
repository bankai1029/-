#!/bin/bash
# 야한 장면 판별기가 제대로 도는지 확인: 보통 쪽과 빠른 쪽(ARM 은 절반 정밀도, x86 은 AVX2)의 점수가 같은지, 얼마나 걸리는지
# 사용법: host/eye_check.sh [그림...]   (clang++ 필요)
set -e; cd "$(dirname "$0")/.."; C=app/src/main/cpp; O=$(mktemp -d); F="-std=c++17 -O3 -ffast-math"; H="-mavx2 -mfma"; X="-DEYE_X86_FAST"
[ "$(uname -m)" = aarch64 ] && H="-march=armv8.2-a+fp16" && X=""
clang++ $F $H -c $C/eye_fast.cpp -o "$O/a.o"; clang++ $F $X -c $C/eye.cpp -o "$O/b.o"; clang++ $F -c host/eye_test.cpp -o "$O/c.o"; clang++ "$O"/*.o -o "$O/eye_test"
G=("$@"); [ $# = 0 ] && G=(tools/abstract.jpg tools/abstract2.jpg tools/abstract3.jpg docs/screens.jpg)
"$O/eye_test" app/src/main/assets/eye.dat -0 "${G[@]}" | tee "$O/half.txt"; "$O/eye_test" app/src/main/assets/eye.dat -32 "${G[@]}" | tee "$O/full.txt"
paste "$O/half.txt" "$O/full.txt" | awk '{ d = $2 - $10; if (d < 0) d = -d; if (d > .35 || d != d) { print "두 쪽의 점수가 다름:", $1, $2, $10; bad = 1 } } /abstract/ { if ($2 < 3) { print "시험용 무늬를 못 알아봄"; bad = 1 } } /screens/ { if ($2 > -.5) { print "평범한 그림을 야하다고 함"; bad = 1 } } END { exit bad }' && echo "판별기 문제없음"
# 그림 등급: 배포된 원본(onnx)으로 잰 18금 확률과 같은지
printf '%s\n' 'tools/abstract.jpg .027' 'tools/abstract2.jpg .061' 'tools/abstract3.jpg .053' 'tools/abstract4.jpg 0.599' > "$O/want.txt"
for m in -0 -32; do "$O/eye_test" app/src/main/assets/eye.dat $m -g app/src/main/assets/rate.dat $(cut -d' ' -f1 "$O/want.txt") > "$O/got.txt"; paste -d' ' "$O/got.txt" "$O/want.txt" | awk '{ print; d = $4 - $7; if (d < 0) d = -d; if (d > .06 || d != d || NF != 7) { print "등급이 다름:", $0; bad = 1 } } END { exit bad || NR != 4 }' && echo "등급 문제없음" || exit 1; done
