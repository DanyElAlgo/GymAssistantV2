// Pure Kotlin/JVM module: the analysis domain must not depend on Android (ADR-0010),
// so its JUnit tests run on the desktop over recorded poses (RNF-18).
plugins {
    id("org.jetbrains.kotlin.jvm")
    // Test-only helpers shared with the app's instrumented tests (SCRUM-59); never in the app.
    `java-test-fixtures`
}

kotlin {
    jvmToolchain(17)
}

// Desktop-only programs over the core, such as the video tool's analysis step (ADR-0014).
// They never reach the app, which depends on the main source set alone.
val tools: SourceSet by sourceSets.creating {
    compileClasspath += sourceSets.main.get().output
    runtimeClasspath += sourceSets.main.get().output
}
configurations[tools.implementationConfigurationName].extendsFrom(configurations.implementation.get())

dependencies {
    // The rules file is JSON (Diseño §8.5); only the element tree is used, so no compiler plugin.
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")

    testImplementation(platform("org.junit:junit-bom:5.13.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

val rulesDir = rootProject.file("../assets/rules").absolutePath

tasks.test {
    useJUnitPlatform()
    // Tests read the rules files the app ships, from the repository's assets/rules.
    systemProperty("rulesDir", rulesDir)
}

// Completes landmark recordings with what the core finds in them; see tools/video_recordings.
// Usage: ./gradlew :analysis-core:analyzeRecordings --args="<rules version> <output dir> <recording>..."
tasks.register<JavaExec>("analyzeRecordings") {
    description = "Replays landmark recordings through the analysis core and writes them gzipped, analysed."
    classpath = tools.runtimeClasspath
    mainClass.set("io.github.danyelalgo.gymassistant.analysis.tools.AnalyzeRecordingsKt")
    systemProperty("rulesDir", rulesDir)
}
