#!/bin/bash
# 빠른 검사: 3D 엔진과 판별기. 안드로이드 도구가 있으면 단위 테스트도. 하나라도 틀리면 실패로 끝남
set -euo pipefail
cd "$(dirname "$0")/.."

if [ ! -f /usr/include/GLES3/gl3.h ]; then
  if [ "${CLAUDE_CODE_REMOTE:-}" = true ] && [ "$(id -u)" = 0 ]; then
    { apt-get update -qq && apt-get install -y -qq libgles-dev; } > /dev/null
  else
    echo "libgles-dev 가 필요함: sudo apt-get install libgles-dev"; exit 1
  fi
fi

O=$(mktemp -d); trap 'rm -rf "$O"' EXIT
echo "== 버벅여도 몸이 안 튀는지"
g++ -std=c++17 -O2 host/lag_test.cpp app/src/main/cpp/{render,rig,act,pose}.cpp -o "$O/lag_test" -lGLESv2 -lpthread
for m in chara gem; do "$O/lag_test" "app/src/main/assets/$m"; done

echo "== 판별기"
bash host/eye_check.sh

if [ -n "${ANDROID_HOME:-}" ]; then
  echo "== 단위 테스트"
  gradle --no-daemon -q testReleaseUnitTest
else
  echo "== 단위 테스트는 건너뜀: 안드로이드 도구가 없음. 브랜치에 올리면 CI 가 돌림"
fi
echo "모두 통과"
