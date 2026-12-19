plugins {
    `java-library`
}

repositories {
    google()
    mavenCentral()
}

java {
    sourceCompatibility = JavaVersion.VERSION_21
    targetCompatibility = JavaVersion.VERSION_21
}

dependencies {
    implementation("com.android.tools.build:gradle:9.0.0")
    implementation("org.ow2.asm:asm:9.7.1")
}
