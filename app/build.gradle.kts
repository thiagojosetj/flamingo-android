import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
}

val baseVersion = Properties().apply {
    rootProject.file("gradle/flamingo-version.properties").inputStream().use { load(it) }
}
val releaseName = providers.gradleProperty("flamingoVersionName").getOrElse(baseVersion.getProperty("versionName"))
val releaseCode = providers.gradleProperty("flamingoVersionCode").getOrElse(baseVersion.getProperty("versionCode")).toInt()

// Apenas um arquivo local licenciado pode ativar a integração privada.
val samsungAar = providers.gradleProperty("flamingoSamsungAar").orNull?.let { path ->
    val aar = rootProject.file(path).canonicalFile
    require(aar.isFile && aar.extension == "aar" && !aar.toPath().startsWith(rootDir.canonicalFile.toPath())) {
        "flamingoSamsungAar deve apontar para o arquivo .aar da Samsung fora do repositório."
    }
    aar
}

if (samsungAar != null) {
    apply(plugin = "kotlin-parcelize")
    layout.buildDirectory.set(layout.projectDirectory.dir("build/private-samsung"))
}

android {
    namespace = "br.com.thiagojose.flamingo"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "br.com.thiagojose.flamingo"
        minSdk = if (samsungAar == null) 28 else 29
        targetSdk = 37
        versionCode = releaseCode
        versionName = releaseName
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    sourceSets.named("main") {
        kotlin.directories += if (samsungAar == null) "src/public/kotlin" else "src/samsung/kotlin"
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-dev"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "ocr-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    lint {
        abortOnError = true
    }
}

dependencies {
    implementation(project(":core"))
    implementation(libs.androidx.core)
    implementation(libs.androidx.activity)
    implementation(libs.androidx.lifecycle.compose)
    implementation(libs.androidx.lifecycle.vm)
    implementation(libs.coroutines)
    implementation(libs.androidx.health)
    implementation(libs.tesseract) { isTransitive = false }
    if (samsungAar != null) {
        implementation(files(samsungAar))
        implementation("com.google.code.gson:gson:2.11.0")
    }

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.graphics)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    debugImplementation(libs.compose.tooling)
    debugImplementation(libs.compose.manifest)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.runner)
    androidTestImplementation(libs.androidx.junit)
    // O Espresso antigo transitivo do Compose tenta acessar InputManager.getInstance na API 37.
    androidTestImplementation(libs.androidx.espresso)
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.test)
}
