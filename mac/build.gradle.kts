import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.compose)
    id("org.jetbrains.compose") version "1.8.0"
}

kotlin {
    jvmToolchain(17)
    // The platform-independent logic (threading, quote splitting) is shared with the Android app.
    sourceSets.main { kotlin.srcDir("../core-domain/src/main/kotlin") }
}

val fxPlatform: String = run {
    val os = System.getProperty("os.name").lowercase()
    val arch = System.getProperty("os.arch").lowercase()
    when {
        os.contains("mac") -> if (arch.contains("aarch64") || arch.contains("arm")) "mac-aarch64" else "mac"
        os.contains("win") -> "win"
        else -> "linux"
    }
}
val fxVersion = "21.0.5"

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)
    implementation(libs.coroutines.core)
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:${libs.versions.coroutines.get()}")
    implementation("org.json:json:20240303")
    // Rich text editor for formatted emails (bold, colours, lists…); exports HTML.
    implementation("com.mohamedrejeb.richeditor:richeditor-compose:1.0.0-rc13")
    implementation("com.sun.mail:javax.mail:1.6.2")
    implementation("javax.activation:activation:1.1.1")
    for (m in listOf("base", "graphics", "controls", "media", "web", "swing")) {
        implementation("org.openjfx:javafx-$m:$fxVersion:$fxPlatform")
    }
}

// One version for the Android and Mac apps: version.txt in the repository root.
val appVersion = file("../version.txt").readText().trim()

compose.desktop {
    application {
        mainClass = "com.foldmail.app.MainKt"
        jvmArgs += listOf("-Xmx1g", "-Dapple.awt.application.appearance=system", "-Dfoldmail.version=$appVersion")
        nativeDistributions {
            targetFormats(TargetFormat.Dmg)
            packageName = "FoldMail"
            packageVersion = appVersion
            description = "FoldMail – e-mail ako chat"
            includeAllModules = true
            macOS {
                bundleID = "com.foldmail.mac"
                dockName = "FoldMail"
                iconFile.set(project.file("icons/foldmail.icns"))
            }
        }
        buildTypes.release.proguard { isEnabled.set(false) }
    }
}
