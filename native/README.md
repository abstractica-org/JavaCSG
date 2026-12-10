# Manifold native library

JavaCSG's Manifold backend calls Manifold's C API through the FFM API. The jar
carries one self-contained library per platform in
`src/main/resources/natives/<platform>/`:

| platform        | file                 | built on (CI)                      |
|-----------------|----------------------|------------------------------------|
| linux-x86_64    | `libmanifoldc.so`    | manylinux_2_28 container (glibc 2.28 toolchain, needs glibc 2.17 symbols) |
| linux-aarch64   | `libmanifoldc.so`    | manylinux_2_28 container on an arm64 runner |
| macos-aarch64   | `libmanifoldc.dylib` | macos-15, deployment target 11.0   |
| macos-x86_64    | `libmanifoldc.dylib` | macos-15-intel, deployment target 11.0 |
| windows-x86_64  | `manifoldc.dll`      | windows-2022, MSVC, static runtime (`/MT`, no VC++ redistributable) |

Each is Manifold (version and commit in `manifold.version`) built statically and
single-threaded (no TBB), with only the `manifold_*` C functions exported and the
C++ runtime linked in, so it depends on nothing but the operating system's C
library.

## Building

```
native/build.sh                     # this machine's platform (git, CMake >= 3.24, C++17 compiler)
native/build-linux-docker.sh        # Linux, in the manylinux_2_28 image, as CI does
native/build-linux-docker.sh aarch64
```

The library lands in `src/main/resources/natives/<platform>/`. Linux builds meant
for the jar must use the Docker script: a library built on a new distribution needs
that distribution's glibc.

## Why the libraries are committed

JitPack builds the published jar from the repository, on Linux, so it cannot
build the macOS and Windows libraries; they have to be in the repository. They are
about 2–3 MB each and change only with the Manifold version.

`.github/workflows/natives.yml` rebuilds all five whenever the build recipe in
`native/` changes (they are cached by its hash otherwise), tests the suite on every platform with them, and
publishes them as the `natives-all` artifact. To change the Manifold version: edit
`manifold.version`, push, download `natives-all` from the run, copy it over
`src/main/resources/natives/`, commit. The workflow's `assemble` job reports whether
the committed libraries match the ones it built.
