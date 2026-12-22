# JNI bridge to tinyasr (GPL-3.0-or-later, linked statically). Built by
# tools/voice/build_tinyasr_android.sh, which passes TINYASR_LIB (libtinyasr.a for the ABI)
# and TINYASR_INCLUDE. Not part of the Gradle build: the .so files it makes go to src/main/jniLibs and every build type packs them.
cmake_minimum_required(VERSION 3.18)
project(yangivoice LANGUAGES CXX)

add_library(yangivoice SHARED yangivoice.cpp)
target_include_directories(yangivoice PRIVATE ${TINYASR_INCLUDE})
target_compile_options(yangivoice PRIVATE -O2 -Wall -fvisibility=hidden)
# libtinyasr.a is a Rust staticlib: it needs libm/libdl and the C++ runtime is not required.
target_link_libraries(yangivoice PRIVATE ${TINYASR_LIB} log m dl)
# Android 15+ devices may use 16 KB pages; target SDK 35+ apps must be aligned for it.
target_link_options(yangivoice PRIVATE -Wl,-z,max-page-size=16384 -Wl,--gc-sections)
