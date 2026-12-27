buildscript {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
    dependencies {
        classpath("com.android.tools.build:gradle:9.5.3")
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.4.21")
        classpath("org.jetbrains.kotlin:compose-compiler-gradle-plugin:2.4.21")
        classpath("org.jetbrains.kotlin:kotlin-serialization:2.4.21")
        classpath("com.google.devtools.ksp:symbol-processing-gradle-plugin:2.3.16")
    }
    configurations.classpath {
        resolutionStrategy.force(
            "com.google.guava:guava:33.8.0-jre",
            "org.apache.commons:commons-lang3:3.22.0",
            "org.apache.httpcomponents:httpclient:4.5.14",
            "org.bitbucket.b_c:jose4j:0.9.7",
            "org.bouncycastle:bcpkix-jdk18on:1.87",
            "org.bouncycastle:bcprov-jdk18on:1.87",
            "org.bouncycastle:bcutil-jdk18on:1.87",
            "org.jdom:jdom2:2.0.6.1"
        )
    }
}
plugins {
    id("com.android.application") apply false
    id("org.jetbrains.kotlin.plugin.compose") apply false
    id("org.jetbrains.kotlin.plugin.serialization") apply false
    id("com.google.devtools.ksp") apply false
}
