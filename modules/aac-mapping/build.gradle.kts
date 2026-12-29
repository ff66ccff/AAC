plugins {
    `java-library`
}

dependencies {
    api(project(":aac-api"))
    testImplementation("org.junit.jupiter:junit-jupiter:5.11.4")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.named<ProcessResources>("processResources") {
    from(rootProject.file("mapping")) {
        into("aac/mapping")
    }
}
