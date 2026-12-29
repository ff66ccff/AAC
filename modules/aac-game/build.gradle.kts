plugins {
    `java-library`
}

dependencies {
    api(project(":aac-api"))
    implementation(project(":aac-mapping"))
    implementation(project(":aac-core"))
    testImplementation(project(":aac-agent"))
    testImplementation("org.junit.jupiter:junit-jupiter:5.11.4")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

sourceSets {
    named("main") {
        java.srcDir("../../ui/clickgui/src")
    }
}
