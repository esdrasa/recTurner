import java.util.Properties

plugins {
    id("com.android.application") version "8.7.3" apply false
    id("org.jetbrains.kotlin.android") version "2.0.21" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.21" apply false
}

fun readVersionProps(): Properties {
    val props = Properties()
    val file = rootProject.file("version.properties")
    if (file.exists()) {
        file.inputStream().use { props.load(it) }
    }
    return props
}

fun writeVersionProps(major: Int, minor: Int, patch: Int) {
    val code = major * 10000 + minor * 100 + patch
    val file = rootProject.file("version.properties")
    file.writeText(
        """
        VERSION_MAJOR=$major
        VERSION_MINOR=$minor
        VERSION_PATCH=$patch
        VERSION_CODE=$code
        """.trimIndent() + "\n"
    )
    println("recTurner version updated -> $major.$minor.$patch (versionCode=$code)")
}

tasks.register("printVersion") {
    group = "versioning"
    description = "Exibe a versão SemVer e o versionCode atuais do recTurner."
    doLast {
        val props = readVersionProps()
        val major = props.getProperty("VERSION_MAJOR", "1").toInt()
        val minor = props.getProperty("VERSION_MINOR", "0").toInt()
        val patch = props.getProperty("VERSION_PATCH", "0").toInt()
        val code = props.getProperty("VERSION_CODE", "10000").toInt()
        println("recTurner v$major.$minor.$patch (versionCode=$code)")
    }
}

tasks.register("bumpPatch") {
    group = "versioning"
    description = "Incrementa a versão PATCH (X.Y.Z+1) em version.properties."
    doLast {
        val props = readVersionProps()
        val major = props.getProperty("VERSION_MAJOR", "1").toInt()
        val minor = props.getProperty("VERSION_MINOR", "0").toInt()
        val patch = props.getProperty("VERSION_PATCH", "0").toInt() + 1
        writeVersionProps(major, minor, patch)
    }
}

tasks.register("bumpMinor") {
    group = "versioning"
    description = "Incrementa a versão MINOR (X.Y+1.0) em version.properties."
    doLast {
        val props = readVersionProps()
        val major = props.getProperty("VERSION_MAJOR", "1").toInt()
        val minor = props.getProperty("VERSION_MINOR", "0").toInt() + 1
        writeVersionProps(major, minor, 0)
    }
}

tasks.register("bumpMajor") {
    group = "versioning"
    description = "Incrementa a versão MAJOR (X+1.0.0) em version.properties."
    doLast {
        val props = readVersionProps()
        val major = props.getProperty("VERSION_MAJOR", "1").toInt() + 1
        writeVersionProps(major, 0, 0)
    }
}
