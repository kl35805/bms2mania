plugins {
    id("bms2mania.java-conventions")
    `java-library`
}

dependencies {
    implementation(platform(libs.jackson.bom))
    implementation(libs.jackson.databind)
}
