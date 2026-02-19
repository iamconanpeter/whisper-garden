# Whisper Garden

Android memory-rhythm MVP where players watch a flower sequence, replay it from memory, and clear rounds with score and star mastery.

## Local setup

```bash
export JAVA_HOME=/home/openclaw/.openclaw/workspace/.local/jdk-17
export ANDROID_SDK_ROOT=/home/openclaw/.openclaw/workspace/.local/android-sdk
export PATH=$JAVA_HOME/bin:$PATH
./gradlew test assembleDebug
```

## Run on device/emulator

```bash
./gradlew installDebug
```
