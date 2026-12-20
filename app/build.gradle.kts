import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Assinatura: lida de keystore.properties (fica fora do controle de versão).
val keystoreProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

// O GitHub numera cada versão publicada (-PnumeroBuild=12 → 1.4.12); sem ele é um build local.
val numeroBuild = (findProperty("numeroBuild") as String?)?.toInt()

android {
    namespace = "br.julio.postits"
    compileSdk = 36

    defaultConfig {
        applicationId = "br.julio.postits"
        minSdk = 29          // Android 10
        targetSdk = 36
        versionCode = if (numeroBuild != null) 1000 + numeroBuild else 5
        versionName = if (numeroBuild != null) "1.4.$numeroBuild" else "1.4"
    }

    signingConfigs {
        create("release") {
            if (keystoreProps.isNotEmpty()) {
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".teste"
            buildConfigField("String", "VERSAO_URL", "\"\"") // o app de teste não se atualiza sozinho
        }
        release {
            buildConfigField(
                "String", "VERSAO_URL",
                "\"https://github.com/magoboy/postits-android/releases/latest/download/versao.json\"",
            )
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (keystoreProps.isNotEmpty()) signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    // só português: deixa o APK menor e os diálogos do sistema no mesmo idioma
    androidResources { localeFilters += listOf("pt-rBR", "pt") }
}

kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
    val composeBom = platform("androidx.compose:compose-bom:2025.09.01")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.17.0")
    implementation("androidx.activity:activity-compose:1.11.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    // sincronização pelo Google Drive: autorização do Google e trabalho em segundo plano
    implementation("com.google.android.gms:play-services-auth:21.4.0")
    implementation("androidx.work:work-runtime-ktx:2.10.5")
    debugImplementation("androidx.compose.ui:ui-tooling")
    implementation("androidx.compose.ui:ui-tooling-preview")
}
