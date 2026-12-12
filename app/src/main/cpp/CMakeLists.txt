# AdaptKey's own thin llama.cpp JNI layer (the qwen3-model-transfer plan, M1).
#
# The vendored llama.cpp snapshot lives next to this file (llama.cpp/ - the pinned
# v1.1.1 release, MIT, see llama.cpp/LICENSE). Only the library sources are vendored
# (ggml/, src/, include/, vendor/, cmake/, the root CMakeLists and LICENSE); the
# upstream examples/tests/tools/server trees stay out. The snapshot is built from
# source with every optional piece switched off: no tests, no examples, no tools,
# no server, no extra backends - the CPU path is all AdaptKey needs on the phones.
#
# The only target of our own is `adaptkey_llm`: one shared library carrying the
# five plan functions (loadModel / close / syncContext / predictNextWords /
# getVocabDebug) as JNI natives on LlamaJni. Static STL: this is the single native
# library of the app, so c++_static keeps libc++_shared.so out of the APK.

cmake_minimum_required(VERSION 3.22)
project(adaptkey_llm C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_CXX_EXTENSIONS OFF)

set(LLAMA_DIR ${CMAKE_CURRENT_SOURCE_DIR}/llama.cpp)

# llama.cpp options: build the libraries only, statically, CPU-only.
set(BUILD_SHARED_LIBS OFF)
set(LLAMA_BUILD_COMMON OFF)
set(LLAMA_BUILD_TESTS OFF)
set(LLAMA_BUILD_TOOLS OFF)
set(LLAMA_BUILD_EXAMPLES OFF)
set(LLAMA_BUILD_SERVER OFF)
set(LLAMA_BUILD_APP OFF)
set(LLAMA_BUILD_MTMD OFF)
set(GGML_OPENMP OFF)

# The llamafile small-matrix GEMM uses fp16 NEON intrinsics (vld1q_f16) that the
# armv7 toolchain does not declare - the optimization stays arm64-only (upstream
# llama.cpp builds its Android example for arm64 only).
if(ANDROID_ABI STREQUAL "armeabi-v7a")
    set(GGML_LLAMAFILE OFF)
endif()


add_subdirectory(${LLAMA_DIR} llama.cpp.build)

find_library(android-log-lib log)

add_library(adaptkey_llm SHARED adaptkey-llm.cpp)

target_link_libraries(adaptkey_llm
    PRIVATE
    llama
    ${android-log-lib}
)

# 16-KB page alignment (Android 15+ devices; standard with NDK r27+, explicit here
# so the F-Droid build is correct regardless of the toolchain's default).
target_link_options(adaptkey_llm PRIVATE "-Wl,-z,max-page-size=16384")
