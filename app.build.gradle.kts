plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }

val genRes = layout.buildDirectory.dir("generated/iconres")
val copyIcon = tasks.register<Copy>("copyIcon") {
    from(rootProject.file("ic_launcher.xml"))
    into(genRes.map { it.dir("drawable") })
}
tasks.configureEach { if (name == "preBuild") dependsOn(copyIcon) }

android {
    namespace = "com.phonepad"
    compileSdk = 34
    defaultConfig { applicationId = "com.phonepad"; minSdk = 28; targetSdk = 34; versionCode = 1; versionName = "1.0" }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    sourceSets.getByName("main").res.srcDir(genRes)
}
