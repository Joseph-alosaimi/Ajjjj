LOCAL_PATH := $(call my-dir)

SF_SRC_FILES := \
	benchmark.cpp bitbase.cpp bitboard.cpp endgame.cpp evaluate.cpp \
	main.cpp material.cpp misc.cpp movegen.cpp movepick.cpp pawns.cpp \
	position.cpp psqt.cpp search.cpp thread.cpp timeman.cpp tt.cpp \
	uci.cpp ucioption.cpp syzygy/tbprobe.cpp

MY_ARCH_DEF :=
ifeq ($(TARGET_ARCH_ABI),armeabi-v7a)
  MY_ARCH_DEF += -DUSE_NEON -mthumb -march=armv7-a -mfloat-abi=softfp -mfpu=neon
  LOCAL_ARM_NEON := true
endif
ifeq ($(TARGET_ARCH_ABI),arm64-v8a)
  MY_ARCH_DEF += -DIS_64BIT -DUSE_POPCNT -DUSE_NEON
endif
ifeq ($(TARGET_ARCH_ABI),x86_64)
  MY_ARCH_DEF += -DIS_64BIT -DUSE_SSE2 -msse2
endif
ifeq ($(TARGET_ARCH_ABI),x86)
  MY_ARCH_DEF += -DUSE_SSE2 -msse2
endif

include $(CLEAR_VARS)
LOCAL_MODULE    := stockfish
LOCAL_SRC_FILES := $(SF_SRC_FILES)
LOCAL_CFLAGS    := -std=c++11 -O3 -fno-exceptions -DUSE_PTHREADS \
                   -fPIE $(MY_ARCH_DEF) -s
LOCAL_LDFLAGS	+= -fPIE -s
LOCAL_LDLIBS    += -latomic
include $(BUILD_EXECUTABLE)

ifeq ($(TARGET_ARCH_ABI),arm64-v8a)
  include $(CLEAR_VARS)
  LOCAL_MODULE    := stockfish_nosimd
  LOCAL_SRC_FILES := $(SF_SRC_FILES)
  LOCAL_CFLAGS    := -std=c++11 -O3 -fno-exceptions -DUSE_PTHREADS \
                     -fPIE -DIS_64BIT -DUSE_POPCNT -s
  LOCAL_LDFLAGS	+= -fPIE -s
  LOCAL_LDLIBS    += -latomic
  include $(BUILD_EXECUTABLE)
  stockfish : stockfish_nosimd
endif

ifeq ($(TARGET_ARCH_ABI),armeabi-v7a)
  include $(CLEAR_VARS)
  LOCAL_ARM_NEON  := true
  LOCAL_MODULE    := stockfish_nosimd
  LOCAL_SRC_FILES := $(SF_SRC_FILES)
  LOCAL_CFLAGS    := -std=c++11 -O3 -fno-exceptions -DUSE_PTHREADS \
                     -fPIE -mthumb -march=armv7-a -mfloat-abi=softfp -mfpu=neon -s
  LOCAL_LDFLAGS	+= -fPIE -s
  LOCAL_LDLIBS    += -latomic
  include $(BUILD_EXECUTABLE)
  stockfish : stockfish_nosimd
endif

ifeq ($(TARGET_ARCH_ABI),x86)
  include $(CLEAR_VARS)
  LOCAL_MODULE    := stockfish_nosimd
  LOCAL_SRC_FILES := $(SF_SRC_FILES)
  LOCAL_CFLAGS    := -std=c++11 -O3 -fno-exceptions -DUSE_PTHREADS -fPIE -s
  LOCAL_LDFLAGS	+= -fPIE -s
  LOCAL_LDLIBS    += -latomic
  include $(BUILD_EXECUTABLE)
  stockfish : stockfish_nosimd
endif
