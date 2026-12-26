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
# plan functions (loadModel / close / syncContext / predictNextWords /
# getVocabDebug / scoreForms / cancelScoring) as JNI natives on LlamaJni.
#
# D-694 (LLM Integration): on arm64 the CPU code of ggml is built several times, once
# per ARM instruction level, each as a library of its own; adaptkey-llm.cpp loads the
# fastest one the phone can run. ggml demands shared libraries for that, hence the
# shared STL. 32-bit ARM has no such variants and stays one single library.

cmake_minimum_required(VERSION 3.22)
project(adaptkey_llm C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_CXX_EXTENSIONS OFF)

# Reproducibility across machines (the F-Droid buildserver must produce a
# byte-identical libadaptkey_llm.so; without this the two builds disagree and
# the reproducible-check rejects the release - issue #39):
#
# (1) Absolute paths are rewritten to relative ones. CMake/ Ninja hand Clang
#     absolute source paths, and llama.cpp embeds __FILE__-style source
#     locations (".../src/models/mamba-base.cpp:372:29", thousands of them) -
#     each carrying the local clone's absolute path, which differs between the
#     RECIPE clone and F-Droid's /home/vagrant build tree. -ffile-prefix-map
#     applies to every embedded path, debug info included.
#
# (2) The vendored trees' git probes are neutralised. The snapshot sits inside
#     a real git repo, so llama.cpp's build-info.cmake and ggml's own probe
#     would embed AdaptKey's own commit hash and build count - while F-Droid
#     builds from a source tarball with no .git and falls back to "unknown"/0.
#     Forcing the cache vars makes find_program/find_package(Git) skip the
#     search on BOTH sides, so both take the same no-git path.
set(GIT_EXECUTABLE "" CACHE STRING "Neutralised for reproducible native builds" FORCE)
set(GIT_EXE "" CACHE STRING "Neutralised for reproducible native builds" FORCE)
set(LLAMA_BUILD_NUMBER 0)
set(LLAMA_BUILD_COMMIT "unknown")
add_compile_options(
    "-ffile-prefix-map=${CMAKE_SOURCE_DIR}=."
    "-ffile-prefix-map=${CMAKE_BINARY_DIR}=."
)

# Round 2 (D-660, after F-Droid's real buildserver build of 732 still differed):
# two more host-specific metadata blocks ride in every ELF.
#
# (1) The `.comment` section carries the clang driver banner, and the Windows
#     NDK's driver writes a different banner than the Linux one ("Android
#     (13624864, based on r530567e) clang version 19.0.1..." - 160 bytes that
#     exist only on Windows builds). The compiled code itself is byte-identical
#     across hosts; only this producer metadata differs.
# (2) The `.note.gnu.build-id` is a 20-byte digest lld computes over the linked
#     output at link time - and at link time the .comment still differs, so the
#     digest differs too. Dropping the note wholesale beats chasing a
#     content-hash of already-identical bytes.
#
# Both are host noise, not product: the build-id is dropped at link time
# (--build-id=none) and .comment is removed right after the link with the NDK's
# own llvm-objcopy, so the packaged library is byte-identical no matter which
# machine built it (verified against F-Droid's real 732 buildserver output:
# with both sections gone, their .so and ours hash identical).
set(LLAMA_DIR ${CMAKE_CURRENT_SOURCE_DIR}/llama.cpp)

# With several libraries (D-694) both steps apply to every one of them, whichever directory it comes from: the link
# options are set globally, and the removal of .comment is appended to CMake's own rules for linking a library.
# The 16-KB page alignment (Android 15+ devices) is standard with NDK r27+, explicit here so the F-Droid build is correct
# regardless of the toolchain's default.
add_link_options("-Wl,-z,max-page-size=16384" "-Wl,--build-id=none")

# The NDK's own llvm-objcopy: same binary family as the compiler, resolved
# next to it, so the step behaves identically on every machine.
get_filename_component(_adaptkey_toolchain_bin "${CMAKE_C_COMPILER}" DIRECTORY)
find_program(_adaptkey_llvm_objcopy
    NAMES llvm-objcopy
    HINTS "${_adaptkey_toolchain_bin}"
    NO_DEFAULT_PATH
)
if(NOT _adaptkey_llvm_objcopy)
    message(FATAL_ERROR "llvm-objcopy not found next to ${CMAKE_C_COMPILER} - needed for the reproducible native build (D-660)")
endif()
foreach(_adaptkey_lang C CXX)
    foreach(_adaptkey_kind LIBRARY MODULE)
        list(APPEND CMAKE_${_adaptkey_lang}_CREATE_SHARED_${_adaptkey_kind}
            "\"${_adaptkey_llvm_objcopy}\" -R .comment <TARGET>")
    endforeach()
endforeach()

# llama.cpp options: build the libraries only, CPU-only.
if(ANDROID_ABI STREQUAL "arm64-v8a")
    set(BUILD_SHARED_LIBS ON)
    set(GGML_BACKEND_DL ON)
    # Builds all levels ggml knows; app/build.gradle.kts packages only the ones adaptkey-llm.cpp loads.
    set(GGML_CPU_ALL_VARIANTS ON)
    set(GGML_NATIVE OFF)
else()
    set(BUILD_SHARED_LIBS OFF)
endif()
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

add_library(adaptkey_llm SHARED adaptkey-llm.cpp form-scorer.cpp sentence-scorer.cpp)

target_link_libraries(adaptkey_llm
    PRIVATE
    llama
    ggml
    ${android-log-lib}
)
