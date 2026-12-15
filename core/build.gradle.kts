plugins {
    id("bms2mania.java-conventions")
    `java-library`
}

dependencies {
    implementation(platform(libs.jackson.bom))
    implementation(libs.jackson.databind)
}

// 실제 사이트에 접속하는 테스트(@Tag("network"))는 gradlew build에서 빼고 networkTest로만 실행한다
tasks.test {
    useJUnitPlatform {
        excludeTags("network")
    }
}

tasks.register<Test>("networkTest") {
    description = "Runs tests tagged 'network' against real table sites."
    group = "verification"
    testClassesDirs = sourceSets["test"].output.classesDirs
    classpath = sourceSets["test"].runtimeClasspath
    useJUnitPlatform {
        includeTags("network")
    }
    // 사이트 상태가 바뀌므로 입력이 같아도 매번 실행한다
    outputs.upToDateWhen { false }
}
