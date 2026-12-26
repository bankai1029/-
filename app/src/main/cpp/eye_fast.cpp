// 요즘 CPU 에만 있는 빠른 명령어로 돌리는 쪽. 되는 기기인지 확인한 다음에만 쓴다 (eye.cpp 의 canFast). 이 파일만 따로 옵션을 줘서 컴파일함
#if defined(__aarch64__)          // 2018년 뒤로 나온 폰 대부분: 절반 정밀도(fp16). -march=armv8.2-a+fp16
#define EYE_F __fp16
#define EYE_HALF
#elif defined(EYE_TEST16)         // 컴퓨터에서 절반 정밀도를 시험할 때
#define EYE_F _Float16
#define EYE_HALF
#elif defined(__AVX2__)           // 크롬북이나 가상 폰: 두 배 넓은 벡터. -mavx2 -mfma
#define EYE_F float
#undef EYE_V
#define EYE_V 32
#endif
#ifdef EYE_F
#define EYE_MAKE makeEyeFast
#define EYE_RATE makeRateFast
#include "eye_core.h"
#endif
