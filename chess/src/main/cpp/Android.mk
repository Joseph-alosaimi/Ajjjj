LOCAL_PATH := $(call my-dir)
CHESS_CPP_PATH := $(LOCAL_PATH)

include $(CHESS_CPP_PATH)/nativeutil/Android.mk
include $(CHESS_CPP_PATH)/stockfish/Android.mk
include $(CHESS_CPP_PATH)/gtb/Android.mk
include $(CHESS_CPP_PATH)/rtb/Android.mk
