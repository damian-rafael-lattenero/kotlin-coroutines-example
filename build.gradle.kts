plugins {
    kotlin("jvm") version "2.5.0"
}

group = "com.example"
version = "1.0.0"

repositories {
    mavenCentral()
}

dependencies {
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.11.0")
    // Lesson 10 (testing) runs runTest in a MAIN source set so every lesson is
    // a plain main(); the test module is the API under demonstration.
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.11.0")
}

// Same JVM shape as kap: built with the newest LTS, bytecode stays 21.
kotlin {
    jvmToolchain(25)
}

// ── One lesson per file, one main per lesson ───────────────────────────────
// runNN executes exactly one lesson; runAll runs all of them, in order.
val lessons = linkedMapOf(
    "run01" to "catalog.Builders",
    "run02" to "catalog.DispatchersDemo",
    "run03" to "catalog.JobsCancellation",
    "run04" to "catalog.ExceptionsDemo",
    "run05" to "catalog.ChannelsDemo",
    "run06" to "catalog.FlowBasics",
    "run07" to "catalog.FlowCombining",
    "run08" to "catalog.HotFlows",
    "run09" to "catalog.ConcurrencyDemo",
    "run10" to "catalog.TestingDemo",
    "run11" to "catalog.InteropDemo",
)

val lessonTasks = lessons.map { (taskName, entryPoint) ->
    tasks.register<JavaExec>(taskName) {
        group = "examples"
        description = "Runs the $entryPoint lesson."
        mainClass.set(entryPoint)
        classpath = sourceSets["main"].runtimeClasspath
    }
}

// mustRunAfter makes runAll's lessons deterministic: 01, 02, ... 11.
lessonTasks.zipWithNext { previous, next ->
    next.configure { mustRunAfter(previous) }
}

tasks.register("runAll") {
    group = "examples"
    description = "Runs every lesson, in order."
    dependsOn(lessonTasks)
}
