plugins {
    id("java")
    id("application")
}

group = "projecto-2026"
version = "1.0-SNAPSHOT"

repositories {
    mavenCentral()
}

application{
    mainClass.set("Main")

}


dependencies {
    testImplementation(platform("org.junit:junit-bom:5.10.0"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")

    implementation("io.javalin:javalin:7.0.1")
    implementation("io.javalin:javalin-rendering-thymeleaf:7.0.1")

    implementation("org.slf4j:slf4j-simple:2.0.10")
    implementation("org.jsoup:jsoup:1.22.1")

    implementation("com.fasterxml.jackson.core:jackson-core:2.21.1")
    implementation("com.fasterxml.jackson.core:jackson-databind:2.15.2")
    implementation("com.fasterxml.jackson.core:jackson-annotations:2.15.2")

    implementation("org.thymeleaf:thymeleaf:3.1.2.RELEASE")
    implementation("dev.morphia.morphia:morphia-core:2.5.0")

    //Json web token
    implementation("io.jsonwebtoken:jjwt-api:0.12.6")
    runtimeOnly("io.jsonwebtoken:jjwt-impl:0.12.6")
    runtimeOnly("io.jsonwebtoken:jjwt-jackson:0.12.6")

    


}

tasks.test {
    useJUnitPlatform()
}