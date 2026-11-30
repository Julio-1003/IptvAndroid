package com.example.iptv

data class Channel(
    val name: String,
    val url: String,
    val group: String,
    val logo: String?
)

object M3uParser {
    private val attrRegex = Regex("([\\w-]+)=\"([^\"]*)\"")

    fun parse(text: String): List<Channel> {
        val out = ArrayList<Channel>()
        var pendingName: String? = null
        var pendingGroup = "Sin grupo"
        var pendingLogo: String? = null

        for (raw in text.lineSequence()) {
            val line = raw.trim()
            when {
                line.startsWith("#EXTINF") -> {
                    val attrs = attrRegex.findAll(line)
                        .associate { it.groupValues[1].lowercase() to it.groupValues[2] }
                    pendingName = line.substringAfterLast(',').trim().ifEmpty { "Sin nombre" }
                    pendingGroup = attrs["group-title"]?.takeIf { it.isNotBlank() } ?: "Sin grupo"
                    pendingLogo = attrs["tvg-logo"]?.takeIf { it.isNotBlank() }
                }
                line.isNotEmpty() && !line.startsWith("#") && pendingName != null -> {
                    out += Channel(pendingName, line, pendingGroup, pendingLogo)
                    pendingName = null
                    pendingGroup = "Sin grupo"
                    pendingLogo = null
                }
            }
        }
        return out
    }
}
