buildscript {
    // Patch vulnerable transitive dependencies loaded by the Gradle plugin classpath.
    configurations.classpath {
        resolutionStrategy.force(
            "com.google.guava:guava:33.8.0-jre",
            "org.apache.commons:commons-lang3:3.22.0",
            "org.bitbucket.b_c:jose4j:0.9.7",
            "org.bouncycastle:bcpkix-jdk18on:1.87",
            "org.bouncycastle:bcprov-jdk18on:1.87",
            "org.bouncycastle:bcutil-jdk18on:1.87",
            "org.jdom:jdom2:2.0.6.1"
        )
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
}
