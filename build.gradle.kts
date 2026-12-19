import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

val kotlin_version = "2.5.0"
val logback_version: String = "1.6.10"
val postgres_version: String = "42.7.15"
val h2_version: String = "2.5.252"
val kotlinx_html_version: String = "0.12.0"
val flyway_version: String = "13.15.0"
val arrow_version: String = "2.4.0"

plugins {
    kotlin("jvm") version "2.5.0"
    id("io.ktor.plugin") version "3.6.3"
    id("org.jetbrains.kotlin.plugin.serialization") version "2.5.0"
}

group = "com.example"
version = "0.0.1"

application {
    mainClass.set("io.ktor.server.netty.EngineMain")

    val isDevelopment: Boolean = project.ext.has("development")
    applicationDefaultJvmArgs = listOf("-Dio.ktor.development=$isDevelopment")
}

repositories {
    mavenCentral()
    maven { url = uri("https://maven.pkg.jetbrains.space/kotlin/p/kotlin/kotlin-js-wrappers") }
}

dependencies {
    implementation("io.ktor:ktor-server-core-jvm")
    implementation("io.ktor:ktor-serialization-kotlinx-json")
    implementation("io.ktor:ktor-serialization-kotlinx-json-jvm")
    implementation("io.ktor:ktor-server-content-negotiation-jvm")
    implementation("io.ktor:ktor-client-core")
    implementation("io.ktor:ktor-client-cio")
    implementation("io.ktor:ktor-client-content-negotiation-jvm")
    implementation("org.postgresql:postgresql:$postgres_version")
    implementation("com.h2database:h2:$h2_version")
    implementation("com.github.seratch:kotliquery:1.9.1")
    implementation("com.zaxxer:HikariCP:7.1.0")
    implementation("org.flywaydb:flyway-core:$flyway_version")
    implementation("org.flywaydb:flyway-database-postgresql:$flyway_version")
    implementation("io.ktor:ktor-server-html-builder-jvm")
    implementation("org.jetbrains.kotlinx:kotlinx-html-jvm:$kotlinx_html_version")
    implementation("io.ktor:ktor-server-call-logging-jvm")
    implementation("io.ktor:ktor-server-cors-jvm")
    implementation("io.ktor:ktor-server-compression-jvm")
    implementation("io.ktor:ktor-server-host-common-jvm")
    implementation("io.ktor:ktor-server-status-pages-jvm")
    implementation("io.ktor:ktor-server-auto-head-response-jvm")
    implementation("io.ktor:ktor-server-sessions-jvm")
    implementation("io.ktor:ktor-server-sessions")
    implementation("io.ktor:ktor-server-auth")
    implementation("io.ktor:ktor-server-rate-limit")
    implementation("io.ktor:ktor-server-netty-jvm")
    implementation("io.ktor:ktor-network-jvm")
    implementation("ch.qos.logback:logback-classic:$logback_version")
    implementation("io.ktor:ktor-server-config-yaml")
    implementation("io.arrow-kt:arrow-core:$arrow_version")
    implementation("io.arrow-kt:arrow-fx-coroutines:$arrow_version")
    implementation("org.mindrot:jbcrypt:0.4")
    implementation("org.apache.commons:commons-compress:1.28.0")
    implementation("com.sksamuel.scrimage:scrimage-core:4.7.0")
    implementation("org.apache.xmlgraphics:batik-transcoder:1.20")
    implementation("org.apache.xmlgraphics:batik-codec:1.20")
    implementation("org.jetbrains:markdown:0.7.18")
    implementation("org.jsoup:jsoup:1.24.1")
    implementation("org.jetbrains.kotlinx:kotlinx-datetime:0.9.0-0.6.x-compat")
    implementation("io.github.g0dkar:qrcode-kotlin:4.5.0")
    implementation("com.github.docker-java:docker-java:3.7.1")
    implementation("com.github.docker-java:docker-java-transport-httpclient5:3.7.1")
    testImplementation("io.ktor:ktor-server-test-host-jvm")
    testImplementation("org.jetbrains.kotlin:kotlin-test-junit:$kotlin_version")
    testImplementation("it.skrape:skrapeit:1.2.2")
    implementation(kotlin("stdlib-jdk8"))
    implementation(kotlin("reflect"))
}

