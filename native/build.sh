#!/bin/bash
# Baut die Texterkennung (Tesseract und Leptonica) aus dem Quellcode, ohne fremde Fertigpakete.
# Aufruf: ANDROID_NDK=… native/build.sh [arm64-v8a armeabi-v7a x86_64 | host]. Ergebnis: app/src/main/jniLibs, bei host native/work/host.
set -euo pipefail
cd "$(dirname "$0")"
T=5.5.1 L=1.85.0
mkdir -p work && cd work
get() { # Name, Adresse, SHA-256
  [ -f "$1" ] || { curl -fsSL -o "$1.neu" "$2" && mv "$1.neu" "$1"; }
  echo "$3  $1" | sha256sum -c --quiet
}
get tesseract.tgz https://codeload.github.com/tesseract-ocr/tesseract/tar.gz/refs/tags/$T a7a3f2a7420cb6a6a94d80c24163e183cf1d2f1bed2df3bbc397c81808a57237
get leptonica.tgz https://codeload.github.com/DanBloomberg/leptonica/tar.gz/refs/tags/$L c01376bce0379d4ea4bc2ec5d5cbddaa49e2f06f88242619ab8c059e21adf233
[ -d tesseract-$T ] || tar xzf tesseract.tgz
[ -d leptonica-$L ] || tar xzf leptonica.tgz
one() (
  set -e
  local abi=$1 to=$PWD/$1 opt=(-G Ninja -DCMAKE_BUILD_TYPE=MinSizeRel -DBUILD_SHARED_LIBS=OFF -DCMAKE_POSITION_INDEPENDENT_CODE=ON)
  opt+=(-DCMAKE_INSTALL_PREFIX="$to/inst" -DCMAKE_PREFIX_PATH="$to/inst" -DCMAKE_FIND_ROOT_PATH="$to/inst" "-DCMAKE_CXX_FLAGS=-ffunction-sections -fdata-sections -fvisibility=hidden" "-DCMAKE_C_FLAGS=-ffunction-sections -fdata-sections -fvisibility=hidden")
  [ "$abi" = host ] || opt+=(-DCMAKE_TOOLCHAIN_FILE="${ANDROID_NDK:?}/build/cmake/android.toolchain.cmake" -DANDROID_ABI="$abi" -DANDROID_PLATFORM=26 -DANDROID_STL=c++_static)
  cmake -S leptonica-$L -B "$to/l" "${opt[@]}" -DENABLE_ZLIB=OFF -DENABLE_PNG=OFF -DENABLE_GIF=OFF -DENABLE_JPEG=OFF -DENABLE_TIFF=OFF -DENABLE_WEBP=OFF -DENABLE_OPENJPEG=OFF
  cmake --build "$to/l" --target install
  cmake -S tesseract-$T -B "$to/t" "${opt[@]}" -DLeptonica_DIR="$to/inst/lib/cmake/leptonica" -DCpuFeaturesNdkCompat_DIR="$PWD/../cmake" -DLEPT_TIFF_RESULT=1 -DBUILD_TRAINING_TOOLS=OFF -DDISABLED_LEGACY_ENGINE=ON -DGRAPHICS_DISABLED=ON -DDISABLE_TIFF=ON -DDISABLE_ARCHIVE=ON -DDISABLE_CURL=ON -DOPENMP_BUILD=OFF -DBUILD_TESTS=OFF -DINSTALL_CONFIGS=OFF
  cmake --build "$to/t" --target install
  cmake -S .. -B "$to/o" "${opt[@]}" -DLeptonica_DIR="$to/inst/lib/cmake/leptonica" -DTesseract_DIR="$to/inst/lib/cmake/tesseract" -DCpuFeaturesNdkCompat_DIR="$PWD/../cmake"
  cmake --build "$to/o"
  [ "$abi" = host ] || { mkdir -p "../../app/src/main/jniLibs/$abi"; cp "$to/o/libocr.so" "../../app/src/main/jniLibs/$abi/"; }
)
for abi in "${@:-arm64-v8a armeabi-v7a x86_64}"; do for x in $abi; do
  set +e; one "$x" > "$x.log" 2>&1; bad=$?; set -e
  [ $bad = 0 ] || { tail -n 30 "$x.log"; exit 1; }
done; done
