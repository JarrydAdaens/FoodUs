---
name: sbom
description: Software bill of materials for the FoodUs Android app - modules, toolchain, direct dependencies, and external data services.
metadata:
  version: "2.0"
  owner: "Jarryd Adaens"
  repo: "FoodUs (fork of maksimowiczm/FoodYou)"
  app_version: "3.2.57.5"
  generated: "2026-12-21"
---

# Software Bill of Materials

[Back to wiki home](home.md) | [Design Specification](../design.md)

Source of truth for versions is `gradle/libs.versions.toml`. Regenerate this page from the catalog
when dependencies change; do not hand-edit versions here without updating the catalog first.

## Product

| Field | Value |
| --- | --- |
| Name | FoodUs |
| Version | 3.2.57.5 (versionCode 152) |
| License | GPL-3.0 |
| Application ID | `io.github.jarrydadaens.foodus` |
| Platforms | Android (min SDK 28, target SDK 36, compile SDK 37.2); iOS targets (`iosArm64`, `iosSimulatorArm64`) outside this Android review |
| Upstream | [maksimowiczm/FoodYou](https://github.com/maksimowiczm/FoodYou) by Mateusz Maksimowicz |

## First-Party Modules

| Module | Purpose |
| --- | --- |
| `:app` | Main KMP application (feature slices, DI, navigation, UI) |
| `:shared:barcodescanner` | Camera barcode scanning |
| `:shared:resources` | Shared localized string/image resources |

## Direct dependencies and build plugins

The December 2026 review compares the previous catalog with stable releases on Google Maven,
Maven Central and the Gradle Plugin Portal. The table groups libraries and plugins that share a
version. The Android build uses JDK 21, Gradle 9.9.4 and SDK Build Tools 37.0.0.

| Catalog key | Previous | Selected | Libraries and plugin IDs |
| --- | --- | --- | --- |
| `accompanistPermissions` | 0.37.3 | 0.37.3 | `com.google.accompanist:accompanist-permissions` |
| `activityCompose` | 1.12.4 | 1.13.1 | `androidx.activity:activity-compose` |
| `agp` | 8.13.2 | 9.5.3 | `com.android.kotlin.multiplatform.library`, `com.android.application`, `com.android.library` |
| `androidx-testCore` | 1.7.0 | 1.7.0 | `androidx.test:core`, `androidx.test:core-ktx` |
| `androidx-testExt` | 1.3.0 | 1.3.0 | `androidx.test.ext:junit` |
| `appcompatVersion` | 1.7.1 | 1.8.0 | `androidx.appcompat:appcompat` |
| `colorpickerCompose` | 1.1.3 | 1.3.0 | `com.github.skydoves:colorpicker-compose` |
| `composeMultiplatform` | 1.10.1 | 1.13.0 | `org.jetbrains.compose.components:components-resources`, `org.jetbrains.compose.foundation:foundation`, `org.jetbrains.compose.runtime:runtime`, `org.jetbrains.compose.ui:ui`, `org.jetbrains.compose.ui:ui-tooling`, `org.jetbrains.compose` |
| `composeMultiplatformMaterial3` | 1.11.0-alpha03 | 1.13.0 | `org.jetbrains.compose.material3:material3` |
| `composeNavigation` | 2.9.2 | 2.10.0 | `org.jetbrains.androidx.navigation:navigation-compose` |
| `composeNavigationevent` | 1.0.1 | 1.1.0 | `org.jetbrains.androidx.navigationevent:navigationevent-compose` |
| `datastorePreferences` | 1.2.0 | 1.3.0 | `androidx.datastore:datastore-preferences-core` |
| `gmazzoBuildConfig` | 6.0.7 | 6.1.2 | `com.github.gmazzo.buildconfig` |
| `koin` | 4.1.1 | 4.2.2 | `io.insert-koin:koin-android`, `io.insert-koin:koin-compose`, `io.insert-koin:koin-compose-viewmodel` |
| `kotlin` | 2.3.10 | 2.5.0 | `org.jetbrains.kotlin:kotlin-test`, `org.jetbrains.kotlin.plugin.compose`, `org.jetbrains.kotlin.plugin.serialization`, `org.jetbrains.kotlin.multiplatform` |
| `kotlinxDatetime` | 0.7.1 | 0.8.0 | `org.jetbrains.kotlinx:kotlinx-datetime` |
| `kotlinxSerializationJson` | 1.10.0 | 1.13.0 | `org.jetbrains.kotlinx:kotlinx-serialization-json` |
| `ksp` | 2.3.4 | 2.3.16 | `com.google.devtools.ksp` |
| `ktor` | 3.4.0 | 3.6.3 | `io.ktor:ktor-client-content-negotiation`, `io.ktor:ktor-server-cio`, `io.ktor:ktor-client-core`, `io.ktor:ktor-client-darwin`, `io.ktor:ktor-client-okhttp`, `io.ktor:ktor-serialization-kotlinx-json` |
| `materialIconsExtended` | 1.7.3 | 1.7.3 | `org.jetbrains.compose.material:material-icons-extended` |
| `materialKolor` | 4.1.1 | 6.1.0 | `com.materialkolor:material-kolor-material3` |
| `paging3` | 3.4.1 | 3.5.3 | `androidx.paging:paging-common`, `androidx.paging:paging-compose` |
| `reorderable` | 3.0.0 | 3.1.0 | `sh.calvin.reorderable:reorderable` |
| `room` | 2.8.4 | 2.8.5 | `androidx.room:room-compiler`, `androidx.room:room-paging`, `androidx.room:room-runtime`, `androidx.room:room-testing`, `androidx.room` |
| `runner` | 1.7.0 | 1.7.0 | `androidx.test:runner` |
| `shimmer` | 1.3.3 | 1.5.0 | `com.valentinilk.shimmer:compose-shimmer` |
| `sqliteAndroid` | Requery 3.49.0 | 0.16.0 | `com.osmerion.sqlite.android:sqlite-android` |
| `sqliteBundled` | 2.6.2 | 2.7.1 | `androidx.sqlite:sqlite-bundled` |
| `zxingAndroidEmbedded` | 4.3.0 | 4.3.0 | `com.journeyapps:zxing-android-embedded` |
| `zxingCore` | 3.4.1 (indirect) | 3.6.0 | `com.google.zxing:core` |

### Selection notes

- Kotlinx Datetime 0.9.0 references `java.time.zone.ZoneRulesProvider` in
  `JvmTimeZone.toString()`. Android's R8 release build failed on this class.
  Version 0.8.0 avoids the reference and still upgrades the previous version.
- Android 9 through 13 use [Osmerion SQLite](https://github.com/Osmerion/sqlite-android/releases/tag/v0.16.0)
  in place of [Requery](https://github.com/requery/sqlite-android/issues/212).
  Android 14 and up use platform SQLite. The AndroidX bundled driver is a test dependency.
- MaterialKolor moved to its Material 3 artifact. ZXing Embedded selected Core 3.4.1
  transitively, so the scanner now selects Core explicitly.
- The mixed Kotlin Multiplatform app and scanner still use the legacy Android Gradle
  Plugin integration. Migrate these modules before removing the AGP 9 compatibility flags.
- Room compiler, Kotlin Test, Room Testing, AndroidX Test, Compose tooling and build
  plugins have build, development or test roles. The Darwin client is for iOS.
  For the Android release graph, run
  `./gradlew :app:dependencies --configuration releaseRuntimeClasspath`.
  Gradle resolves indirect versions using the parent libraries' constraints. In particular,
  AndroidX, Kotlin, Kaml and SnakeYAML components can trail their standalone releases.

## Data sources and optional connections

| Service | Purpose |
| --- | --- |
| Open Food Facts | Community food product lookup |
| USDA FoodData Central | Food composition lookup with a user-supplied key |
| Swiss Food Composition Database | Imported food data |
| AI providers | User-configured AI features |
| Private multiplayer relay | Sharing on a trusted private service |
| Experimental MCP server | Optional local network access without authentication or encryption |

The direct inventory excludes transitive packages and is not a third-party license audit.
Dependencies come from Google Maven, Maven Central and the Gradle Plugin Portal.
