plugins {
    `java-library`
}

group = "com.rubberband75"
version = "0.1.0"

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(25))
}

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

dependencies {
    // Pinned to the target server's API build (target-server-version.txt).
    compileOnly("io.papermc.paper:paper-api:26.1.2.build.66-stable")
    testImplementation("io.papermc.paper:paper-api:26.1.2.build.66-stable")
    testImplementation(platform("org.junit:junit-bom:5.13.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform()
}

tasks.jar {
    archiveBaseName.set("stonewaker-relics")
}
