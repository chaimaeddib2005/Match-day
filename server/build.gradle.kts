plugins { alias(libs.plugins.kotlinJvm); alias(libs.plugins.serialization); alias(libs.plugins.ktor); application }
kotlin { jvmToolchain(17) }
application { mainClass.set("MainKt") }
tasks.named<JavaExec>("run") {
    val envFile = rootProject.file(".env")
    if (envFile.isFile) {
        envFile.readLines().forEachIndexed { index, rawLine ->
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#")) return@forEachIndexed

            val separator = line.indexOf('=')
            require(separator > 0) { "Invalid .env entry on line ${index + 1}" }
            val name = line.substring(0, separator).trim()
            val value = line.substring(separator + 1).trim()
                .removeSurrounding("\"")
                .removeSurrounding("'")
            require(name.matches(Regex("[A-Za-z_][A-Za-z0-9_]*"))) {
                "Invalid .env variable name on line ${index + 1}"
            }
            if (value.isNotEmpty() && System.getenv(name).isNullOrEmpty()) {
                environment(name, value)
            }
        }
    }
}
dependencies {
    implementation(libs.ktor.server.core); implementation(libs.ktor.server.netty); implementation(libs.ktor.server.content)
    implementation(libs.ktor.json); implementation(libs.ktor.client.core); implementation(libs.ktor.client.cio)
    implementation(libs.ktor.client.content); implementation(libs.serialization.json); implementation(libs.logback)
    implementation(libs.hikari); implementation(libs.postgres)
}
