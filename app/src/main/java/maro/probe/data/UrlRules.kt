package maro.probe.data

import java.net.URI
import java.net.URLEncoder

sealed interface UrlCheck {
    data class Ok(val url: String) : UrlCheck
    data object Empty : UrlCheck
    data object Invalid : UrlCheck
    data class Page(val host: String) : UrlCheck
}

/**
 * Rules for the link the user pastes. Pure Kotlin so the behaviour is unit tested on the JVM.
 *
 * Shotstack reads the file behind a link, it never opens a page, so links that point at a player
 * are reported as a page rather than sent off and failed.
 */
object UrlRules {

    /** Hosts that serve a player page rather than the video file itself. */
    private val pageHosts = listOf(
        "youtube.com", "youtu.be", "youtube-nocookie.com",
        "vimeo.com", "dailymotion.com", "twitch.tv",
        "facebook.com", "fb.watch", "instagram.com", "tiktok.com",
        "twitter.com", "x.com",
        "drive.google.com", "docs.google.com", "dropbox.com", "1drv.ms", "onedrive.live.com",
    )

    fun check(raw: String): UrlCheck {
        val text = raw.trim()
        if (text.isEmpty()) return UrlCheck.Empty
        val uri = try {
            URI(text)
        } catch (e: Exception) {
            return UrlCheck.Invalid
        }
        val scheme = uri.scheme?.lowercase()
        if (scheme != "http" && scheme != "https") return UrlCheck.Invalid
        val host = uri.host?.lowercase() ?: return UrlCheck.Invalid
        if (host.isEmpty() || !host.contains('.')) return UrlCheck.Invalid
        val isPage = pageHosts.any { host == it || host.endsWith(".$it") }
        return if (isPage) UrlCheck.Page(host) else UrlCheck.Ok(text)
    }

    /** Percent-encodes the whole link; the API path takes it encoded and a raw link returns 404. */
    fun encode(raw: String): String =
        URLEncoder.encode(raw, "UTF-8").replace("+", "%20")

    fun endpoint(raw: String): String = "https://api.shotstack.io/edit/v1/probe/" + encode(raw)
}
