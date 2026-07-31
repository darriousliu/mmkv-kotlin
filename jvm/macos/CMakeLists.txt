cmake_minimum_required(VERSION 3.20)

if(NOT DEFINED CMAKE_OSX_DEPLOYMENT_TARGET)
    set(CMAKE_OSX_DEPLOYMENT_TARGET "12.0" CACHE STRING
        "Minimum supported macOS version")
endif()
if(NOT DEFINED CMAKE_OSX_ARCHITECTURES)
    set(CMAKE_OSX_ARCHITECTURES "${CMAKE_HOST_SYSTEM_PROCESSOR}" CACHE STRING
        "Single architecture built by this CMake invocation")
endif()
if(CMAKE_OSX_ARCHITECTURES MATCHES ";")
    message(FATAL_ERROR
        "Build arm64 and x86_64 separately, then combine them with lipo. "
        "MMKV uses architecture-specific ARMv8 assembly.")
endif()

project(mmkv_binding LANGUAGES C CXX ASM)

# The JVM binding uses MMKV's portable POSIX implementation on macOS.
add_compile_definitions(FORCE_POSIX)

include("${CMAKE_CURRENT_LIST_DIR}/../native/cmake/MMKVC.cmake")
add_mmkvc_library()

message(STATUS
    "Building mmkvc for macOS ${CMAKE_OSX_ARCHITECTURES}, "
    "deployment target ${CMAKE_OSX_DEPLOYMENT_TARGET}")
