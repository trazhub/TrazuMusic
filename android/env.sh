# Source this (Git Bash) before building for Android:  source android/env.sh
export PATH="$PATH:$HOME/.cargo/bin"
export ANDROID_HOME=C:/Users/Garv/Android/Sdk
export ANDROID_NDK_HOME=$ANDROID_HOME/ndk/27.2.12479018
export LIBCLANG_PATH="C:/Program Files/LLVM/bin"   # rquickjs-sys's bindgen needs libclang
source <(cargo ndk-env -t arm64-v8a)
# bindgen also needs the NDK clang's own headers (stdbool.h and friends).
export BINDGEN_EXTRA_CLANG_ARGS_aarch64_linux_android="$BINDGEN_EXTRA_CLANG_ARGS_aarch64_linux_android -isystem $ANDROID_NDK_HOME/toolchains/llvm/prebuilt/windows-x86_64/lib/clang/18/include"
# Link with the NDK's clang directly (cargo-ndk's own linker shim only works under `cargo ndk`).
export CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER="$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/windows-x86_64/bin/aarch64-linux-android26-clang.cmd"
