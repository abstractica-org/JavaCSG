#!/usr/bin/env bash
# Builds the Linux native inside the manylinux_2_28 image (glibc 2.28), as CI
# does, so the library runs on any Linux from 2018 on.
#   native/build-linux-docker.sh [x86_64|aarch64]   (default: this machine's)
set -euo pipefail
here="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
root="$(dirname "$here")"
arch="${1:-$(uname -m)}"
case "$arch" in amd64) arch=x86_64 ;; arm64) arch=aarch64 ;; esac
docker run --rm --user "$(id -u):$(id -g)" -e HOME=/tmp \
  -v "$root:/src" -w /src \
  "quay.io/pypa/manylinux_2_28_$arch" \
  bash native/build.sh "linux-$arch"
