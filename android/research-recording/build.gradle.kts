// Pure Kotlin/JVM module for the research build only (ADR-0013): it stores each set's landmark
// recording. Only the `research` flavor depends on it, so the Play build does not contain it,
// and its JUnit tests run on the desktop like the analysis core's (ADR-0010).
plugins {
    id("org.jetbrains.kotlin.jvm")
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    // The recording format is defined only in the core (LandmarkRecordingFormat).
    api(project(":analysis-core"))

    testImplementation(platform("org.junit:junit-bom:5.13.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform()
}
