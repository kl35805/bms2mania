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
    // gradlew run: JavaFX 플러그인이 JavaFX를 모듈 경로에 올리므로 모듈 이름으로 허용
    applicationDefaultJvmArgs = listOf("--enable-native-access=javafx.graphics")
}

// installDist 실행 스크립트: JavaFX가 클래스패스(이름 없는 모듈)에 올라가므로 ALL-UNNAMED로 허용
tasks.startScripts {
    defaultJvmOpts = listOf("--enable-native-access=ALL-UNNAMED")
}
