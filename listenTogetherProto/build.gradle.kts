import org.gradle.jvm.tasks.Jar

plugins {
    `java-library`
    alias(libs.plugins.protobuf)
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

dependencies {
    api(libs.protobuf.java)
}

sourceSets {
    named("main") {
        proto {
            srcDir(rootProject.file("metroproto"))
        }
    }
}

protobuf {
    protoc {
        artifact = "com.google.protobuf:protoc:${libs.versions.protobufJava.get()}"
    }
}

tasks.named<Jar>("jar") {
    exclude("**/*.proto")
}
