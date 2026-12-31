# WordLift AI for Android

On-device dictation, rewriting and an optional English keyboard for ARM64 devices running Android 8 or later.

**[Download WordLift 0.4](https://github.com/ajeetchoubey/wordlift-ai/releases/download/v0.4.0/WordLift-AI-0.4.apk)**

## Update or install

Already using 0.2 or 0.3? Open the APK and choose **Update**. Keep your existing installation and its app data. Version 0.4 uses the same package ID, signing certificate and writer files. The older 0.1 app has a separate identity. **Settings → Check for updates** opens the GitHub releases page for manual installation.

The keyboard and word suggestions work immediately. In **Settings → Offline writer**, choose the models you want.

| Action | Model | Download |
|---|---|---|
| Quick | Mend v1 Small for short English corrections | 150 MB |
| Fix, Professional, English and other writing styles | Qwen3 Lite or Standard | 397 MB or 1.11 GB |

Mend is optional. It can run alongside your selected Qwen model. Quick accepts a single line of printable ASCII English up to 512 characters and 120 input tokens. Use Professional for a change of tone. Mend can miss capitalization, punctuation and contractions. Its sessions stay loaded for up to 45 seconds after a correction to reduce repeat startup costs. Using Qwen or voice releases these sessions.

The two speech recognition packs are included. Downloads continue when you switch apps. Allow notifications for progress and a Pause action. After force-stop, interrupted connectivity or a reboot, open Get writer and tap Resume. The app verifies the model before use.

## Keyboard

In WordLift settings, enable the optional keyboard and choose WordLift 0.4. Choose **Standard** keyboard height for the default landscape theme and spacing. Tap a word to complete it or insert the next word. For example, type **how are** followed by a space to suggest **you**. The built-in lexicon contains 20,000 English entries plus common English and Hinglish phrases. It does not learn from your typing. The toolbar switches to a Paste button when no suggestions are available. Only tapping Paste reads plain text from your clipboard.

Tap the microphone for up to 30 seconds of dictation. Grant microphone permission via Dictate in WordLift first and set the spoken language there. Tap Stop to insert a transcript.

In a compatible text field, follow these steps.

1. Type a message or select part of it. Tap the four-square button at the top left. Choose **Quick**, **Fix**, **Professional** or **English**.
2. The toolbar displays progress. Typing while the model works discards its pending result. You can also tap × to dismiss it. Computation may continue until the model finishes.
3. Review the rewrite in your app’s message field. **✓** keeps the change and **×** restores the original. Resolve the preview before typing further. If the field has already changed, the keyboard avoids restoring over newer edits.

**Review before sending.** The preview lives in the host app. That app can save or send the visible draft before you confirm it. WordLift cannot intercept the host app’s Send button. Some editors do not support inline composition or access to the full draft.

Use the smile key for emoji, **?123** for symbols and **2/2** for additional symbols. Double-tap Shift for caps lock. Hold Backspace to repeat or hold the spacebar to switch keyboards. Choose Compact, Standard or Tall in **Settings → Keyboard height**.

## Privacy and limits

Writing and transcription run on the phone. Model downloads use Hugging Face. No account is required. Avoid sensitive text in the beta. Review dates, amounts, names, links and negative statements. Hindi and Hinglish rewriting can change meaning. Each rewrite accepts up to 1,600 UTF-16 units. No floating overlay is used.

The artwork is original. Key sizes vary with screen size, height preference and Android navigation insets. The keyboard, microphone and background transfers need physical-device verification. This project has no affiliation with Google. [Build instructions](BUILD.md) and [third-party licenses](wordlift/assets/licenses.txt) are included.

- [Telegram TinyASR](https://huggingface.co/TelegramMessenger/TinyASR) and [Rust runtime](https://github.com/dkaraush/tinyasr)
- [Silero VAD](https://github.com/snakers4/silero-vad)
- [llama.cpp](https://github.com/ggml-org/llama.cpp) and [Qwen3](https://github.com/QwenLM/Qwen3), quantized by [Unsloth](https://huggingface.co/unsloth)

- [Mend](https://huggingface.co/8bury/mend-v1-small) and [ONNX Runtime](https://github.com/microsoft/onnxruntime) with [additional notices](wordlift/assets/ort-notices.txt)
- [FrequencyWords](https://github.com/hermitdave/FrequencyWords) by Hermit Dave using OpenSubtitles 2018, filtered and truncated. The adapted [word list](wordlift/assets/words.txt) is licensed under [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/).
