package com.al3ab.app

data class Game(
    val id: String,
    val name: String,
    val version: String,
    val description: String,
    val category: String,
    val iconUrl: String,
    val packageUrl: String,
    val sizeBytes: Long,
    val sha256: String,
    val offlineSupported: Boolean,
    val availability: String
) {
    val canInstall: Boolean
        get() = availability == "available" &&
            packageUrl.startsWith("https://") &&
            sha256.matches(Regex("^[a-fA-F0-9]{64}$")) &&
            id.matches(Regex("^[a-z0-9][a-z0-9-]{1,63}$"))
}

data class InstalledGame(
    val id: String,
    val name: String,
    val version: String,
    val directory: java.io.File
)
