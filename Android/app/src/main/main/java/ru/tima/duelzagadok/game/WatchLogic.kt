package ru.tima.duelzagadok.game

/** Логика «Смотреть вместе»: разбор ссылок и расчёт позиции воспроизведения. */
object WatchLogic {
    sealed class Media {
        data class YouTube(val id: String, val url: String) : Media()
        data class Video(val url: String) : Media()
    }

    fun parseUrl(raw: String): Media? {
        val url = raw.trim()
        if (url.isEmpty()) return null
        return try {
            val u = java.net.URI(url)
            val host = (u.host ?: return null).removePrefix("www.").lowercase()
            when {
                host == "youtu.be" -> {
                    val id = u.path.split("/").filter { it.isNotEmpty() }.firstOrNull()
                    if (id != null) Media.YouTube(id, url) else null
                }
                host == "youtube.com" || host == "m.youtube.com" || host == "youtube-nocookie.com" -> {
                    var id = queryParam(u.query, "v")
                    if (id == null) {
                        val m = Regex("/(?:shorts|embed|live)/([A-Za-z0-9_-]{6,})").find(u.path)
                        id = m?.groupValues?.get(1)
                    }
                    if (id != null) Media.YouTube(id, url) else null
                }
                Regex("\\.(mp4|webm|ogg|ogv|m4v|mov)(\\?|$)", RegexOption.IGNORE_CASE).containsMatchIn(u.path) ->
                    Media.Video(url)
                else -> Media.Video(url)
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun queryParam(query: String?, key: String): String? {
        if (query == null) return null
        return query.split("&").firstOrNull { it.startsWith("$key=") }?.substringAfter("=")
    }

    fun mediaKey(media: Media?): String = when (media) {
        is Media.YouTube -> "yt:${media.id}"
        is Media.Video -> "vid:${media.url}"
        null -> ""
    }

    /** Позиция по данным комнаты с учётом времени с последнего обновления. */
    fun hostNow(playing: Boolean, time: Double, rate: Double, updatedAt: Long, nowMs: Long): Double =
        if (playing) time + (nowMs - updatedAt) / 1000.0 * rate else time
}
