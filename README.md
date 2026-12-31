# WordLift AI for Android

Offline Hindi and English dictation, an editor, a selected-text action and an optional Android keyboard.

**[Download WordLift 0.2 for Android](https://github.com/ajeetchoubey/wordlift-ai/releases/download/v0.2.0/WordLift-AI-0.2.apk)** · ARM64 · Android 8 or later

## Set up the 0.2 beta

This is a separate, test-signed installation. You can keep the previous app. Models and keyboard settings are private to each installation.

1. Open **WordLift 0.2**. Tap **Get writer** and download either Lite (397 MB) or Standard (1.11 GB) over Wi-Fi. Keep the app open until verification finishes. The bundled voice packs work without this download.
2. In **Settings → Enable optional keyboard**, enable **WordLift 0.2**. Then open **Settings → Choose keyboard** and select **WordLift 0.2**.
3. Open a message field. Type a draft and tap **Professional**. Leave the cursor in the message to use the whole draft or select a passage to rewrite only those words. Some apps may require **Select all**.
4. Review the suggestion. **Replace** checks the text again before committing. **Copy** puts the suggestion on the system clipboard. **Cancel** dismisses the preview. The app never sends messages for you.

Tap **EN** to switch keyboards. The WordLift label on the bottom row is the space bar. The keyboard follows the system theme. To keep your usual keyboard, try selecting text and choosing WordLift 0.2 from the Android selection menu in apps that support it.

## Limits and privacy

Drafts are read for rewriting when you tap an action. Processing runs on your phone. No account is required. Writing models come from Hugging Face. Avoid using sensitive data in this beta. Check names, amounts, dates, and negative statements. Hindi and Hinglish rewrites can change meaning. Text input is limited to 1,600 UTF-16 units per rewrite. Cancelling dismisses the pending result, but the local computation may continue until it finishes.

The beta has no floating overlay. The keyboard layout, in-app downloads and WhatsApp integration still need testing on physical devices.

## Build and attribution

See [Build instructions](BUILD.md) and [third-party licenses](wordlift/assets/licenses.txt). The 0.2 APK reuses the 0.1 native library and voice packs. The Kotlin UI and Android manifest were rebuilt.

- [Telegram TinyASR](https://huggingface.co/TelegramMessenger/TinyASR) and [Rust runtime](https://github.com/dkaraush/tinyasr)
- [Silero VAD](https://github.com/snakers4/silero-vad)
- [llama.cpp](https://github.com/ggml-org/llama.cpp) and [Qwen3](https://github.com/QwenLM/Qwen3), quantized by [Unsloth](https://huggingface.co/unsloth)
