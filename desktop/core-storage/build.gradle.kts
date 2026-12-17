plugins {
    alias(libs.plugins.desktop.multiplatform)
    alias(libs.plugins.desktop.serialization)
    alias(libs.plugins.desktop.ksp)
}

// KSP inspects physical source roots. Keep the Android database class outside its inputs.
val androidSchemaSources by tasks.registering(Sync::class) {
    from("../../app/src/main/java") {
        include("com/euthopiar/data/local/*Dao.kt", "com/euthopiar/data/local/*Entity.kt")
    }
    into(layout.buildDirectory.dir("sharedSchema"))
}

kotlin {
    jvm("desktop")
    sourceSets {
        val commonMain by getting {
            dependencies {
                api(libs.desktop.json)
                api(libs.desktop.coroutines)
                api(libs.desktop.room)
                api(libs.desktop.sqlite)
            }
        }
        val desktopMain by getting {
            kotlin.srcDir(androidSchemaSources)
        }
    }
}

dependencies { add("kspDesktop", libs.desktop.compiler) }
ksp { arg("room.schemaLocation", file("schemas").absolutePath) }
