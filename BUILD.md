# Build on Linux x86-64

The beta uses a small command-line build with Kotlin, JNI, Rust and CMake. Run commands from the repository root. Install Java 21, Rust with rustup, CMake, Ninja, curl, unzip, zip, OpenSSL, Python 3 and Android SDK tools first.

Set ANDROID_HOME to your SDK directory. Install platforms;android-35, build-tools;35.0.0 and ndk;27.2.12479018 with sdkmanager. Do not commit your signing files.

    bash prepare.sh
    bash arm.sh
    LOCAL_DEVELOPMENT=1 bash make.sh

The first local development build creates a personal test key under build/. Keep the key and its password private and backed up for subsequent updates. The locally signed build cannot update a copy signed by someone else. The supplied release and new builds can differ due to tool versions and signing.

For the native desktop test, build the host Rust library with cargo build --release --features c-api from tools/asr. Configure wordlift with CMake for the host and build the wordlift target. The CLI takes a GGUF path and reads a formatted prompt on stdin, or accepts a directory containing unpacked voice assets named en, hi and vad, a language code and a raw 16 kHz mono PCM16 file. Smoke.kt contains Kotlin checks for prompt formatting and warnings.

For official beta releases, run `bash make.sh` without the local development flag. It requires the original beta keystore and verifies its certificate fingerprint before signing. Release signing material stays outside the Git repository. Always increment the manifest version code, retain the beta package name and compare certificates with the last APK before publishing.

## Model and keyboard tests

The build includes ONNX Runtime Android 1.22.0 for arm64-v8a, with an AAR digest check in prepare.sh. The three Mend weights download on demand. The tokenizer asset is derived from the first 32,000 Unigram vocabulary entries of tokenizer.json at the revision pinned in Engine.kt. Each record stores an unsigned big-endian 16-bit UTF-8 byte count, the UTF-8 bytes and a big-endian 32-bit float score.

After building, run the Kotlin tests from the repository root.

    java -cp 'tools/*' org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -no-jdk -classpath "tools/android-35/android.jar:tools/kotlin-stdlib.jar:build/app.jar" -jvm-target 1.8 Smoke.kt -d build/smoke.jar
    java -cp build/smoke.jar:build/app.jar:tools/kotlin-stdlib.jar SmokeKt

For a device check, install the new APK over the previous beta and confirm the previously selected Qwen model remains ready. In an editable test field, complete "tomor", enter "how are " and select "you". Check that no suggestions appear in password fields. Download Mend, pause and resume it, then try Quick on "She go to school every day." Verify both accept and reject. Repeat with a selection surrounded by emoji and try switching fields before inference finishes. Inspect portrait and landscape bottom-row clearance with gesture and three-button navigation.
