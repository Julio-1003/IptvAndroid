// AGP 9 trae Kotlin integrado: ya no se aplica org.jetbrains.kotlin.android.
// El plugin de Compose fija la versión de Kotlin (KGP) para todo el proyecto.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
}
