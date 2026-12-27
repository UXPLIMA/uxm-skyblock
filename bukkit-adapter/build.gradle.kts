import java.util.zip.ZipFile

plugins {
    id("uxm.paper-plugin")
}

uxplima {
    slug = "uxmskyblock"
}

repositories {
    maven("https://repo.codemc.org/repository/maven-public/")
    maven("https://jitpack.io")
    maven("https://repo.extendedclip.com/releases/")
    maven("https://repo.opencollab.dev/main/")
}

dependencies {
    implementation(project(":core"))
    implementation(project(":rest-adapter"))
    implementation(project(":persistence-adapter"))
    api(project(":api"))

    compileOnly(libs.bundles.adventure)

    implementation(uxm.uxmlib.common)
    implementation(uxm.uxmlib.storage)
    implementation(uxm.uxmlib.board) { isTransitive = false }
    implementation(uxm.uxmlib.item)
    implementation(uxm.uxmlib.gui)
    implementation(uxm.uxmlib.menu)
    implementation(uxm.uxmlib.command)
    implementation(uxm.uxmlib.hud)
    implementation(uxm.uxmlib.bedrock)
    implementation(uxm.uxmlib.condition)
    implementation(uxm.uxmlib.integration)
    implementation(uxm.uxmlib.redis)
    implementation(uxm.uxmlib.schematic)
    implementation(uxm.uxmlib.packet)
    implementation(libs.lettuce.core)
    implementation(uxm.bstats.bukkit)

    testImplementation(uxm.archunit.junit)
    testRuntimeOnly(libs.javalin)
}

tasks.shadowJar {
    archiveBaseName = "uxmSkyblock"
    exclude("net/kyori/**")
    dependencies {
        exclude(dependency("org.jetbrains:annotations:.*"))
        exclude(dependency("io.netty:netty-(?!resolver-dns|codec-dns).*:.*"))
        exclude(dependency("io.projectreactor:.*:.*"))
        exclude(dependency("org.reactivestreams:.*:.*"))
    }
    manifest { attributes("paperweight-mappings-namespace" to "mojang") }
    relocate("com.google.gson", "com.uxplima.uxmskyblock.libs.gson")
    relocate("io.lettuce", "com.uxplima.uxmskyblock.libs.lettuce")
    relocate("io.netty.resolver.dns", "com.uxplima.uxmskyblock.libs.netty.resolver.dns")
    relocate("io.netty.handler.codec.dns", "com.uxplima.uxmskyblock.libs.netty.handler.codec.dns")
    relocate("redis.clients.authentication", "com.uxplima.uxmskyblock.libs.redisauth")
    relocate("rebindAddress", "com.uxplima.uxmskyblock.libs.rebindAddress")
    duplicatesStrategy = DuplicatesStrategy.INCLUDE
    filesNotMatching("META-INF/services/**") { duplicatesStrategy = DuplicatesStrategy.EXCLUDE }
}

val verifyNamespace by tasks.registering {
    description = "Fails when the shaded jar holds a class outside this plugin's namespace."
    group = "verification"
    dependsOn(tasks.shadowJar)
    val jar = tasks.shadowJar.flatMap { it.archiveFile }
    inputs.file(jar)
    doLast {
        val allowed = listOf("com/uxplima/uxmskyblock/")
        val stray = sortedSetOf<String>()
        ZipFile(jar.get().asFile).use { zip ->
            for (entry in zip.entries()) {
                val path = Regex("^META-INF/versions/\\d+/").replace(entry.name, "")
                if (path.endsWith(".class") && !path.endsWith("module-info.class") && allowed.none { path.startsWith(it) }) {
                    stray.add(path.substringBeforeLast('/'))
                }
            }
        }
        if (stray.isNotEmpty()) {
            throw GradleException("Classes outside this plugin's namespace: " + stray.take(10).joinToString(", "))
        }
    }
}

tasks.named("check") { dependsOn(verifyNamespace) }
