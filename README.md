# JARVI AI

A personal AI assistant for Android that works in Hinglish. It combines on-device AI with online AI providers, understands voice commands and can operate the phone.

## Features

| Area | What it does |
|---|---|
| Chat | Online providers (Gemini, Groq, OpenRouter, Cerebras, Mistral or any OpenAI-compatible server) with automatic fallback |
| Offline AI | Downloadable on-device models (LiteRT-LM) |
| Voice | Mic input, spoken replies, offline voice option, floating assistant |
| Phone control | Open apps, alarms, calls, SMS and WhatsApp, screen reading and tapping (Accessibility) |
| Daily use | Reminders, routines, to-dos, daily brief, trip planning |
| Files | Questions about photos, text files and PDFs |
| Memory | Saved on the phone, can be viewed, edited and deleted |

## Safety and privacy

- API keys are encrypted with Android Keystore and are never part of the code.
- Network traffic is HTTPS only.
- Calls and messages ask for confirmation. Some confirmations can be changed in settings.
- Online AI receives what you send it, including attached photos and PDFs. Offline models keep the chat on the phone.

## Build

Push to `main`, then open **Actions → Build APK**. Unit tests run first; if they pass, download the `Jarvis-APK` artifact.

Requires Android 8.0 or newer. Built and tested by the author on a Redmi phone.

To build locally: JDK 17 and Gradle 8.7, then `gradle testDebugUnitTest assembleDebug`.

## Code layout

See [docs/STRUCTURE.md](docs/STRUCTURE.md).

## Known limitations

- No wake word; listening is started by the user.
- No on-device UI tests yet.
- Some screen automation depends on the other app's layout and can fail after that app updates.
- Small offline models are weaker than online ones, especially in Hindi.

## License

Open source under the [MIT License](LICENSE). Free to use, change and share; keep the copyright notice.
Third-party components keep their own licences (see [docs/THIRD_PARTY_NOTICES.md](docs/THIRD_PARTY_NOTICES.md)).
