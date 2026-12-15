plugins {
    id("uxm.paper-plugin")
}

group = "com.uxplima"
version = project.findProperty("projectVersion")?.toString() ?: "0.0.1-SNAPSHOT"

uxplima {
    slug = "jumppads"
}

dependencies {
    implementation(uxm.uxmlib.common)
    implementation(uxm.uxmlib.command)
    implementation(uxm.uxmlib.condition)
    implementation(uxm.uxmlib.integration)
    implementation(uxm.configurate.hocon)
    implementation(uxm.bstats.bukkit)
}
