set -eu
export PATH="$PWD/tools/android-15:$PATH"
export ANDROID_JAR="$PWD/tools/android-35/android.jar"
mkdir -p build/dex
if [ "${1:-}" != package ]; then
java -XX:ActiveProcessorCount=3 -Xmx1g -cp 'tools/*' org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -no-jdk -classpath "$ANDROID_JAR:tools/kotlin-stdlib.jar:build/ort.jar" -jvm-target 1.8 wordlift/src/*.kt -d build/app.jar
java -cp tools/d8.bin com.android.tools.r8.D8 --min-api 26 --lib "$ANDROID_JAR" --output build/dex build/app.jar tools/kotlin-stdlib.jar build/ort.jar
fi
aapt2 compile --dir wordlift/res -o build/res.zip
aapt2 link -I "$ANDROID_JAR" --manifest wordlift/AndroidManifest.xml -o build/base.apk -A wordlift/assets -0 gz build/res.zip
mkdir -p build/dex/lib/arm64-v8a
cp arm/libwordlift.so build/libonnxruntime*.so build/dex/lib/arm64-v8a/
(cd build/dex; zip -q ../base.apk classes*.dex lib/arm64-v8a/*.so)
zipalign -f -P 16 4 build/base.apk build/aligned.apk
# A missing signing key must never silently create an incompatible release.
if [ "${LOCAL_DEVELOPMENT:-0}" != 1 ]; then
    expected=b3410260fb1cd1027cf184e74df94a4a0314f651e26f8d779222a781a0f3a943
    got=$(keytool -exportcert -keystore build/sign.p12 -storepass:file build/pwd -alias wordlift | sha256sum | cut -d' ' -f1)
    [ "$got" = "$expected" ] || { echo "Missing or mismatched WordLift beta key" >&2; exit 1; }
else
    if [ ! -e build/sign.p12 ]; then
    umask 077; openssl rand -hex 32 > build/pwd
    keytool -genkeypair -alias wordlift -keyalg RSA -keysize 3072 -validity 10000 -keystore build/sign.p12 -storepass:file build/pwd -dname 'CN=WordLift Personal Test'
    fi
fi
apksigner sign --ks build/sign.p12 --ks-pass file:build/pwd --out WordLift-AI-0.4.apk build/aligned.apk
apksigner verify --verbose --print-certs WordLift-AI-0.4.apk
aapt dump badging WordLift-AI-0.4.apk | head -20
