plugins {
    id("dadsaga.kotlin-jvm")
    id("dadsaga.contract-replay")
}

// The contract's harness (ADR-0093 §6), iOS's ContractTestSupport: the modules that replay a golden use it from their
// tests only, which ModuleRules checks. Its main code is test code, so it may use JUnit.
dependencies {
    api(libs.kotlinx.serialization.json)
    implementation(platform(libs.junit.bom))
    implementation(libs.junit.jupiter)
}
