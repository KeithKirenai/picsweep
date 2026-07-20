# Fix Gradle Sync Error: Task 'prepareKotlinBuildScriptModel' not found

The project is failing to sync with the error `Task 'prepareKotlinBuildScriptModel' not found in project ':app'`. This task is typically provided by the Kotlin Gradle plugin to assist the IDE in parsing Kotlin DSL (`.gradle.kts`) files.

## Analysis
The current configuration applies the Android Application plugin and the Compose Compiler plugin, but it appears to be missing the core Kotlin Android plugin (`org.jetbrains.kotlin.android`). Without this plugin, Kotlin-specific tasks required for IDE sync are not registered, leading to the reported error.

## Proposed Changes

### 1. Update Version Catalog [libs.versions.toml](file:///C:/Users/Carlos/AndroidStudioProjects/galleryswiper/gradle/libs.versions.toml)
Add the Kotlin Android plugin definition to the `[plugins]` section.

### 2. Update Root Build File [build.gradle.kts](file:///C:/Users/Carlos/AndroidStudioProjects/galleryswiper/build.gradle.kts)
Declare the Kotlin Android plugin in the top-level `plugins` block with `apply false`.

### 3. Update App Build File [app/build.gradle.kts](file:///C:/Users/Carlos/AndroidStudioProjects/galleryswiper/app/build.gradle.kts)
Apply the Kotlin Android plugin in the `plugins` block.

## Verification Plan

### Automated Tests
- Run `gradle_sync` to verify that the project syncs successfully in the IDE.
- Run `gradle_build("help")` (though it already worked, it's a good baseline).
- Run `gradle_build("assembleDebug")` to ensure the project compiles correctly with the new plugin configuration.

### Manual Verification
- Verify that the IDE no longer reports the `prepareKotlinBuildScriptModel` error.
