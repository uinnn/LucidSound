import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
  kotlin("jvm") version "2.4.21"
  id("maven-publish")
}

group = "io.github.vernearth"
version = "0.1.0"

repositories {
  mavenLocal { content { includeGroup("io.github.vernearth") } }
  maven("https://libraries.minecraft.net") { name = "Minecraft"; content { includeGroup("org.jcraft") } }
  mavenCentral()
}

dependencies {
  testImplementation(kotlin("test"))
  testImplementation("org.junit.jupiter:junit-jupiter:6.1.3")
  testRuntimeOnly("org.junit.platform:junit-platform-launcher")
  // the same reader of .ogg that the game uses
  testImplementation("org.jcraft:jorbis:0.0.17")
}


java {
  withSourcesJar()
  sourceCompatibility = JavaVersion.VERSION_25
  targetCompatibility = JavaVersion.VERSION_25
}

kotlin { compilerOptions { jvmTarget = JvmTarget.JVM_25 } }

tasks.test {
  useJUnitPlatform()
  maxHeapSize = "3g"
  for (name in listOf("wavs", "quality", "out", "takes", "guide")) System.getProperty(name)?.let { systemProperty(name, it) }
}

publishing {
  publications.create<MavenPublication>("library") {
    artifactId = "sound-library"
    from(components["java"])
  }
}

tasks.register<JavaExec>("sounds") {
  description = "Writes the .ogg files of a file of sounds"
  classpath = sourceSets["main"].runtimeClasspath
  mainClass = "net.vernearth.sound.ToolKt"
}
