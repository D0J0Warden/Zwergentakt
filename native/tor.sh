#!/bin/bash
# Baut Tor aus dem Quellcode, ohne fremde Fertigpakete: Das übliche Paket für Android ist mit --enable-gpl gebaut und enthält Teile unter der (L)GPL.
# Hier bleibt es bei der BSD-Lizenz. Ohne „module-relay“ kann das Gerät außerdem nie Verkehr anderer weiterleiten.
# Aufruf: ANDROID_NDK=… native/tor.sh [arm64-v8a armeabi-v7a x86_64]. Ergebnis: app/src/main/jniLibs/*/libzwergtor.so
set -euo pipefail
cd "$(dirname "$0")"
T=0.4.9.18 S=3.5.4 E=2.1.12 Z=1.3.1
mkdir -p work && cd work
get() { # Name, Adresse, SHA-256
  [ -f "$1" ] || { curl -fsSL -o "$1.neu" "$2" && mv "$1.neu" "$1"; }
  echo "$3  $1" | sha256sum -c --quiet
}
get tor.tgz https://gitlab.com/torproject/tor/-/archive/tor-$T/tor-tor-$T.tar.gz 881e6f1f1c81a84f0bf24f431a13eb259cab85379883e0ca29cc9649e8ce177c
get openssl.tgz https://github.com/openssl/openssl/releases/download/openssl-$S/openssl-$S.tar.gz 967311f84955316969bdb1d8d4b983718ef42338639c621ec4c34fddef355e99
get libevent.tgz https://github.com/libevent/libevent/releases/download/release-$E-stable/libevent-$E-stable.tar.gz 92e6de1be9ec176428fd2367677e61ceffc2ee1cb119035037a27d346b0403bb
get zlib.tgz https://github.com/madler/zlib/releases/download/v$Z/zlib-$Z.tar.gz 9a93b2b7dfdac77ceba5a558a580e74667dd6fede4585b91eefb60f03b72df23
B=${ANDROID_NDK:?}/toolchains/llvm/prebuilt/linux-x86_64/bin
one() (
  set -e
  abi=$1 W=$PWD/tor-$1
  case $abi in
    arm64-v8a) H=aarch64-linux-android C=aarch64-linux-android26 O=android-arm64 ;;
    armeabi-v7a) H=arm-linux-androideabi C=armv7a-linux-androideabi26 O=android-arm ;;
    x86_64) H=x86_64-linux-android C=x86_64-linux-android26 O=android-x86_64 ;;
  esac
  rm -rf "$W" && mkdir -p "$W/inst" && cd "$W"
  for f in tor openssl libevent zlib; do mkdir $f && tar xzf ../$f.tgz -C $f --strip-components=1; done
  export PATH=$B:$PATH ANDROID_NDK_ROOT=$ANDROID_NDK CC=$B/$C-clang AR=$B/llvm-ar RANLIB=$B/llvm-ranlib STRIP=$B/llvm-strip
  export CFLAGS="-Os -fPIC -ffunction-sections -fdata-sections -fvisibility=hidden"
  I=$W/inst
  (cd zlib && CHOST=$H ./configure --static --prefix="$I" && make -j2 libz.a && make install)
  (cd openssl && unset CC AR RANLIB STRIP && ./Configure $O -D__ANDROID_API__=26 no-shared no-tests no-apps no-docs no-engine no-legacy no-module no-dso no-comp no-cms no-ts no-ocsp no-srp no-psk no-idea no-seed no-camellia no-aria no-rc2 no-rc4 no-md4 no-mdc2 no-bf no-cast no-whirlpool no-sm2 no-sm3 no-sm4 no-dtls no-quic no-ml-kem no-ml-dsa no-slh-dsa -Os -ffunction-sections -fdata-sections --prefix="$I" --libdir=lib && make -j2 build_libs && make install_dev)
  (cd libevent && ./configure --host=$H --prefix="$I" --disable-shared --enable-static --disable-openssl --disable-samples --disable-libevent-regress --disable-debug-mode && make -j2 && make install)
  (cd tor && ./autogen.sh && ./configure --host=$H --prefix="$I" --enable-android --disable-gpl --enable-pic --enable-static-libevent --with-libevent-dir="$I" --enable-static-openssl --with-openssl-dir="$I" --enable-static-zlib --with-zlib-dir="$I" \
    --disable-zstd --disable-lzma --disable-module-relay --disable-asciidoc --disable-tool-name-check --disable-manpage --disable-html-manual --disable-system-torrc --disable-unittests --disable-systemd --disable-seccomp && ! grep -E '^#define ENABLE_GPL' orconfig.h && make -j2 libtor.a)
  $CC $CFLAGS -shared -o libzwergtor.so ../../tor.c -Itor/src -Wl,--gc-sections -Wl,--exclude-libs,ALL -Wl,-z,max-page-size=16384 -Wl,--no-undefined tor/libtor.a -Linst/lib -levent -lssl -lcrypto -lz -lm -llog -ldl
  $STRIP libzwergtor.so
  mkdir -p "../../../app/src/main/jniLibs/$abi" && cp libzwergtor.so "../../../app/src/main/jniLibs/$abi/"
)
for abi in "${@:-arm64-v8a armeabi-v7a x86_64}"; do for x in $abi; do
  set +e; one "$x" > "tor-$x.log" 2>&1; bad=$?; set -e
  [ $bad = 0 ] || { tail -n 30 "tor-$x.log"; exit 1; }
done; done
