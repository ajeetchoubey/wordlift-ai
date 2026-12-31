# WordLift AI for Android

On-device dictation, rewriting and an optional English keyboard for ARM64 devices running Android 8 or later.

**[Download WordLift 0.3](https://github.com/ajeetchoubey/wordlift-ai/releases/download/v0.3.0/WordLift-AI-0.3.apk)**

## Update or install

Already using 0.2? Open the APK and choose **Update**. Keep your existing installation and its app data. Version 0.3 uses the same package ID, signing certificate and writer files. The older 0.1 app has a separate identity. **Settings → Check for updates** opens the GitHub releases page for manual installation.

For a first installation, choose **Get writer** and select Lite (397 MB) or Standard (1.11 GB). The two speech recognition packs are included. Downloads continue when you switch apps. Allow notifications for progress and a Pause action. After force-stop, interrupted connectivity or a reboot, open Get writer and tap Resume. The app verifies the model before use.

## Keyboard

In WordLift settings, enable the optional keyboard and choose WordLift 0.3. In a compatible text field:

1. Type a message or select part of it. Choose **Fix**, **Professional** or **English**.
2. The toolbar displays progress. Typing while the model works discards its pending result. You can also tap × to dismiss it. Computation may continue until the model finishes.
3. Review the rewrite in your app’s message field. **✓** keeps the change and **×** restores the original. Resolve the preview before typing further. If the field has already changed, the keyboard avoids restoring over newer edits.

**Review before sending.** The preview lives in the host app. That app can save or send the visible draft before you confirm it. WordLift cannot intercept the host app’s Send button. Some editors do not support inline composition or access to the full draft.

Use **😊** for emoji, **?123** for symbols and **2/2** for additional symbols. Double-tap Shift for caps lock. Hold Backspace to repeat or hold the spacebar to switch keyboards. Choose Compact, Standard or Tall in **Settings → Keyboard height**.

## Privacy and limits

Writing and transcription run on the phone. Model downloads use Hugging Face. No account is required. Avoid sensitive text in the beta. Review dates, amounts, names, links and negative statements. Hindi and Hinglish rewriting can change meaning. Each rewrite accepts up to 1,600 UTF-16 units. No floating overlay is used.

The keyboard and background transfer changes need physical-device verification. [Build instructions](BUILD.md) and [third-party licenses](wordlift/assets/licenses.txt) are included.

- [Telegram TinyASR](https://huggingface.co/TelegramMessenger/TinyASR) and [Rust runtime](https://github.com/dkaraush/tinyasr)
- [Silero VAD](https://github.com/snakers4/silero-vad)
- [llama.cpp](https://github.com/ggml-org/llama.cpp) and [Qwen3](https://github.com/QwenLM/Qwen3), quantized by [Unsloth](https://huggingface.co/unsloth)
