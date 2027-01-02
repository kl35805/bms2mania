plugins {
    id("bms2mania.java-conventions")
    application
    alias(libs.plugins.javafx)
}

dependencies {
    implementation(project(":core"))
}

javafx {
    version = libs.versions.javafx.get()
    modules("javafx.controls")
}

application {
    mainClass = "io.github.kl35805.bms2mania.app.Launcher"
    // gradlew run: JavaFX 플러그인이 JavaFX를 모듈 경로에 올리므로 모듈 이름으로 허용.
    // 앱(ConsoleOutput)은 클래스패스에 있어 ALL-UNNAMED로 허용
    applicationDefaultJvmArgs = listOf("--enable-native-access=javafx.graphics,ALL-UNNAMED")
}

// ConsoleOutputTest가 Windows에서 kernel32를 부른다
tasks.test {
    jvmArgs("--enable-native-access=ALL-UNNAMED")
}

// installDist 실행 스크립트: JavaFX가 클래스패스(이름 없는 모듈)에 올라가므로 ALL-UNNAMED로 허용
tasks.startScripts {
    defaultJvmOpts = listOf("--enable-native-access=ALL-UNNAMED")
}

// ---- 배포: jlink로 줄인 Java 런타임 + jpackage 앱 폴더 → zip ----
// gradlew :app:jpackageZip → app/build/distributions/bms2mania-<버전>-windows.zip
// 받는 사람은 Java를 설치하지 않아도 된다. ffmpeg는 넣지 않는다.

/** 배포 버전. jpackage는 숫자만 받는다(예: 0.1.0). */
val appVersion = "0.1.0"

/**
 * 런타임에 넣을 모듈. java.base는 저절로 들어간다.
 * jdk.charsets는 Shift_JIS(windows-31j)와 EUC-KR(x-windows-949) 해석에 필요하다.
 * jdeps로 찾지 못하는 모듈이라 직접 적는다.
 */
val runtimeModules = "java.desktop,java.net.http,java.sql,jdk.charsets,javafx.controls"

val distDir = layout.buildDirectory.dir("jpackage")
val runtimeDir = distDir.map { it.dir("runtime") }
val inputDir = distDir.map { it.dir("input") }
val imageDir = distDir.map { it.dir("image") }
val jdkHome = javaToolchains.launcherFor(java.toolchain).map { it.metadata.installationPath }
val exe = if (System.getProperty("os.name").startsWith("Windows")) ".exe" else ""

// JavaFX는 런타임에 모듈로 넣어 "Unsupported JavaFX configuration" 경고를 없앤다. 나머지 jar는 앱 폴더에 둔다
val javafxJars = configurations.runtimeClasspath.map { jars -> jars.filter { it.name.startsWith("javafx-") } }
val otherJars = configurations.runtimeClasspath.map { jars -> jars.filter { !it.name.startsWith("javafx-") } }

val jlinkRuntime = tasks.register<Exec>("jlinkRuntime") {
    description = "Builds a trimmed Java runtime with JavaFX modules (jlink)."
    group = "distribution"
    inputs.files(javafxJars)
    inputs.property("modules", runtimeModules)
    outputs.dir(runtimeDir)
    doFirst {
        delete(runtimeDir) // jlink는 출력 폴더가 있으면 실패한다
        executable = jdkHome.get().file("bin/jlink$exe").asFile.path
    }
    argumentProviders.add(CommandLineArgumentProvider {
        listOf(
            "--module-path", javafxJars.get().asPath,
            "--add-modules", runtimeModules,
            "--strip-debug", "--no-header-files", "--no-man-pages", "--compress", "zip-6",
            "--output", runtimeDir.get().asFile.path,
        )
    })
}

val jpackageImage = tasks.register<Exec>("jpackageImage") {
    description = "Builds the application folder with bms2mania and bms2mania-cli launchers (jpackage)."
    group = "distribution"
    dependsOn(jlinkRuntime)
    val cliLauncher = file("src/jpackage/bms2mania-cli.properties")
    inputs.files(tasks.jar, otherJars, cliLauncher)
    inputs.dir(runtimeDir)
    outputs.dir(imageDir)
    doFirst {
        delete(inputDir, imageDir)
        copy {
            from(tasks.jar, otherJars)
            into(inputDir)
        }
        executable = jdkHome.get().file("bin/jpackage$exe").asFile.path
    }
    argumentProviders.add(CommandLineArgumentProvider {
        listOf(
            "--type", "app-image",
            "--name", "bms2mania",
            "--app-version", appVersion,
            "--input", inputDir.get().asFile.path,
            "--main-jar", tasks.jar.get().archiveFileName.get(),
            "--main-class", application.mainClass.get(),
            "--runtime-image", runtimeDir.get().asFile.path,
            "--java-options", "--enable-native-access=javafx.graphics,ALL-UNNAMED",
            "--add-launcher", "bms2mania-cli=" + cliLauncher.path,
            "--dest", imageDir.get().asFile.path,
        )
    })
}

tasks.register<Zip>("jpackageZip") {
    description = "Zips the jpackage application folder for distribution."
    group = "distribution"
    from(jpackageImage)
    from(rootProject.file("LICENSE")) {
        into("bms2mania")
    }
    archiveFileName = "bms2mania-$appVersion-windows.zip"
    destinationDirectory = layout.buildDirectory.dir("distributions")
}
