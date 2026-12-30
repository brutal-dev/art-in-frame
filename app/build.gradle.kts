plugins {
    id("com.android.application")
    // Kotlin embutido no AGP 9 (built-in Kotlin) — sem plugin kotlin.android
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("jacoco")
    // Etapa 8 (DevOps): lint de estilo Kotlin no CI (matriz docs/06-testes.md §3)
    id("org.jlleitschuh.gradle.ktlint") version "15.0.1"
}

// Estilo Android (projeto Android TV); regras padronizadas no CI via ktlintCheck.
ktlint {
    android.set(true)
}

android {
    namespace = "dev.brutal.artinframe"
    // Coil 3.7.0 exige API 37.1+ (aarMetadata); plataforma android-37.2 instalada no SDK do usuário
    compileSdk = 37
    compileSdkMinor = 2

    // Etapa 8 (F-04 / stack android-tv "Distribuição"): a chave de release NUNCA entra no
    // repositório — CI removido e declarado NÃO aplicável ao projeto (decisão do usuário
    // 2026-12-28): a assinatura usa gradle properties LOCAIS (gradle.properties gitignored
    // ou -P na linha de comando). Sem as properties, o bundleRelease sai NÃO assinado
    // (procedimento em docs/08-deploy.md §3.1).
    val hasReleaseSigning = providers.gradleProperty("AIF_KEYSTORE").isPresent

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(providers.gradleProperty("AIF_KEYSTORE").get())
                storePassword = providers.gradleProperty("AIF_KEYSTORE_PASSWORD").get()
                keyAlias = providers.gradleProperty("AIF_KEY_ALIAS").get()
                keyPassword = providers.gradleProperty("AIF_KEY_PASSWORD").get()
            }
        }
    }

    defaultConfig {
        applicationId = "dev.brutal.artinframe"
        // ADR-0005 (revisado 2): tv-material 1.1.0 exige 23, coil-compose 3.7.0 exige 24;
        // desvios do RNF-05 aprovados pelo usuário (2026-12-23)
        minSdk = 24
        targetSdk = 36
        versionCode = 3
        versionName = "1.0.1"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        debug {
            // cobertura de testes unitários (meta JaCoCo >= 70% em domain+data)
            enableUnitTestCoverage = true
        }
        release {
            isMinifyEnabled = false
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    // RF-15: os 3 locales (pt-BR/en/es) viajam no APK base — a troca em runtime (setLocales)
    // só funciona se nenhum idioma for dividido para um config split. Evita o lint
    // AppBundleLocaleChanges (não usamos Play Core / language splits).
    bundle {
        language {
            enableSplit = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlin {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        }
    }

    buildFeatures {
        compose = true
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }
}

dependencies {
    // UI TV (versões verificadas em fonte oficial: developer.android.com/jetpack/androidx)
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.compose.ui:ui:1.13.1")
    implementation("androidx.compose.ui:ui-tooling-preview:1.13.1")
    implementation("androidx.compose.foundation:foundation:1.13.1")
    // Text/Icon do hub e submenus (Text/Icon básicos); 1.5.0 casa com compose 1.12 <= 1.13.1.
    implementation("androidx.compose.material3:material3:1.5.0")
    implementation("androidx.tv:tv-material:1.1.0")
    implementation("androidx.tv:tv-foundation:1.0.0")
    // Imagens + cache LRU em disco (ADR-0004; versão verificada em Maven Central)
    implementation("io.coil-kt.coil3:coil-compose:3.7.0")
    implementation("io.coil-kt.coil3:coil-network-okhttp:3.7.0")
    // Catálogo JSON (contrato docs/contrato-api.md)
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0")
    // Timers/coroutines do slideshow
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
    // Preferências (RNF-09: cache/preferências sem banco)
    implementation("androidx.datastore:datastore-preferences:1.3.0")
    // Rodada 91: ViewTreeLifecycleOwner/LifecycleRegistry no ArtDreamService (Compose em
    // Service — a janela do DreamActivity não carrega ViewTreeLifecycleOwner). Declaração
    // direta: transitivo via activity-compose não bastou para o compile classpath.
    implementation("androidx.lifecycle:lifecycle-runtime:2.10.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.11.0")
    debugImplementation("androidx.compose.ui:ui-tooling:1.13.1")
    // Testes de componente (Etapa 5, matrix §6: connectedAndroidTest) — smoke de telas.
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4:1.13.1")
    debugImplementation("androidx.compose.ui:ui-test-manifest:1.13.1")
}

// Matriz de ferramentas: cobertura JaCoCo com meta >= 70% em domain+data (docs/03-arquitetura.md §6).
// O relatório filtra as classes de domain+data (escopo da meta); a UI é medida por smoke E2E (Etapa 5/6).
val jacocoTestReport =
    tasks.register("jacocoTestReport", JacocoReport::class) {
        dependsOn("testDebugUnitTest")
        classDirectories.setFrom(
            // AGP 9 (built-in Kotlin) grava classes em intermediates/built_in_kotlinc/...
            fileTree(layout.buildDirectory.dir("intermediates/built_in_kotlinc/debug/compileDebugKotlin/classes")) {
                include("dev/brutal/artinframe/domain/**", "dev/brutal/artinframe/data/**")
            },
            fileTree(layout.buildDirectory.dir("intermediates/javac/debug/classes")) {
                include("dev/brutal/artinframe/domain/**", "dev/brutal/artinframe/data/**")
            },
        )
        sourceDirectories.setFrom(files("src/main/java", "src/main/kotlin"))
        executionData.setFrom(
            fileTree(layout.buildDirectory.dir("jacoco")) { include("**/*.exec") },
            fileTree(layout.buildDirectory.dir("outputs/unit_test_code_coverage/debugUnitTest")) { include("**/*.exec") },
        )
        reports {
            xml.required.set(true)
            html.required.set(true)
        }
    }
