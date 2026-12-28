plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// O exemplo fala com o UAPP DEV. Outro servidor (o de mentira dos testes): -Puapp.host=http://localhost:54987
val host = providers.gradleProperty("uapp.host").getOrElse("https://zmmdvtykqbpwkwddjeyb.supabase.co")

// Outro app do UAPP DEV: -Puapp.slug=dietsync-dev (as telas dele ainda estão fechadas no painel)
val slug = providers.gradleProperty("uapp.slug").getOrElse("calcjuros-dev")

android {
    namespace = "br.com.renatoferraz.uappkit.exemplo"
    compileSdk { version = release(37) { minorApiLevel = 1 } }
    defaultConfig {
        applicationId = "br.com.renatoferraz.uappkit.exemplo"
        minSdk = 29
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        buildConfigField("String", "UAPP_HOST", "\"$host\"")
        buildConfigField("String", "UAPP_SLUG", "\"$slug\"")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(project(":uappkit"))
    implementation(libs.compose.material3)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.runtime.compose)
}
