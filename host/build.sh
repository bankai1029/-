#!/bin/sh
# 리눅스에서 테스트 도구 빌드. GL 헤더 위치는 GLINC 로 지정(없으면 시스템 것 사용)
cd "$(dirname "$0")" && g++ -std=c++17 -O2 -Wall -Wno-misleading-indentation ${GLINC:+-I$GLINC} -DEGL_NO_X11 -DMESA_EGL_NO_X11_HEADERS -DEGL_NO_PLATFORM_SPECIFIC_TYPES -DEGL_EGLEXT_PROTOTYPES -I. main.cpp ../app/src/main/cpp/render.cpp ../app/src/main/cpp/rig.cpp ../app/src/main/cpp/act.cpp ../app/src/main/cpp/film.cpp ../app/src/main/cpp/pose.cpp -o "${1:-./chara}" ${GLLIB:--lEGL -lGLESv2} -lpthread
