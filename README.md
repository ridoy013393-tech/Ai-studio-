# NEXORA AI — Android All-in-One AI Operating System

NEXORA AI is a Kotlin & Jetpack Compose Android application built around a modular AI ecosystem with Firebase Authentication (Google Sign-In), Cloud Firestore, Firebase AI Logic (Gemini), and configurable OpenAI-compatible / OpenRouter adapters.

## Core Modules

- **Home Dashboard**: Quick AI prompt bar, live model status, real Firestore usage counters, notifications preview, recent conversations, and recent projects.
- **Projects**: Filterable project hub (`CODING_STUDIO`, `ANDROID_APP`, `WEBSITE`, `DESKTOP_APP`, `AUTONOMOUS_AGENT`) with ZIP export and direct Studio/APK launch.
- **Create & Autonomous AI Software Engineer**: Multi-step AI project architect with explicit approval gate, structured file generation, security review notes, and Firestore persistence.
- **AI Chat**: Streaming multi-turn conversations, rename/delete/search history, Markdown & syntax-highlighted code blocks, image/PDF/document attachments, Bangla (`বাংলা`) & English modes, and Markdown export.
- **Coding Studio IDE**: Multi-tab file explorer, syntax highlighting, search & replace, templates across 18 languages, AI code review/explain/refactor/test/doc generation, JSON/static validator, file import, and ZIP export.
- **Builders**: Android App Builder, APK & AAB Build Manager (project diagnostics, external Gradle build worker integration, and local build guide), Website Builder (with live WebView HTML preview), and Desktop Software Builder.
- **Document AI & AI Research**: Zero-permission SAF document picker supporting PDF, DOCX, XLSX, PPTX, TXT, CSV, JSON, Markdown, and source code; plus Wikipedia-backed live evidence research with non-fabricated citations.
- **Image Generator & Voice Assistant**: Gemini Nano Banana image synthesis with MediaStore gallery saving, and Android `SpeechRecognizer` + `TextToSpeech` voice assistant.
- **Management**: Notifications Center (in `More`), Model Selection & Custom Provider Adapter tester, Real Usage Dashboard, Settings (Dark/Light/System theme, EN/BN language, data export, account deletion), and Help & Support.

## Architecture & Security

- **Authentication**: Google Sign-In via Jetpack `CredentialManager` (`GetSignInWithGoogleOption`).
- **Database**: Cloud Firestore (`ai-studio-android-nexoraai-48842a68-19dd-4e50-9d74-336ff405c81c`) with strict `/users/{userId}/...` ownership rules (`firestore.rules`).
- **AI Security**: Firebase AI Logic (`Firebase.ai`) attested with Firebase App Check (`configureAppCheck(this, intent)`). Optional third-party API keys are stored locally in DataStore Preferences and never hardcoded.

## Local Setup & Build Instructions

1. Ensure `app/google-services.json` and `app/src/main/res/values/firebase_applet_config.xml` are present (provisioned by AI Studio Firebase setup).
2. If building from a fresh GitHub clone where `debug.keystore` is not present yet, restore it from `debug.keystore.base64` (keeps the Firebase-registered debug SHA-1):
   ```bash
   base64 -d debug.keystore.base64 > debug.keystore
   ```
3. Build a Debug APK locally (or let `.github/workflows/build-apk.yml` build it automatically on GitHub Actions):
   ```bash
   chmod +x gradlew
   ./gradlew :app:assembleDebug
   ```
4. Build a Release AAB (requires upload keystore credentials):
   ```bash
   ./gradlew bundleRelease
   ```
5. Run Firestore Security Rules tests against the local emulator:
   ```bash
   FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
   ```
6. Run local JVM unit tests:
   ```bash
   ./gradlew :app:testDebugUnitTest
   ```
