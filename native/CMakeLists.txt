# Builds Manifold's C API as ONE self-contained shared library for JavaCSG's
# FFM binding: libmanifoldc.so (Linux), libmanifoldc.dylib (macOS) or
# manifoldc.dll (Windows). Manifold itself is linked statically and
# single-threaded (no TBB); the C++ runtime is linked statically where the
# platform allows it, so the library needs nothing but the OS's C library.
#
# Driven by native/build.sh; see native/README.md.
cmake_minimum_required(VERSION 3.24)

# Before project(): minimum macOS version and the static MSVC runtime (/MT).
set(CMAKE_OSX_DEPLOYMENT_TARGET "11.0" CACHE STRING "Minimum macOS version")
set(CMAKE_MSVC_RUNTIME_LIBRARY "MultiThreaded" CACHE STRING "Static MSVC runtime")
set(CMAKE_POSITION_INDEPENDENT_CODE ON)

project(javacsg_manifoldc C CXX)

set(MANIFOLD_SOURCE_DIR "" CACHE PATH "Manifold source tree (checked out by build.sh)")
if(NOT EXISTS "${MANIFOLD_SOURCE_DIR}/bindings/c/manifoldc.cpp")
  message(FATAL_ERROR "MANIFOLD_SOURCE_DIR does not point at a Manifold source tree: '${MANIFOLD_SOURCE_DIR}'")
endif()

# Manifold as a static, single-threaded library without extras.
set(BUILD_SHARED_LIBS OFF CACHE BOOL "" FORCE)
set(MANIFOLD_PAR OFF CACHE BOOL "" FORCE)
set(MANIFOLD_TEST OFF CACHE BOOL "" FORCE)
set(MANIFOLD_PYBIND OFF CACHE BOOL "" FORCE)
set(MANIFOLD_JSBIND OFF CACHE BOOL "" FORCE)
set(MANIFOLD_CBIND OFF CACHE BOOL "" FORCE)  # compiled below, into the shared library
set(MANIFOLD_DOWNLOADS OFF CACHE BOOL "" FORCE)
set(MANIFOLD_FUZZ OFF CACHE BOOL "" FORCE)
set(ASSIMP_ENABLE OFF CACHE BOOL "" FORCE)
set(TRACY_ENABLE OFF CACHE BOOL "" FORCE)
if(NOT MSVC)
  # Lets the linker drop the parts of Manifold the C API never reaches.
  add_compile_options(-ffunction-sections -fdata-sections)
endif()
add_subdirectory("${MANIFOLD_SOURCE_DIR}" manifold EXCLUDE_FROM_ALL)

set(CBIND "${MANIFOLD_SOURCE_DIR}/bindings/c")
add_library(manifoldc SHARED
  ${CBIND}/manifoldc.cpp
  ${CBIND}/conv.cpp
  ${CBIND}/box.cpp
  ${CBIND}/cross.cpp
  ${CBIND}/rect.cpp
)
target_include_directories(manifoldc PRIVATE ${CBIND} ${CBIND}/include)
target_link_libraries(manifoldc PRIVATE manifold)

# Export the C API (manifold_*) and nothing else.
if(WIN32)
  set_target_properties(manifoldc PROPERTIES WINDOWS_EXPORT_ALL_SYMBOLS ON PREFIX "")
elseif(APPLE)
  target_link_options(manifoldc PRIVATE
    "LINKER:-exported_symbols_list,${CMAKE_CURRENT_SOURCE_DIR}/exports.macos.txt"
    "LINKER:-dead_strip")
else()
  target_link_options(manifoldc PRIVATE
    "LINKER:--version-script=${CMAKE_CURRENT_SOURCE_DIR}/exports.linux.map"
    "LINKER:--gc-sections"
    "LINKER:--no-undefined"
    -static-libstdc++ -static-libgcc)
endif()
