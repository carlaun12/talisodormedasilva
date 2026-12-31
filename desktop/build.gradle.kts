import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("org.jetbrains.kotlin.jvm")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.compose")
    id("org.jetbrains.compose.hot-reload")
    id("com.google.devtools.ksp")
}

tasks.withType<org.jetbrains.compose.reload.gradle.ComposeHotRun>().configureEach {
    mainClass.set("com.clearly.DesktopKt")
    isAutoReloadEnabled.set(true)
}

kotlin {
    compilerOptions { jvmTarget = JvmTarget.JVM_17 }
    sourceSets["main"].kotlin {
        srcDir("../app/src/main/kotlin")
        exclude(
            "com/clearly/ClearlyApplication.kt",
            "com/clearly/MainActivity.kt",
            "com/clearly/data/DatabaseAndroid.kt",
            "com/clearly/data/DatabaseStorage.kt",
            "com/clearly/data/Dependencies.kt",
            "com/clearly/data/Reminders.kt",
            "com/clearly/ui/ClearlyViewModel.kt",
            "com/clearly/ui/**/Android*.kt",
            "com/clearly/ui/screens/DatabaseStorageDialog.kt",
            "com/clearly/ui/components/Previews.kt",
        )
    }
    sourceSets["main"].resources.srcDir("../app/src/main/res")
    sourceSets["main"].resources.include(
        "drawable/*.xml",
        "drawable-nodpi/card_santander.png",
        "font/*.ttf",
    )
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

compose.desktop {
    application {
        mainClass = "com.clearly.DesktopKt"
        nativeDistributions {
            packageName = "Clearly"
            includeAllModules = true
        }
    }
}

ksp {
    arg("room.schemaLocation", layout.buildDirectory.dir("schemas").get().asFile.absolutePath)
}

dependencies {
    implementation(compose.desktop.currentOs)
    implementation("org.jetbrains.compose.material3:material3:1.9.0")
    implementation("org.jetbrains.androidx.navigation:navigation-compose:2.9.1")
    implementation("androidx.room:room-runtime:2.8.4")
    ksp("androidx.room:room-compiler:2.8.4")
    implementation("androidx.sqlite:sqlite-bundled:2.6.2")
    implementation("javax.inject:javax.inject:1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.10.2")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
}
