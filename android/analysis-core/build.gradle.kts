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
// The tools are the core's own programs, so they share its internal helpers, such as median.
kotlin.target.compilations.getByName("tools").associateWith(kotlin.target.compilations.getByName("main"))

// The tools' measurements are tested with the core's (RNF-18).
sourceSets.test {
    compileClasspath += tools.output
    runtimeClasspath += tools.output
}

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

// The set frame rate of research-build recordings, for RNF-02 and RNF-03 (SCRUM-55).
// Usage: ./gradlew :analysis-core:setFrameRates --args="<recording or directory>..."
tasks.register<JavaExec>("setFrameRates") {
    description = "Prints the set frame rate of each landmark recording and, per model, whether every set reached 15."
    classpath = tools.runtimeClasspath
    mainClass.set("io.github.danyelalgo.gymassistant.analysis.tools.SetFrameRatesKt")
}

// The repetitions of analysed recordings and the errors the app counted in each (SCRUM-70).
// Usage: ./gradlew :analysis-core:repetitionErrors --args="<recording or directory>..."
tasks.register<JavaExec>("repetitionErrors") {
    description = "Prints each recording's repetitions with their posture errors, the correct share and each error's share."
    classpath = tools.runtimeClasspath
    mainClass.set("io.github.danyelalgo.gymassistant.analysis.tools.RepetitionErrorsKt")
    systemProperty("rulesDir", rulesDir)
}

// What the lat pulldown's posture rules measure in each repetition, to read thresholds off (SCRUM-68).
// Usage: ./gradlew :analysis-core:postureMeasures --args="<rules version> <recording or directory>..."
tasks.register<JavaExec>("postureMeasures") {
    description = "Prints the wrist's position behind the ear and the trunk's lean in each lat pulldown repetition."
    classpath = tools.runtimeClasspath
    mainClass.set("io.github.danyelalgo.gymassistant.analysis.tools.PostureMeasuresMainKt")
    systemProperty("rulesDir", rulesDir)
}

// The latency of research-build recordings from a logcat saved during the sets, for RNF-01; see docs/phone-measurement.md.
// Usage: ./gradlew :analysis-core:setLatencies --args="<logcat file> <recording or directory>..."
tasks.register<JavaExec>("setLatencies") {
    description = "Prints each recording's median latency from the app's performance log saved during its set."
    classpath = tools.runtimeClasspath
    mainClass.set("io.github.danyelalgo.gymassistant.analysis.tools.SetLatenciesKt")
}

// The primary angle of the author's videos with Lite against Full (SCRUM-55); see tools/video_recordings.
// Usage: ./gradlew :analysis-core:compareVariants --args="<Full directory> <Lite directory>"
tasks.register<JavaExec>("compareVariants") {
    description = "Prints the per-frame primary angle difference between the Full and Lite recordings of the same videos."
    classpath = tools.runtimeClasspath
    mainClass.set("io.github.danyelalgo.gymassistant.analysis.tools.CompareVariantsKt")
}
