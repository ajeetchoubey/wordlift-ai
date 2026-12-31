set -eu
: "${ANDROID_HOME:?Set ANDROID_HOME first}"
mkdir -p tools
cd tools
ln -sfn "$ANDROID_HOME/platforms/android-35" android-35
ln -sfn "$ANDROID_HOME/build-tools/35.0.0" android-15
fetch(){ if [ ! -s "$2" ]; then curl -fLSs --retry 3 "$1" -o "$2.tmp" && mv "$2.tmp" "$2"; fi; }
base=https://repo.maven.apache.org/maven2/org/jetbrains
for name in kotlin-compiler kotlin-stdlib kotlin-reflect kotlin-script-runtime; do
    fetch "$base/kotlin/$name/2.1.20/$name-2.1.20.jar" "$name.jar"
done
fetch "$base/intellij/deps/trove4j/1.0.20200330/trove4j-1.0.20200330.jar" trove.jar
fetch "$base/annotations/24.1.0/annotations-24.1.0.jar" ann.jar
fetch "$base/kotlinx/kotlinx-coroutines-core-jvm/1.8.0/kotlinx-coroutines-core-jvm-1.8.0.jar" coroutine.jar
fetch https://dl.google.com/dl/android/maven2/com/android/tools/r8/8.9.35/r8-8.9.35.jar d8.bin
fetch https://codeload.github.com/ggml-org/llama.cpp/tar.gz/refs/tags/b6500 llama.tar.gz
tar xzf llama.tar.gz
rev=c2e03f26442ab2e4b9e14c3919a85eede2f86d84
fetch "https://codeload.github.com/dkaraush/tinyasr/tar.gz/$rev" asr.tar.gz
mkdir -p asr
tar xzf asr.tar.gz -C asr --strip-components=1 "tinyasr-$rev/src" "tinyasr-$rev/include" "tinyasr-$rev/Cargo.toml"
rustup target add aarch64-linux-android
(cd asr && cargo build --release --features c-api --target aarch64-linux-android)
cd ../wordlift/assets
models=https://huggingface.co/TelegramMessenger/TinyASR/resolve/0b8ad96c026b90e3d47e20fa2b3d7b0c87a68239/models
fetch "$models/hi-mr-ur.tzf.gz" hi.gz
fetch "$models/en-es-it-pt.tzf.gz" en.gz
fetch "$models/silero_vad.onnx.gz" vad.gz
sha256sum -c <<'HASHES'
e3e961db0dfb0fc7508b70015280a1e7aae97d5a458840ca08b7d475e59a94ed  hi.gz
7f2dcfcf16abd076769291aff538afa48ae08697c1ec69b90c7b9896f28b2e20  en.gz
4f4fd094f7d05a852d037c5c190c91fd2c0b87047f4f788da63ad7322e7fbc13  vad.gz
HASHES
mkdir -p ../../build; cd ../../build
fetch https://repo.maven.apache.org/maven2/com/microsoft/onnxruntime/onnxruntime-android/1.22.0/onnxruntime-android-1.22.0.aar ort.aar
echo '04a4617a9c797cf49225595e45b5546081cb34c86ac817581141577d3b7dbfe2  ort.aar' | sha256sum -c -
unzip -p ort.aar classes.jar >ort.jar
unzip -jo ort.aar 'jni/arm64-v8a/*.so'
