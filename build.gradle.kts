plugins {
    id("java")
    application
}

group = "org.example"
version = "1.0-SNAPSHOT"

repositories {
    mavenCentral()
}

dependencies {
    testImplementation(platform("org.junit:junit-bom:6.0.0"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

application {
    mainClass.set("org.example.Main")
    applicationDefaultJvmArgs = listOf("--enable-native-access=ALL-UNNAMED")
}

tasks.jar {
    manifest {
        attributes["Main-Class"] = "org.example.Main"
        attributes["Enable-Native-Access"] = "ALL-UNNAMED"
    }
}

tasks.test {
    useJUnitPlatform()
}

// ---------------------------------------------------------------------------------------------
// Windows packaging with jpackage (ships with the JDK):
//   packageExe -> build/jpackage/JVisualizer/JVisualizer.exe   (app folder with a bundled runtime)
//   packageMsi -> build/jpackage/JVisualizer-<version>.msi     (installer; needs the WiX Toolset)
// Both run as part of `gradlew build` on Windows.
// ---------------------------------------------------------------------------------------------

val isWindows = System.getProperty("os.name").lowercase().contains("windows")
val appName = "JVisualizer"
val appVersion = "1.0.0"                                       // jpackage needs a numeric version
val appVendor = "JVisualizer"
val appDescription = "Winamp-inspired audio visualizer"
val upgradeUuid = "b3e6f0d2-7c41-4a8e-9d25-5f8a1c3e7b90"       // keep fixed so new MSIs upgrade old installs
val appIcon = file("packaging/windows/JVisualizer.ico")
val jpackageTool = File(System.getProperty("java.home"), "bin/jpackage" + if (isWindows) ".exe" else "")
val jpackageOut = layout.buildDirectory.dir("jpackage")
val jpackageInput = layout.buildDirectory.dir("jpackage-input")

/** Folder holding the WiX tools (v4+ `wix.exe`, or v3 `candle.exe`/`light.exe`), if installed. */
fun wixDir(): File? {
    val path = (System.getenv("PATH") ?: "").split(File.pathSeparator).map(::File)
    val dotnetTools = File(System.getProperty("user.home"), ".dotnet/tools")
    return (path + dotnetTools).firstOrNull { File(it, "wix.exe").isFile || File(it, "candle.exe").isFile }
}

val prepareJpackageInput = tasks.register<Sync>("prepareJpackageInput") {
    from(tasks.jar)
    into(jpackageInput)
}

val packageExe = tasks.register<Exec>("packageExe") {
    group = "distribution"
    description = "Builds build/jpackage/$appName/$appName.exe with a bundled Java runtime."
    dependsOn(prepareJpackageInput)
    onlyIf("packaging runs on Windows only") { isWindows }
    inputs.files(prepareJpackageInput, appIcon)
    outputs.dir(jpackageOut.map { it.dir(appName) })
    doFirst { delete(jpackageOut.get().dir(appName)) }        // jpackage refuses to overwrite
    executable = jpackageTool.absolutePath
    argumentProviders.add(CommandLineArgumentProvider {
        listOf(
            "--type", "app-image",
            "--dest", jpackageOut.get().asFile.absolutePath,
            "--name", appName,
            "--app-version", appVersion,
            "--vendor", appVendor,
            "--description", appDescription,
            "--icon", appIcon.absolutePath,
            "--input", jpackageInput.get().asFile.absolutePath,
            "--main-jar", tasks.jar.get().archiveFileName.get(),
            "--main-class", application.mainClass.get(),
            "--java-options", "--enable-native-access=ALL-UNNAMED",
            "--add-modules", "java.base,java.desktop",
            "--jlink-options", "--strip-debug --strip-native-commands --no-man-pages --no-header-files",
        )
    })
}

val packageMsi = tasks.register<Exec>("packageMsi") {
    group = "distribution"
    description = "Builds build/jpackage/$appName-$appVersion.msi, an installer for $appName.exe (needs the WiX Toolset)."
    dependsOn(packageExe)
    onlyIf("packaging runs on Windows only") { isWindows }
    onlyIf("the WiX Toolset is installed") {
        (wixDir() != null).also {
            if (!it) logger.warn("Skipping $name: WiX Toolset not found. Install it with:\n" +
                    "  dotnet tool install --global wix --version 5.0.2\n" +
                    "  wix extension add --global WixToolset.Util.wixext/5.0.2 WixToolset.UI.wixext/5.0.2")
        }
    }
    inputs.files(packageExe)
    outputs.file(jpackageOut.map { it.file("$appName-$appVersion.msi") })
    doFirst {
        delete(jpackageOut.get().file("$appName-$appVersion.msi"))
        environment("PATH", wixDir()!!.absolutePath + File.pathSeparator + System.getenv("PATH"))
    }
    executable = jpackageTool.absolutePath
    argumentProviders.add(CommandLineArgumentProvider {
        listOf(
            "--type", "msi",
            "--dest", jpackageOut.get().asFile.absolutePath,
            "--app-image", jpackageOut.get().dir(appName).asFile.absolutePath,
            "--name", appName,
            "--app-version", appVersion,
            "--vendor", appVendor,
            "--description", appDescription,
            "--win-menu",
            "--win-menu-group", appName,
            "--win-shortcut",
            "--win-shortcut-prompt",
            "--win-dir-chooser",
            "--win-upgrade-uuid", upgradeUuid,
        )
    })
}

tasks.build {
    dependsOn(packageExe, packageMsi)
}
