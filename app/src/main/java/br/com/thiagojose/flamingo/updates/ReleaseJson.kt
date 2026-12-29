package br.com.thiagojose.flamingo.updates

import android.util.JsonReader
import android.util.JsonToken
import java.io.IOException

/** Lê somente dados da publicação. Títulos, notas e links livres nunca aparecem no app. */
internal fun parseRelease(json: String): Release = try {
    JsonReader(json.reader()).use { reader ->
        var tag: String? = null
        var draft: Boolean? = null
        var preview: Boolean? = null
        val assets = mutableListOf<ReleaseAsset>()
        reader.fields { key ->
            when (key) {
                "tag_name" -> tag = text()
                "draft" -> draft = nextBoolean()
                "prerelease" -> preview = nextBoolean()
                "assets" -> {
                    beginArray()
                    while (hasNext()) assets.add(asset())
                    endArray()
                }
                else -> skipValue()
            }
        }
        require(reader.peek() == JsonToken.END_DOCUMENT)
        Release.validate(requireNotNull(tag), requireNotNull(draft), requireNotNull(preview), assets)
    }
} catch (_: IOException) {
    throw IllegalArgumentException("Publicação inválida")
}

private fun JsonReader.asset(): ReleaseAsset {
    var name: String? = null
    var bytes: Long? = null
    var state: String? = null
    var url: String? = null
    var digest: String? = null
    fields { key ->
        when (key) {
            "name" -> name = text()
            "size" -> {
                require(peek() == JsonToken.NUMBER)
                bytes = nextString().toLong()
            }
            "state" -> state = text()
            "browser_download_url" -> url = text()
            "digest" -> if (peek() == JsonToken.NULL) nextNull() else digest = text()
            else -> skipValue()
        }
    }
    return ReleaseAsset(requireNotNull(name), requireNotNull(bytes), requireNotNull(state), requireNotNull(url), digest)
}

private fun JsonReader.text(): String {
    require(peek() == JsonToken.STRING)
    return nextString()
}

private inline fun JsonReader.fields(read: JsonReader.(String) -> Unit) {
    val names = mutableSetOf<String>()
    beginObject()
    while (hasNext()) {
        val name = nextName()
        require(names.add(name))
        read(name)
    }
    endObject()
}
