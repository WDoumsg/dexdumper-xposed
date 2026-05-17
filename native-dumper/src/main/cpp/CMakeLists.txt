cmake_minimum_required(VERSION 3.22.1)

project(dexdumper_native C)

set(DEXDUMPER_NATIVE_ROOT ${CMAKE_CURRENT_LIST_DIR}/..)

add_library(
        dexdumper
        SHARED
        ${DEXDUMPER_NATIVE_ROOT}/c/main.c
        ${DEXDUMPER_NATIVE_ROOT}/c/signal_handler.c
        ${DEXDUMPER_NATIVE_ROOT}/c/file_utils.c
        ${DEXDUMPER_NATIVE_ROOT}/c/registry_manager.c
        ${DEXDUMPER_NATIVE_ROOT}/c/memory_scanner.c
        ${DEXDUMPER_NATIVE_ROOT}/c/dex_detector.c
        ${DEXDUMPER_NATIVE_ROOT}/c/stealth.c
        ${DEXDUMPER_NATIVE_ROOT}/c/sha1.c
        ${DEXDUMPER_NATIVE_ROOT}/c/config_manager.c
)

target_include_directories(
        dexdumper
        PRIVATE
        ${DEXDUMPER_NATIVE_ROOT}/c
        ${DEXDUMPER_NATIVE_ROOT}/include
)

target_compile_options(
        dexdumper
        PRIVATE
        -Wall
        -Wextra
        -Wno-unused-parameter
        -fvisibility=hidden
        -O2
)

target_link_options(
        dexdumper
        PRIVATE
        -Wl,--build-id=sha1
)

target_link_libraries(
        dexdumper
        log
        android
)
