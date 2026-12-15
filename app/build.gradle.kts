plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
}

// Version numbering: X.YY.ZZ with zero-padded two-digit YY and ZZ.
// versionCode is derived, never hand-maintained, so it cannot drift or decrease:
//   versionCode = X * 10000 + YY * 100 + ZZ
// 0.01.00 -> 100, 0.04.00 -> 400, 1.00.00 -> 10000.
val appVersionName = "0.02.03"

val appVersionCode = run {
    val parts = appVersionName.split(".")
    require(parts.size == 3) { "versionName must be X.YY.ZZ, was '$appVersionName'" }
    val (major, feature, bugfix) = parts
    require(feature.length >= 2 && bugfix.length >= 2) {
        "YY and ZZ must be zero-padded to two digits, was '$appVersionName'"
    }
    major.toInt() * 10000 + feature.toInt() * 100 + bugfix.toInt()
}

android {
    namespace = "org.snrkl.magicearthintent"
    compileSdk = 34

    defaultConfig {
        applicationId = "org.snrkl.magicearthintent"
        // DomainVerificationManager (Link handling) needs API 31.
        minSdk = 31
        targetSdk = 34
        versionCode = appVersionCode
        versionName = appVersionName
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Built unsigned on purpose. Signing is a separate, interactive step
            // outside Gradle (tools/sign-release.sh), so the keystore passphrase is
            // never stored where Gradle could read it. Do not add a signingConfig here.
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
        freeCompilerArgs += listOf("-opt-in=androidx.compose.material3.ExperimentalMaterial3Api")
    }

    buildFeatures {
        compose = true
        // Control Panel -> About shows BuildConfig.VERSION_NAME, so it cannot drift from the tag.
        buildConfig = true
    }

    composeOptions {
        kotlinCompilerExtensionVersion = libs.versions.composeCompiler.get()
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            isReturnDefaultValues = true
        }
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "/META-INF/LICENSE*"
        }
    }

    lint {
        warningsAsErrors = false
        abortOnError = true
        checkDependencies = true
        htmlReport = true
        xmlReport = true
        textReport = true
        disable += setOf(
            // Debug-only sideload distribution: no Play listing to keep current.
            "GradleDependency",
            "AndroidGradlePluginVersion",
            "OldTargetApi",
        )
    }
}

/**
 * The in-app changelog (Control Panel -> About) is the repo-root CHANGELOG.md, packaged as an
 * asset. One source of truth for the in-app changelog and the release notes.
 */
val copyChangelog = tasks.register<Copy>("copyChangelog") {
    from(rootProject.layout.projectDirectory.file("CHANGELOG.md"))
    into(layout.buildDirectory.dir("generated/changelog/assets"))
}
android.sourceSets.getByName("main") {
    assets.srcDir(copyChangelog.map { it.destinationDir })
}
tasks.named("preBuild") { dependsOn(copyChangelog) }

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.kotlinx.coroutines.android)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)

    implementation(libs.datastore.preferences)

    debugImplementation(libs.compose.ui.tooling)
    debugImplementation(libs.compose.ui.test.manifest)

    testImplementation(libs.junit)
    testImplementation(libs.truth)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)

    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.rules)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.truth)
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
}
