package codes.dreaming.cloudmedia.network

import okhttp3.Cookie
import okhttp3.Headers
import okhttp3.HttpUrl
import okhttp3.Request

// The app or OkHttp sets these itself. Replacing them breaks sign-in, video playback or the request.
private val RESERVED = setOf(
  "accept-encoding", "connection", "content-length", "content-type", "cookie", "host", "range",
  "transfer-encoding", "x-api-key",
)

// Splits the stored form, one "Name: value" per line.
internal fun headerPairs(text: String): List<Pair<String, String>> =
  text.lines().filter { it.isNotBlank() }.map { it.substringBefore(":") to it.substringAfter(":", "") }

// Skips empty pairs. Returns null if any other pair is not a header the user may set.
internal fun parseHeaders(pairs: List<Pair<String, String>>): Headers? {
  val headers = Headers.Builder()
  for ((name, value) in pairs.map { (name, value) -> name.trim() to value.trim() }) {
    if (name.isEmpty() && value.isEmpty()) continue
    if (value.isEmpty() || ':' in name || name.lowercase() in RESERVED) return null
    try {
      headers.set(name, value)
    } catch (_: IllegalArgumentException) {
      return null
    }
  }
  return headers.build()
}

// These can hold proxy secrets, so they never go over HTTP or to any other origin.
internal fun Request.withCustomHeaders(primary: HttpUrl?, headers: Headers): Request {
  if (headers.size == 0 || !url.isHttps || primary?.sameOrigin(url) != true) return this
  return newBuilder().apply { headers.forEach { (name, value) -> header(name, value) } }.build()
}

// OkHttp replaces the whole Cookie header when the jar has any cookie, such as one set by a proxy.
internal fun List<Cookie>.withSession(url: HttpUrl, token: String?): List<Cookie> {
  if (isEmpty() || token == null || any { it.name == "immich_access_token" }) return this
  return this + Cookie.Builder().name("immich_access_token").value(token).domain(url.host).build()
}
