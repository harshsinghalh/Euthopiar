import org.jetbrains.compose.desktop.application.dsl.AotMode
import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinJvmCompile

plugins {
    alias(libs.plugins.desktop.jvm)
    alias(libs.plugins.desktop.multiplatform) apply false
    alias(libs.plugins.desktop.serialization)
    alias(libs.plugins.desktop.compose)
    alias(libs.plugins.desktop.compiler)
    alias(libs.plugins.desktop.ksp) apply false
}

allprojects {
    tasks.withType<KotlinJvmCompile>().configureEach {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_21)
            allWarningsAsErrors.set(true)
            freeCompilerArgs.add("-Xreturn-value-checker=check")
        }
    }
}
java { targetCompatibility = JavaVersion.VERSION_21; sourceCompatibility = JavaVersion.VERSION_21 }
dependencies {
    subprojects.forEach { implementation(project(it.path)) }
    implementation(libs.desktop.ui)
    implementation(libs.desktop.foundation)
    implementation(libs.desktop.material)
    implementation(libs.desktop.swing)
    implementation(libs.desktop.json)
    implementation(libs.desktop.jna)
    implementation(libs.desktop.jnaplatform)
    implementation(libs.desktop.bc)
    testImplementation(kotlin("test-junit"))
}
sourceSets.main {
    resources.srcDir("../app/src/main/res/font")
}
sourceSets.test { resources.srcDir("../app/schemas") }
kotlin.sourceSets.test { kotlin.srcDir("../tests/stress") }
composeCompiler {
    reportsDestination.set(layout.buildDirectory.dir("compose-reports"))
}
compose.desktop {
    application {
        mainClass = "com.euthopiar.desktop.MainKt"
        jvmArgs += listOf("--enable-native-access=ALL-UNNAMED")
        providers.environmentVariable("EUTHOPIAR_JBR").orNull?.let { javaHome = it }
        buildTypes.release.aot { mode = AotMode.AotPrebuild }
        nativeDistributions {
            targetFormats(TargetFormat.Deb, TargetFormat.Rpm, TargetFormat.Msi, TargetFormat.Exe)
            packageName = "Euthopiar"
            packageVersion = "1.9.2"
            description = "Euthopiar does not host, provide, or distribute media content; all metadata and streams come from third-party plugins and addons configured by the user."
            modules("java.net.http", "java.sql", "jdk.crypto.ec", "jdk.httpserver", "jdk.charsets", "jdk.unsupported", "java.management")
            linux {
                packageName = "euthopiar"
                iconFile.set(project.file("../App logo/Official_Application_logo.png"))
            }
            windows {
                perUserInstall = true
                menu = true
                shortcut = true
                upgradeUuid = "124b18d4-a44a-4357-bc3b-fdb96a26fc2d"
            }
        }
    }
}

tasks.test {
    inputs.property("testVideo", providers.environmentVariable("EUTHOPIAR_TEST_VIDEO").orElse(""))
    testLogging { events("failed", "skipped", "passed") }
}
