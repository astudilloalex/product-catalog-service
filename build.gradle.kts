plugins {
    java
    id("io.quarkus")
}

repositories { mavenCentral() }

group = "com.alexastudillo"
version = providers.gradleProperty("artifactVersion").orElse("1.0.0-SNAPSHOT").get()

val quarkusVersion = providers.gradleProperty("quarkusVersion").get()

dependencies {
    implementation(enforcedPlatform("io.quarkus.platform:quarkus-bom:$quarkusVersion"))
    listOf(
        "arc", "rest-jackson", "hibernate-reactive-panache", "reactive-pg-client",
        "hibernate-validator", "rest-client-jackson", "smallrye-context-propagation",
        "smallrye-openapi", "smallrye-health", "micrometer-registry-prometheus",
        "messaging-rabbitmq", "scheduler", "flyway", "jdbc-postgresql",
        "logging-json", "opentelemetry"
    ).forEach { implementation("io.quarkus:quarkus-$it") }
    implementation("org.flywaydb:flyway-database-postgresql")

    testImplementation("io.quarkus:quarkus-junit")
    testImplementation("io.quarkus:quarkus-junit-mockito")
    testImplementation("io.quarkus:quarkus-test-vertx")
    testImplementation("org.junit.jupiter:junit-jupiter")
    testImplementation("org.yaml:snakeyaml")
    testImplementation("org.mockito:mockito-core")
    testImplementation("org.testcontainers:testcontainers-postgresql")
    testImplementation("org.testcontainers:testcontainers-rabbitmq")
    testImplementation("io.rest-assured:rest-assured")
    testImplementation("com.tngtech.archunit:archunit-junit5:1.5.0")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

java {
    toolchain { languageVersion = JavaLanguageVersion.of(25) }
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release = 25
    options.compilerArgs.add("-parameters")
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
    systemProperty("java.util.logging.manager", "org.jboss.logmanager.LogManager")
}

tasks.test {
    useJUnitPlatform { excludeTags("integration") }
}

tasks.register<Test>("integrationTest") {
    description = "Runs opt-in Quarkus tests against isolated infrastructure."
    group = "verification"
    testClassesDirs = sourceSets.test.get().output.classesDirs
    classpath = sourceSets.test.get().runtimeClasspath
    useJUnitPlatform { includeTags("integration") }
    shouldRunAfter(tasks.test)
}

tasks.withType<org.gradle.api.tasks.bundling.AbstractArchiveTask>().configureEach {
    isPreserveFileTimestamps = false
    isReproducibleFileOrder = true
}
