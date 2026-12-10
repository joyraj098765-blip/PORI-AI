# PORI AI project structure

```text
PORI-AI/
├── app/
│   ├── build.gradle.kts
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   └── java/com/poriai/app/
│       │       ├── MainActivity.kt
│       │       ├── PoriAgentWorkerClient.kt
│       │       ├── PoriAiClient.kt
│       │       ├── PoriIntelligenceRuntime.kt
│       │       ├── PoriMultiAgentOrchestrator.kt
│       │       ├── PoriSkillRuntime.kt
│       │       └── other PORI UI, voice, memory and skill modules
│       └── test/
├── worker/
│   └── src/
│       └── index.js
├── supabase/
│   └── migrations/
├── docs/
│   ├── PROJECT_STRUCTURE.md
│   └── WORKER_SETUP.md
├── .github/workflows/
│   └── android.yml
├── README.md
├── build.gradle.kts
└── settings.gradle.kts
```

The Android app and Cloudflare Worker are maintained in this same repository. Agent requests are routed through the Worker; the Android app owns the allowlist, user confirmation, and local execution of supported Android intents.
