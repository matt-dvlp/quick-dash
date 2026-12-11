import java.time.Instant

plugins {
	alias(libs.plugins.android.application)
	alias(libs.plugins.kotlin.compose)
	alias(libs.plugins.kotlin.serialization)
}

// Build stamp shown on the About screen (lesson 5): git SHA + UTC time of this build.
val gitSha = System.getenv("GITHUB_SHA")?.take(7) ?: "local"
val buildTime = Instant.now().toString().take(16).replace('T', ' ') + " UTC"
// Increases on every CI run so a newer build always installs over an older one.
val runNumber = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1

// Signing material comes only from CI secrets (never in the repo).
val keystorePath: String? = System.getenv("QD_KEYSTORE")

android {
	namespace = "app.gravity.quickdash"
	// Compose 1.13.1 requires API 37.1 (minor SDK version).
	compileSdk {
		version = release(37) {
			minorApiLevel = 1
		}
	}

	defaultConfig {
		applicationId = "app.gravity.quickdash"
		minSdk = 26
		targetSdk = 37
		versionCode = runNumber
		versionName = "0.1.$runNumber"
		buildConfigField("String", "GIT_SHA", "\"$gitSha\"")
		buildConfigField("String", "BUILD_TIME", "\"$buildTime\"")
	}

	signingConfigs {
		if (keystorePath != null) {
			create("ci") {
				storeFile = file(keystorePath)
				storePassword = System.getenv("QD_STORE_PASS")
				keyAlias = System.getenv("QD_KEY_ALIAS")
				keyPassword = System.getenv("QD_STORE_PASS")
			}
		}
	}

	buildTypes {
		release {
			isMinifyEnabled = false
			if (keystorePath != null) signingConfig = signingConfigs.getByName("ci")
		}
	}

	compileOptions {
		sourceCompatibility = JavaVersion.VERSION_17
		targetCompatibility = JavaVersion.VERSION_17
	}

	buildFeatures {
		buildConfig = true
	}

	// Lint is not part of the APK build here; it only added a way for CI to fail on warnings.
	lint {
		checkReleaseBuilds = false
	}

	dependenciesInfo {
		includeInApk = false
		includeInBundle = false
	}
}

dependencies {
	implementation(platform(libs.androidx.compose.bom))
	implementation(libs.androidx.core.ktx)
	implementation(libs.androidx.activity.compose)
	implementation(libs.androidx.lifecycle.viewmodel.compose)
	implementation(libs.androidx.lifecycle.runtime.compose)
	implementation(libs.androidx.compose.ui)
	implementation(libs.androidx.compose.ui.graphics)
	implementation(libs.androidx.compose.foundation)
	implementation(libs.kotlinx.serialization.json)
}
