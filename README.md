# BedrockGuard — Android UI prototype

Open in Android Studio and allow Gradle sync. GitHub Actions builds a debug APK on pushes to main or manual dispatch.

## Functionality
- User-selected files through Android Storage Access Framework
- Local ZIP entry and bounded text-file heuristic inspection
- No network upload, root, ptrace, memory access, injection, or bypass

## Important
This does **not** scan Minecraft RAM and cannot detect a hidden Ghost Client. Android sandboxing prevents a normal app from reading another app's private process memory. A keyword hit is not proof; a no-hit is not a clean verdict.
