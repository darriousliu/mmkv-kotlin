include_guard(GLOBAL)

function(add_mmkvc_library)
    set(mmkvc_native_root "${CMAKE_CURRENT_FUNCTION_LIST_DIR}/..")
    get_filename_component(mmkvc_native_root "${mmkvc_native_root}" ABSOLUTE)
    get_filename_component(mmkvc_repository_root "${mmkvc_native_root}/../.." ABSOLUTE)
    set(mmkv_core_dir "${mmkvc_repository_root}/MMKV/Core")

    if(NOT EXISTS "${mmkv_core_dir}/MMKV.cpp")
        message(FATAL_ERROR
            "MMKV submodule is missing. Expected ${mmkv_core_dir}/MMKV.cpp")
    endif()

    add_subdirectory("${mmkv_core_dir}" "${CMAKE_CURRENT_BINARY_DIR}/mmkv-core")

    # The official 2.4.1 C bridge exports names also used by this JVM
    # compatibility bridge. Keep Core itself untouched and omit that one
    # translation unit only for the mmkvc build.
    get_target_property(mmkv_core_sources core SOURCES)
    list(FILTER mmkv_core_sources EXCLUDE REGEX "cbridge/MMKVBridge\\.cpp$")

    # CMake reports the host processor when cross-compiling an x86_64 macOS
    # slice on Apple Silicon, so MMKV adds its ARMv8 assembly source. Remove
    # that source from the x86_64 build; the portable AES implementation is
    # selected by the compiler's architecture macros.
    if(APPLE AND CMAKE_OSX_ARCHITECTURES STREQUAL "x86_64")
        list(FILTER mmkv_core_sources EXCLUDE REGEX "openssl_aesv8-armx\\.S$")
    endif()
    set_property(TARGET core PROPERTY SOURCES "${mmkv_core_sources}")

    set_target_properties(core PROPERTIES
        CXX_VISIBILITY_PRESET hidden
        VISIBILITY_INLINES_HIDDEN YES
    )

    find_package(Threads REQUIRED)

    add_library(mmkvc SHARED
        "${mmkvc_native_root}/src/mmkvc.cpp"
        "${mmkvc_native_root}/include/mmkvc.h"
    )
    target_compile_definitions(mmkvc PRIVATE MMKVC_BUILDING_LIBRARY)
    target_compile_features(mmkvc PRIVATE cxx_std_20)
    if(MSVC)
        target_compile_options(mmkvc PRIVATE /W4 /permissive- /utf-8)
    else()
        target_compile_options(mmkvc PRIVATE
            -Wall
            -Wextra
            -Wpedantic
            -Wconversion
            -Wsign-conversion
        )
    endif()
    target_include_directories(mmkvc PRIVATE
        "${mmkvc_native_root}/include"
    )
    target_include_directories(mmkvc SYSTEM PRIVATE
        "${mmkv_core_dir}"
    )
    target_link_libraries(mmkvc PRIVATE core Threads::Threads ${CMAKE_DL_LIBS})

    set_target_properties(mmkvc PROPERTIES
        OUTPUT_NAME "mmkvc"
        CXX_EXTENSIONS OFF
        CXX_VISIBILITY_PRESET hidden
        VISIBILITY_INLINES_HIDDEN YES
        BUILD_RPATH ""
        INSTALL_RPATH ""
        SKIP_BUILD_RPATH YES
    )

    if(APPLE)
        set_target_properties(mmkvc PROPERTIES
            INSTALL_NAME_DIR "@rpath"
        )
        target_link_options(mmkvc PRIVATE
            "-Wl,-dead_strip"
            "-Wl,-exported_symbols_list,${mmkvc_native_root}/exports/macos.txt"
        )
    elseif(UNIX)
        target_link_options(mmkvc PRIVATE
            "-Wl,--version-script=${mmkvc_native_root}/exports/linux.map"
            "-Wl,-z,defs"
            "-Wl,-z,relro,-z,now"
        )
    endif()
endfunction()
