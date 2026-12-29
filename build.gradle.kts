import org.gradle.api.tasks.bundling.Zip

plugins {
    base
}

val asmVersion = "9.11.1"
val junitVersion = "5.11.4"

allprojects {
    group = "dev.aac"
    version = (findProperty("aacVersion") as String?) ?: "0.1.0-SNAPSHOT"
}

subprojects {
    apply(plugin = "java-library")

    extensions.configure<JavaPluginExtension> {
        toolchain {
            languageVersion.set(JavaLanguageVersion.of(21))
        }
    }

    tasks.withType<JavaCompile>().configureEach {
        options.encoding = "UTF-8"
        options.release.set(8)
        options.compilerArgs.addAll(listOf("-Xlint:deprecation", "-Xlint:unchecked"))
    }

    tasks.withType<Test>().configureEach {
        useJUnitPlatform()
        testLogging {
            events("passed", "skipped", "failed")
        }
    }
}

// ---------------------------------------------------------------------------
// Distribution: a single, version-stamped zip with agent, launcher, runtime.
// ---------------------------------------------------------------------------
val releaseDir = layout.buildDirectory.dir("release/AAC")

tasks.register<Sync>("collectRelease") {
    dependsOn(":aac-agent:jar", ":aac-launcher:jar", ":aac-game:jar")
    into(releaseDir)
    from(project(":aac-agent").tasks.named("jar")) { into("agent") }
    from(project(":aac-launcher").tasks.named("jar")) { into("launcher") }
    from(project(":aac-launcher").configurations.named("runtimeClasspath")) { into("launcher/lib") }
    from(rootProject.file("tools/mcclasspath.py")) { into("tools") }
    from(rootProject.file("README.md")) { into(".") }
    from(rootProject.file("LICENSE")) { into(".") }
}

tasks.register<Zip>("distZip") {
    dependsOn("collectRelease")
    archiveFileName.set("AAC-${project.version}.zip")
    destinationDirectory.set(layout.buildDirectory.dir("distributions"))
    from(releaseDir)
}

tasks.named("build") {
    dependsOn("distZip")
}
