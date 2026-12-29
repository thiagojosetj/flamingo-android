package br.com.thiagojose.flamingo.updates

internal const val REPOSITORY = "https://github.com/thiagojosetj/flamingo-android"

internal data class ReleaseAsset(
    val name: String,
    val bytes: Long,
    val state: String,
    val url: String,
    val digest: String?,
)

internal class Release(
    val version: String,
    val bytes: Long,
    val sha256: String?,
) {
    private val components = parseVersion(version)
    val fileName = if (version == "1.0.0") "Flamingo-1.0.0.apk" else "Flamingo.apk"
    val downloadUrl = "$REPOSITORY/releases/download/v$version/$fileName"

    init {
        require(bytes > 0)
        require(sha256 == null || Regex("[0-9a-f]{64}").matches(sha256))
    }

    fun isNewerThan(installed: String): Boolean {
        val current = parseVersion(installed.removeSuffix("-dev"))
        val index = components.indices.firstOrNull { components[it] != current[it] } ?: return false
        return components[index] > current[index]
    }

    companion object {
        private fun parseVersion(value: String): List<Int> {
            require(value.length in 5..32)
            val parts = value.split('.')
            require(parts.size == 3)
            return parts.map { part ->
                val number = part.toInt()
                require(number >= 0 && part == number.toString())
                number
            }
        }

        // A URL fornecida pelo GitHub só serve para conferência. O destino é sempre reconstruído.
        fun validate(tag: String, draft: Boolean, prerelease: Boolean, assets: List<ReleaseAsset>): Release {
            require(!draft && !prerelease && tag.startsWith('v'))
            val asset = requireNotNull(assets.singleOrNull { it.name.endsWith(".apk", ignoreCase = true) })
            require(asset.state == "uploaded")
            val hash = asset.digest?.let {
                require(it.startsWith("sha256:"))
                it.removePrefix("sha256:")
            }
            val release = Release(tag.substring(1), asset.bytes, hash)
            require(asset.name == release.fileName && asset.url == release.downloadUrl)
            return release
        }
    }
}
