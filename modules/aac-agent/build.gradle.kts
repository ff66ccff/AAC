plugins {
    `java-library`
    id("com.github.johnrengelman.shadow") version "8.1.1"
}

dependencies {
    implementation("org.ow2.asm:asm:9.11.1")
    api(project(":aac-api"))
    api(project(":aac-mapping"))
    api(project(":aac-core"))
    api(project(":aac-game"))
    testImplementation("org.junit.jupiter:junit-jupiter:5.11.4")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.named<Jar>("jar") {
    manifest {
        attributes(
            "Premain-Class" to "dev.aac.agent.AacAgent",
            "Agent-Class" to "dev.aac.agent.AacAgent",
            "Can-Retransform-Classes" to "true",
            "Can-Redefine-Classes" to "false",
            "Implementation-Title" to "AAC Agent",
            "Implementation-Version" to project.version,
        )
    }
}

val shadowJar = tasks.named<com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar>("shadowJar") {
    archiveBaseName.set("aac-agent")
    archiveClassifier.set("")
    archiveVersion.set("")
    mergeServiceFiles()
    relocate("org.objectweb.asm", "dev.aac.agent.lib.asm")
    manifest.inheritFrom(tasks.named<Jar>("jar").get().manifest)
}

// Distribution collects the fat (self-contained) agent jar.
artifacts {
    add("default", shadowJar)
}