kotlin {
    jvmToolchain(21)
}

tasks.register("generateBuildInfo") {
    val outputDir = layout.buildDirectory.dir("generated/resources/build-info")
    outputs.dir(outputDir)
    doLast {
        val dir = outputDir.get().asFile
        dir.mkdirs()
        val timestamp = ProcessBuilder("date", "-u", "+%Y-%m-%dT%H:%M:%SZ")
            .start().inputStream.bufferedReader().readText().trim()
        dir.resolve("build-info.properties").writeText("build.timestamp=$timestamp\n")
    }
}

// The design system (the designsystem/ submodule, https://github.com/ilkkahanninen/designsystem): the three folders an
// app serves, copied into the resources under ds/ with their layout kept, and served at /ds/<build version>/.
// Never edited here: a change is made in the design system.
// -PdesignSystem=../designsystem builds against a working copy instead, to try a change there before it's committed.
val designSystemDir = (findProperty("designSystem") as String?)?.let { file(it) } ?: file("designsystem")

tasks.named<ProcessResources>("processResources") {
    dependsOn("generateBuildInfo")
    doFirst {
        // The Dockerfile's first stage builds with only the build files, to cache the dependencies. It has no
        // sources and needs no design system.
        if (file("src/main/kotlin").exists()) {
            require(designSystemDir.resolve("dist/tokens.css").exists()) {
                "No design system in $designSystemDir: run `git submodule update --init`"
            }
        }
    }
    from(designSystemDir) {
        include("dist/**", "fonts/**", "components/*.js")
        into("ds")
    }
}

// Visual tests (src/visualTest, VisualTest.kt): the whole app on a real port with fixed content and a fixed clock,
// every screen opened in headless Chromium at four widths and run through the design system's audit
// (designSystemDir/audit/audit.js). Screenshots and findings go to build/reports/visual. Part of `check`, and run in CI.
// It uses the tests' database (tests.yaml: DB_HOST, DB_PORT, DB_DATABASE) and resets it, so run it alone.
//   ./gradlew visualTest
//   ./gradlew visualTest -Dscreen=login              the screens whose name holds "login" (or -Pscreen=...)
//   ./gradlew visualTest -Dscreen=vote,admin-timer   several
//   DS_SCREENS=enforced ./gradlew visualTest          only the enforced screens, the ones that can fail it
testing {
    suites {
        register<JvmTestSuite>("visualTest") {
            useJUnitJupiter()
            dependencies {
                implementation(project())
                implementation("com.microsoft.playwright:playwright:1.66.1")
                implementation("org.jetbrains.kotlin:kotlin-test-junit5")
            }
            targets.all {
                testTask.configure {
                    description = "Opens every screen in a browser and runs the design system's audit on it."
                    systemProperty("designSystemDir", designSystemDir.absolutePath)
                    systemProperty("visualReportDir", layout.buildDirectory.dir("reports/visual").get().asFile.absolutePath)
                    systemProperty("visualDataDir", layout.buildDirectory.dir("visual-data").get().asFile.absolutePath)
                    (System.getProperty("screen") ?: findProperty("screen") as String?)?.let { systemProperty("screen", it) }
                    // The same numbers and times on every machine: the server formats some with the JVM's defaults
                    // ("52,0 kB" in a Finnish locale). As in the app's container image.
                    jvmArgs("-Duser.language=en", "-Duser.country=US", "-Duser.timezone=UTC")
                    inputs.dir(designSystemDir.resolve("audit"))
                    outputs.dir(layout.buildDirectory.dir("reports/visual"))
                    // The screens and their content are fixed, but the run is about the browser: never up to date
                    outputs.upToDateWhen { false }
                    shouldRunAfter(tasks.test)
                    dependsOn("installChromium")
                    testLogging { events("failed"); showStandardStreams = true }
                }
            }
        }
    }
}
// The suite builds its content with the app's own services and libraries
configurations["visualTestImplementation"].extendsFrom(configurations.implementation.get())

