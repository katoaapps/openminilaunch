pluginManagement {
    // Isolate the 4.0.4 startup VerifyError without changing AGP or app code.
    buildscript {
        repositories {
            google()
            mavenCentral()
        }
        dependencies {
            classpath("com.android.tools:r8:9.3.38")
        }
    }
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}
rootProject.name = "OpenMiniLaunch"
include(
    ":app",
    ":minkpad-core",
    ":minkboard-model",
    ":minkboard-core",
    ":minkboard-data-android",
    ":minkboard-focus-android",
    ":minkboard-compose",
    ":sable-design",
    ":sable-games-runtime",
    ":sable-games-console",
)
