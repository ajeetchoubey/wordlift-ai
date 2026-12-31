# Build on Linux x86-64

The beta uses a small command-line build with Kotlin, JNI, Rust and CMake. Run commands from the repository root. Install Java 21, Rust with rustup, CMake, Ninja, curl, unzip, zip, OpenSSL, Python 3 and Android SDK tools first.

Set ANDROID_HOME to your SDK directory. Install platforms;android-35, build-tools;35.0.0 and ndk;27.2.12479018 with sdkmanager. Do not commit your signing files.

    bash prepare.sh
    bash arm.sh
    LOCAL_DEVELOPMENT=1 bash make.sh

The first local development build creates a personal test key under build/. Keep the key and its password private and backed up for subsequent updates. The locally signed build cannot update a copy signed by someone else. The supplied release and new builds can differ due to tool versions and signing.

For the native desktop test, build the host Rust library with cargo build --release --features c-api from tools/asr. Configure wordlift with CMake for the host and build the wordlift target. The CLI takes a GGUF path and reads a formatted prompt on stdin, or accepts a directory containing unpacked voice assets named en, hi and vad, a language code and a raw 16 kHz mono PCM16 file. Smoke.kt contains Kotlin checks for prompt formatting and warnings.

For official beta releases, run `bash make.sh` without the local development flag. It requires the original beta keystore and verifies its certificate fingerprint before signing. Release signing material stays outside the Git repository. Always increment the manifest version code, retain the beta package name and compare certificates with the last APK before publishing.
