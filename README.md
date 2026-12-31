# WordLift AI for Android

An offline writing assistant with Hindi and English dictation, an editor, Android's selected-text action and an optional English keyboard.

**[Download the signed Android beta](https://github.com/ajeetchoubey/wordlift-ai/releases/download/v0.1.0/WordLift-AI-0.1.apk)** · 68.2 MB · Android 8.0 or later · ARM64

## First use

1. Install the APK and open WordLift AI. Your current keyboard can stay enabled.
2. Choose Hindi or English and tap **Dictate**. Grant microphone access if you want voice input. Tap **Stop** within 60 seconds.
3. For rewriting, tap **Get writer** and choose Lite (397 MB) or Standard (1.11 GB). Keep the app open on Wi-Fi while downloading. The app checks the model's SHA-256 before using it.
4. Pick a writing style and tap **Rewrite**. Review the result before copying or replacing text.

The voice packs are included. Writing models are downloaded from Hugging Face. Voice and writing inference run on the phone. No account or paid service is required.

## Beta status

The APK signature and package were checked. The native engines were exercised on desktop. Android installation, the keyboard, in-app downloads and performance still need phone testing. Hindi and Hinglish are experimental. In tests, the Lite writer sometimes changed meaning or mistranslated text. Check names, amounts, dates and negative statements. Avoid using sensitive text in the beta.

## Build and attribution

See [Build instructions](BUILD.md) and [third-party licenses](wordlift/assets/licenses.txt). The distributed APK is signed with a personal test certificate. Local builds use your own key.

- [Telegram TinyASR](https://huggingface.co/TelegramMessenger/TinyASR) and [Rust runtime](https://github.com/dkaraush/tinyasr)
- [Silero VAD](https://github.com/snakers4/silero-vad)
- [llama.cpp](https://github.com/ggml-org/llama.cpp) and [Qwen3](https://github.com/QwenLM/Qwen3), quantized by [Unsloth](https://huggingface.co/unsloth)
