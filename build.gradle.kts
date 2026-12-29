import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
  kotlin("jvm") version "2.4.21"
  id("maven-publish")
}

group = "io.github.uinnn"
version = "0.2.0"

repositories {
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
  // PagesTest reads them
  inputs.files("README.md", "docs/guide.md")
  inputs.dir("examples")
  maxHeapSize = "3g"
  for (name in listOf("wavs", "quality", "out", "takes", "guide", "docs")) System.getProperty(name)?.let { systemProperty(name, it) }
}

publishing {
  publications.create<MavenPublication>("library") {
    artifactId = "lucid-sound"
    from(components["java"])
    pom {
      name = "lucid-sound"
      description = "Makes sounds with words and writes them as Ogg Vorbis, for Kotlin"
      url = "https://github.com/uinnn/LucidSound"
      licenses { license { name = "MIT License"; url = "https://opensource.org/licenses/MIT" } }
      developers { developer { id = "carrara"; name = "carrara" } }
      scm { url = "https://github.com/uinnn/LucidSound" }
    }
  }
}

tasks.register<JavaExec>("sounds") {
  description = "Writes the .ogg files of a file of sounds"
  classpath = sourceSets["main"].runtimeClasspath
  mainClass = "net.vernearth.sound.ToolKt"
}
