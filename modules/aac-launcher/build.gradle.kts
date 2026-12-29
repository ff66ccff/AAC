import org.gradle.api.tasks.compile.JavaCompile

plugins {
    `java-library`
}

dependencies {
    testImplementation("org.junit.jupiter:junit-jupiter:5.11.4")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

// JDK 21's --release 8 symbol file does not expose the JDK 9+ jdk.attach module.
// Keep Java 8 bytecode and language level while making that JDK module visible.
afterEvaluate {
    tasks.withType<JavaCompile>().configureEach {
        options.release.set(null as Int?)
        options.compilerArgs.addAll(listOf("-source", "8", "-target", "8"))
        classpath = classpath.plus(files("${System.getProperty("java.home")}/jmods/jdk.attach.jmod"))
    }
}
