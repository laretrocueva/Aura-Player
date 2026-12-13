import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    id("org.jetbrains.kotlin.jvm")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.compose")
}

group = "com.aura.desktop"
version = "2.1.0"

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.9.0")

    // Pure-JVM cross-platform audio decoders (Windows, macOS, Linux — zero native DLL pain)
    implementation("com.googlecode.soundlibs:mp3spi:1.9.5.4")
    implementation("com.googlecode.soundlibs:vorbisspi:1.0.3.3")
    implementation("org.jflac:jflac-codec:1.5.2")

    // Real ID3 / FLAC / OGG metadata & artwork reading + writing
    implementation("net.jthink:jaudiotagger:3.0.1")

    // Portable JSON config, playlists & backup
    implementation("org.json:json:20240303")
}

compose.desktop {
    application {
        mainClass = "com.aura.desktop.MainKt"

        nativeDistributions {
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Exe, TargetFormat.Deb)
            packageName = "AURA Winamp Ultra"
            packageVersion = "2.1.0"
            description = "AURA Desktop — Classic Winamp Meets Aurora Glass OLED Hi-Fi Player"
            vendor = "laretrocueva"

            modules("java.desktop", "java.logging", "java.naming")

            windows {
                menuGroup = "AURA Audio"
                shortcut = true
                dirChooser = true
                perUserInstall = true
                upgradeUuid = "A8F4D9B2-3C71-4E5A-9B01-7D2E4C8A1F03"
            }
            macOS {
                bundleID = "com.aura.musicplayer.desktop"
            }
            linux {
                packageName = "aura-winamp-ultra"
                menuGroup = "AudioVideo"
                shortcut = true
            }
        }
    }
}
