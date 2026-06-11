plugins {
  java
  application
}

repositories {
  mavenCentral()
}

val restateVersion = "2.6.0"

dependencies {
  annotationProcessor("dev.restate:sdk-api-gen:$restateVersion")

  // Restate SDK (HTTP service endpoint)
  implementation("dev.restate:sdk-java-http:$restateVersion")

  // Ingress client: call Restate from outside a handler (scripts, BP1 idempotency demo)
  implementation("dev.restate:client:$restateVersion")

  // Request identity verification (BP11 request signing)
  implementation("dev.restate:sdk-request-identity:$restateVersion")

  // Logging
  implementation("org.apache.logging.log4j:log4j-api:2.24.1")
  runtimeOnly("org.apache.logging.log4j:log4j-core:2.24.1")

  // JUnit (API & test launcher) + Restate testing (Testcontainers-based, needs Docker)
  testImplementation("org.junit.jupiter:junit-jupiter:5.14.1")
  testRuntimeOnly("org.junit.platform:junit-platform-launcher:1.14.2")
  testImplementation("dev.restate:sdk-testing:$restateVersion")
}

// Each best practice lives in its own numbered top-level folder (e.g. 01-idempotency-keys/).
// Wire every "NN-name/src/main/java" into the single main source set so one app binds all services.
val bestPracticeSrcDirs =
    file(".")
        .listFiles { f -> f.isDirectory && f.name.matches(Regex("""\d{2}-.*""")) }!!
        .map { "${it.name}/src/main/java" }
        .sorted()

sourceSets["main"].java.srcDirs(bestPracticeSrcDirs)

java {
  toolchain {
    languageVersion.set(JavaLanguageVersion.of(17))
  }
}

// Single entry point: binds every best-practice service on :9080.
application {
  mainClass.set("dev.restate.bp.app.App")
}

// The Restate tests use Testcontainers and require a running Docker daemon.
// Keep `./gradlew build` green offline; opt in with `RUN_DOCKER_TESTS=true ./gradlew test`.
tasks.named<Test>("test") {
  useJUnitPlatform()
  onlyIf { System.getenv("RUN_DOCKER_TESTS") == "true" }
}
