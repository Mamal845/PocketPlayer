package com.example.pocketplayer

import java.net.URI

internal data class ArtworkThumbnail(val url: String, val width: Int, val height: Int)

private fun artworkUri(url: String): URI? = try {
    URI(url).takeIf { it.host != null && it.userInfo == null &&
        (it.scheme.equals("https", true) || it.scheme.equals("http", true)) }
} catch (_: java.net.URISyntaxException) {
    null
}

internal fun bestArtwork(images: List<ArtworkThumbnail>): String? = images
    .filter { artworkUri(it.url) != null }
    .maxByOrNull { it.width.coerceAtLeast(0).toLong() * it.height.coerceAtLeast(0) }?.url

private val youtubeThumbnail = Regex("/(?:default|mqdefault|hqdefault|sddefault|maxresdefault)\\.jpg$")
private val avatarSize = Regex("=(?:w[0-9]+-h[0-9]+|s[0-9]+)(?=[-?&#]|$)")
private fun String.inDomain(domain: String) = equals(domain, true) || endsWith(".$domain", true)

internal fun artworkCandidates(url: String): List<String> {
    val uri = artworkUri(url) ?: return emptyList()
    val path = uri.rawPath
    val match = youtubeThumbnail.find(path)
    if (uri.host.inDomain("ytimg.com") && path.startsWith("/vi/") && match != null) {
        val prefix = url.substringBefore(path) + path.substring(0, match.range.first)
        val suffix = url.substringAfter(path)
        val sizes = listOf("maxresdefault", "sddefault", "hqdefault", "mqdefault", "default")
        val originalSize = match.value.removePrefix("/").removeSuffix(".jpg")
        return (sizes.take(maxOf(3, sizes.indexOf(originalSize))).map { "$prefix/$it.jpg$suffix" } + url).distinct()
    }
    if (uri.host.inDomain("googleusercontent.com") || uri.host.inDomain("ggpht.com")) {
        val size = avatarSize.find(path)
        val dimension = size?.value?.drop(2)?.substringBefore('-')?.toIntOrNull()
        if (size != null && dimension != null && dimension < 800) {
            val upgraded = path.replaceRange(size.range, "=w800-h800")
            return listOf(url.replaceFirst(path, upgraded), url)
        }
    }
    return listOf(url)
}

internal fun isMaxResArtwork(url: String): Boolean = artworkUri(url)?.let {
    it.host.inDomain("ytimg.com") && it.path.endsWith("/maxresdefault.jpg")
} == true
