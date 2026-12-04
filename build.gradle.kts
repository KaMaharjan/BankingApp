plugins {
    id("java")
}

group = "org.example"
version = "1.0-SNAPSHOT"

repositories {
    mavenCentral()
}

// Mockito's inline mock maker is loaded as a Java agent; newer JDKs warn when it self-attaches at runtime
val mockitoAgent = configurations.create("mockitoAgent")

dependencies {
    implementation("org.postgresql:postgresql:42.7.4")
    implementation(platform("org.mongodb:mongodb-driver-bom:5.13.0"))
    implementation("org.mongodb:mongodb-driver-sync:5.2.0")
    testImplementation(platform("org.junit:junit-bom:6.0.0"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testImplementation(platform("org.mockito:mockito-bom:5.25.0"))
    testImplementation("org.mockito:mockito-core")
    testImplementation("org.mockito:mockito-junit-jupiter")
    mockitoAgent("org.mockito:mockito-core:5.25.0") { isTransitive = false }
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform()
    jvmArgs("-javaagent:${mockitoAgent.asPath}")
}

tasks.withType<JavaExec>().configureEach {
    standardInput = System.`in`
}