// Every screen is enforced, so a page that breaks a rule of the design system fails the build
tasks.named("check") { dependsOn(testing.suites.named("visualTest")) }

// Chromium for the visual tests, headless shell only; quick when it is already there
tasks.register<JavaExec>("installChromium") {
    classpath = sourceSets["visualTest"].runtimeClasspath
    mainClass.set("com.microsoft.playwright.CLI")
    args("install", "--only-shell", "chromium")
    if (System.getenv("CI") != null) args("--with-deps")
}

sourceSets {
    main {
        resources.srcDir(layout.buildDirectory.dir("generated/resources/build-info"))
    }
    create("syncHarness") {
        compileClasspath += sourceSets["main"].output
        runtimeClasspath += sourceSets["main"].output
    }
    // The party fixture (src/fixture): a demoparty at any stage, for the visual tests and for ./fixture
    create("fixture") {
        compileClasspath += sourceSets["main"].output
        runtimeClasspath += sourceSets["main"].output
    }
}

configurations["fixtureImplementation"].extendsFrom(configurations["implementation"])
configurations["fixtureRuntimeOnly"].extendsFrom(configurations["runtimeOnly"])
dependencies { "visualTestImplementation"(sourceSets["fixture"].output) }

// ./fixture <stage> [options] sets up a local Partyboi as a demoparty at a given stage (FixtureCli.kt). The script runs
// Java itself, for its own exit status, input and Ctrl+C: this task builds the fixture and tells it the Java and the
// classpath, one on each line.
tasks.register("fixtureLaunch") {
    description = "Builds ./fixture and prints its Java and classpath."
    val classpath = sourceSets["fixture"].runtimeClasspath
    dependsOn(classpath)
    val java = "${System.getProperty("java.home")}/bin/java"
    doLast {
        println(java)
        println(classpath.asPath)
    }
}

val syncHarnessImplementation: Configuration by configurations.getting {
    extendsFrom(configurations["implementation"])
}
val syncHarnessRuntimeOnly: Configuration by configurations.getting {
    extendsFrom(configurations["runtimeOnly"])
}

dependencies {
    syncHarnessImplementation("io.ktor:ktor-client-core")
    syncHarnessImplementation("io.ktor:ktor-client-cio")
    syncHarnessImplementation("io.ktor:ktor-client-content-negotiation-jvm")
    syncHarnessImplementation("io.ktor:ktor-client-encoding")
    syncHarnessImplementation("io.ktor:ktor-serialization-kotlinx-json")
    syncHarnessImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.11.0")
    syncHarnessImplementation("org.jsoup:jsoup:1.24.1")
    syncHarnessImplementation("io.arrow-kt:arrow-core:$arrow_version")
    syncHarnessImplementation(kotlin("stdlib-jdk8"))
}

tasks.register<JavaExec>("syncHarness") {
    group = "verification"
    description = "Run the two-instance sync end-to-end harness against a docker-compose stack."
    mainClass.set("party.jml.partyboi.syncharness.MainKt")
    classpath = sourceSets["syncHarness"].runtimeClasspath
    standardInput = System.`in`
}

tasks.named("shadowJar", com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar::class.java) {
    duplicatesStrategy = DuplicatesStrategy.INCLUDE
    mergeServiceFiles()
}
val compileKotlin: KotlinCompile by tasks
compileKotlin.compilerOptions {
    freeCompilerArgs.set(listOf("-Xannotation-default-target=param-property"))
}

tasks.test {
    // AppCssTest reads the design system's stylesheet and its reserved class names (dist/classes.json)
    systemProperty("designSystemDir", designSystemDir.absolutePath)
    inputs.file(designSystemDir.resolve("dist/classes.json"))
    inputs.file(designSystemDir.resolve("dist/components.css"))
}
