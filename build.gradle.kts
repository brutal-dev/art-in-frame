// Versões fixadas na Etapa 4 (matriz de ferramentas de docs/03-arquitetura.md §6):
// AGP 9.5.3 (oficial, Gradle >= 9.6, JDK >= 17), Kotlin 2.5.0 (oficial), wrapper Gradle 9.9.3.
plugins {
    id("com.android.application") version "9.5.3" apply false
    // AGP 9 tem Kotlin embutido (built-in Kotlin): o plugin org.jetbrains.kotlin.android
    // não é mais necessário (kotl.in/gradle/agp-built-in-kotlin). KGP runtime mínimo 2.2.10.
    id("org.jetbrains.kotlin.plugin.compose") version "2.5.0" apply false
    id("org.jetbrains.kotlin.plugin.serialization") version "2.5.0" apply false
}