pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement { repositories { google(); mavenCentral() } }
rootProject.name = "voice-nusa-control"
include(":app", ":presentation", ":voice-engine", ":speech-recognition", ":intent-engine", ":command-manager",
    ":android-accessibility", ":app-controller", ":text-controller", ":feedback-engine", ":security-manager", ":data-storage")
