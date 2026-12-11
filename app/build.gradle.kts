import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.androidx.room)
    alias(libs.plugins.kover)
}

// URL du serveur de jeu : surchargeable dans local.properties (loupgarou.serverUrl=http://192.168.1.10:3000/)
// Par défaut, 10.0.2.2 = la machine hôte vue depuis l'émulateur Android.
val localProperties = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use(::load)
}
val gameServerUrl = localProperties.getProperty("loupgarou.serverUrl") ?: "http://10.0.2.2:3000/"

room {
    schemaDirectory("$projectDir/schemas")
}

android {
    namespace = "fr.lynx.loupgarou"
    compileSdk = 37

    defaultConfig {
        applicationId = "fr.lynx.loupgarou"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "GAME_SERVER_URL", "\"$gameServerUrl\"")
        buildConfigField("String", "DICEBEAR_URL", "\"https://api.dicebear.com/9.x/\"")
        buildConfigField("String", "RULES_URL", "\"https://www.asmodee.fr/products/les-loups-garous-de-thiercelieux\"")
    }

    buildTypes {
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

kover {
    reports {
        filters {
            excludes {
                // Code généré (Hilt, Room, Compose) et UI pure, non testable en tests unitaires JVM.
                classes(
                    "*Hilt_*", "*_Factory", "*_Factory\$*", "*_HiltModules*", "*_MembersInjector",
                    "*_Impl", "*_Impl\$*", "*ComposableSingletons*", "*BuildConfig", "*.di.*",
                    "dagger.hilt.*", "hilt_aggregated_deps.*",
                    "fr.lynx.loupgarou.LoupGarouApp*", "fr.lynx.loupgarou.MainActivity*",
                    "fr.lynx.loupgarou.ui.theme.*", "fr.lynx.loupgarou.ui.components.*",
                    "fr.lynx.loupgarou.navigation.*", "*ScreenKt*",
                    "fr.lynx.loupgarou.data.local.AppDatabase*",
                    "fr.lynx.loupgarou.data.network.OkHttpGameSocket*",
                )
                annotatedBy("androidx.compose.runtime.Composable")
            }
        }
        verify {
            rule {
                minBound(50)
            }
        }
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.hilt.lifecycle.viewmodel.compose)

    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)

    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.okhttp.logging.interceptor)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)

    testImplementation(libs.junit)
    testImplementation(libs.mockito.kotlin)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso)
}
