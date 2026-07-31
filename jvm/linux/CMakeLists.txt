cmake_minimum_required(VERSION 3.20)
project(mmkv_binding LANGUAGES C CXX ASM)

include("${CMAKE_CURRENT_LIST_DIR}/../native/cmake/MMKVC.cmake")
add_mmkvc_library()

message(STATUS "Building mmkvc for Linux ${CMAKE_SYSTEM_PROCESSOR}")
