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
    implementation(libs.desktop.dbus)
    runtimeOnly(libs.desktop.logging)
    if (System.getProperty("os.name") == "Linux") runtimeOnly(libs.desktop.dbusTransport)
    implementation(libs.desktop.jnaplatform)
    implementation(libs.desktop.bc)
    implementation(libs.desktop.mdns)
    implementation(libs.desktop.qr)
    implementation(libs.desktop.cio)
    implementation(libs.desktop.ws)
    testImplementation(kotlin("test-junit"))
}
if (System.getProperty("os.name").startsWith("Windows")) {
    val cpu = if (System.getProperty("os.arch").lowercase() in setOf("aarch64", "arm64")) "ARM64" else "x64"
    val buildDir = layout.buildDirectory.dir("native-smtc/$cpu").get().asFile
    val bridge = buildDir.resolve("Release/euthopiar_smtc.dll")
    val observer = buildDir.resolve("Release/smtc_observer.exe")
    val configureWindowsMedia by tasks.registering(Exec::class) {
        inputs.file("../native/windows-media/CMakeLists.txt")
        outputs.file(buildDir.resolve("CMakeCache.txt"))
        commandLine("cmake", "-S", "../native/windows-media", "-B", buildDir, "-A", cpu)
    }
    val buildWindowsMedia by tasks.registering(Exec::class) {
        dependsOn(configureWindowsMedia)
        inputs.dir("../native/windows-media")
        inputs.file("../tests/stress/smtc-observer.cpp")
        outputs.files(bridge, observer)
        commandLine("cmake", "--build", buildDir, "--config", "Release", "--parallel", "2")
    }
    tasks.withType<JavaExec>().configureEach {
        dependsOn(buildWindowsMedia)
        systemProperty("euthopiar.smtc.library", bridge.absolutePath)
    }
    tasks.test {
        dependsOn(buildWindowsMedia)
        inputs.files(bridge, observer)
        systemProperty("euthopiar.smtc.observer", observer.absolutePath)
        systemProperty("euthopiar.smtc.library", bridge.absolutePath)
    }
    tasks.matching { it.name == "createDistributable" || it.name == "createReleaseDistributable" }.configureEach {
        val variant = if (name == "createDistributable") "main" else "main-release"
        val destination = layout.buildDirectory.file("compose/binaries/$variant/app/Euthopiar/app/${bridge.name}")
        dependsOn(buildWindowsMedia)
        inputs.file(bridge)
        outputs.file(destination)
        doLast { bridge.copyTo(destination.get().asFile, overwrite = true) }
    }
}
val needsWindowsArmSqlite = System.getProperty("os.name").startsWith("Windows") &&
    System.getProperty("os.arch").lowercase() in setOf("aarch64", "arm64")
val sqliteResources = layout.buildDirectory.dir("native-sqlite/resources")
if (needsWindowsArmSqlite) {
    val buildWindowsSqlite by tasks.registering(Exec::class) {
        inputs.files("../scripts/build-sqlite.py", "../native/sqlite/CMakeLists.txt")
        outputs.file(sqliteResources.map { it.file("natives/windows_arm64/sqliteJni.dll") })
        commandLine("python", "../scripts/build-sqlite.py")
    }
    sourceSets.main { resources.srcDir(sqliteResources) }
    tasks.processResources { dependsOn(buildWindowsSqlite) }
}
sourceSets.main {
    resources.srcDir("../LICENSES")
    resources.srcDir("../app/src/main/res/font")
    resources.srcDir("../app/src/main/assets/profiles")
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
            modules("java.net.http", "java.sql", "jdk.crypto.ec", "jdk.httpserver", "jdk.charsets", "jdk.unsupported", "java.management", "jdk.net", "jdk.security.auth")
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
    providers.environmentVariable("EUTHOPIAR_MPV_TEST_DIR").orNull?.let {
        inputs.file(file(it).resolve("libmpv-2.dll"))
        systemProperty("jna.library.path", it)
    }
    providers.gradleProperty("sqliteTestDir").orNull?.let {
        inputs.dir(it)
        systemProperty("androidx.sqlite.driver.bundled.path", it)
    }
    inputs.property("testDbus", providers.environmentVariable("EUTHOPIAR_DBUS_TEST").orElse(""))
    inputs.property("testExternalPlayer", providers.environmentVariable("EUTHOPIAR_EXTERNAL_MPV").orElse(""))
    providers.environmentVariable("EUTHOPIAR_TEST_SEGMENTS").orNull?.let { inputs.dir(it) }
    inputs.property("testVideo", providers.environmentVariable("EUTHOPIAR_TEST_VIDEO").orElse(""))
    testLogging {
        events("failed", "skipped", "passed")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
}
