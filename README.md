# PocketChat

A tiny Android chat client for **any OpenAI-compatible API**: OneRouter, OpenRouter, OpenAI,
Groq, DeepSeek, Together, vLLM, a LAN Ollama or LM Studio server — anything that speaks
`/v1/models` and `/v1/chat/completions`.

Built with Kotlin and Jetpack Compose. No analytics, no accounts, no telemetry. Your keys
stay on the device (SharedPreferences).

## Features

- Multiple providers, each with its own name, base URL and API key
- Model list fetched from `GET {base}/models` (supports `data[]`, `models[]` and plain arrays)
- Streaming replies via SSE (`stream: true`), with a non-streaming JSON fallback
- Chat history persisted per provider
- Dark theme, Material 3

## Install

Grab the APK from the [Releases](../../releases) page. The APK is signed with the Android
debug key, so install it from your browser/file manager (allow "install unknown apps").
Requires **Android 8.0+** (API 26).

## First run

A sample provider (OneRouter, `https://llm.onerouter.pro/v1`) is pre-created. Open the gear
icon, edit the provider and paste your API key, then hit **Refresh** to load models and
**Use** to switch to it.

Quick presets in the add-provider dialog:

| Preset | Base URL |
| --- | --- |
| OneRouter | `https://llm.onerouter.pro/v1` |
| OpenRouter | `https://openrouter.ai/api/v1` |
| OpenAI | `https://api.openai.com/v1` |
| Groq | `https://api.groq.com/openai/v1` |
| DeepSeek | `https://api.deepseek.com/v1` |
| Together | `https://api.together.xyz/v1` |
| Ollama / LM Studio | `http://<lan-ip>:11434/v1` |

## Build

The repo is set up for GitHub Actions: every push to `main` builds debug + release APKs and
publishes them to Releases. Locally you need JDK 17 and the Android SDK:

```sh
./gradlew assembleDebug
```
