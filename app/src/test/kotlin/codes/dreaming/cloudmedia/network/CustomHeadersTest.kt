package codes.dreaming.cloudmedia.network

import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.tls.HandshakeCertificates
import okhttp3.tls.HeldCertificate
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CustomHeadersTest {
  private val certificate = HeldCertificate.Builder().addSubjectAlternativeName("localhost").build()
  private val tls = HandshakeCertificates.Builder()
    .heldCertificate(certificate).addTrustedCertificate(certificate.certificate).build()
  private val wan = MockWebServer().apply { useHttps(tls.sslSocketFactory(), false) }
  private val other = MockWebServer().apply { useHttps(tls.sslSocketFactory(), false) }
  private val plain = MockWebServer()
  private val primary = apiBase(wan.url("/").toString())!!
  private val headers = parseHeaders(listOf("CF-Access-Client-Id" to "id", "CF-Access-Client-Secret" to "secret"))!!
  private val base = OkHttpClient.Builder().sslSocketFactory(tls.sslSocketFactory(), tls.trustManager).build()
  private val client = clientFor(primary)

  private fun clientFor(primary: HttpUrl, route: LanRoute? = null) = base.newBuilder()
    .addNetworkInterceptor { it.proceedWithServerCredentials(primary, route, headers) }.build()

  @After fun close() {
    listOf(wan, other, plain).forEach { it.shutdown() }
  }

  private fun OkHttpClient.get(url: HttpUrl) = newCall(Request.Builder().url(url).build()).execute().close()

  private fun MockWebServer.secret() = takeRequest().getHeader("CF-Access-Client-Secret")

  @Test fun readsStoredHeadersAndSkipsEmptyRows() {
    val parsed = parseHeaders(headerPairs("X-One: a:b\nX-Two: 2") + ("" to " "))!!
    assertEquals(listOf("X-One" to "a:b", "X-Two" to "2"), parsed.toList())
    assertEquals(0, parseHeaders(headerPairs(""))!!.size)
  }

  @Test fun rejectsBrokenAndReservedHeaders() {
    val bad = listOf(
      "Name" to "", "" to "value", "Bad Name" to "x", "X-A: b" to "c", "X-A" to "caf\u00e9",
      "cookie" to "a=b", "X-API-Key" to "k", "Range" to "x",
    )
    for (pair in bad) {
      assertNull(pair.toString(), parseHeaders(listOf(pair)))
    }
  }

  @Test fun sendsHeadersToTheServer() {
    wan.enqueue(MockResponse())
    client.get(primary)
    val request = wan.takeRequest()
    assertEquals("id", request.getHeader("CF-Access-Client-Id"))
    assertEquals("secret", request.getHeader("CF-Access-Client-Secret"))
  }

  @Test fun redirectsToAnotherOriginDoNotCarryHeaders() {
    for (target in listOf(other, plain)) {
      wan.enqueue(MockResponse().setResponseCode(302).setHeader("Location", target.url("/login")))
      target.enqueue(MockResponse())
      client.get(primary)
      assertEquals("secret", wan.secret())
      assertNull(target.secret())
    }
  }

  @Test fun plainHttpServerNeverGetsHeaders() {
    plain.enqueue(MockResponse())
    clientFor(plain.url("/")).get(plain.url("/"))
    assertNull(plain.secret())
  }

  @Test fun localAddressNeverGetsHeaders() {
    val local = apiBase(other.url("/").toString())!!
    val route = LanRoute(primary, local, "home", { 1L }, base)
    other.enqueue(MockResponse().setBody("""[{"id":"home"}]"""))
    other.enqueue(MockResponse().setBody("local"))
    val lanClient = clientFor(primary, route)
    val request = Request.Builder().url(primary.resolve("albums")!!).build()
    assertEquals("local", MediaClient(lanClient, lanClient) { route }.readText(request))
    repeat(2) { assertNull(other.secret()) }
  }

  @Test fun versionCheckSendsHeaders() {
    wan.enqueue(MockResponse().setBody("""[{"id":"home"}]"""))
    assertEquals("home", base.primaryVersionId(primary, headers))
    assertEquals("secret", wan.secret())
  }

  @Test fun proxyCookieDoesNotReplaceTheSession() {
    val stored = mutableListOf<Cookie>()
    val jar = object : CookieJar {
      override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) { stored += cookies }
      override fun loadForRequest(url: HttpUrl) = stored.withSession(url, "token")
    }
    val session = base.newBuilder().cookieJar(jar)
      .addInterceptor { it.proceed(it.request().newBuilder().header("Cookie", "immich_access_token=token").build()) }
      .build()
    wan.enqueue(MockResponse().setHeader("Set-Cookie", "CF_Authorization=jwt; Path=/"))
    wan.enqueue(MockResponse())
    repeat(2) { session.get(primary) }
    assertEquals("immich_access_token=token", wan.takeRequest().getHeader("Cookie"))
    assertEquals("CF_Authorization=jwt; immich_access_token=token", wan.takeRequest().getHeader("Cookie"))
  }

  @Test fun sessionIsOnlyAddedWhenMissing() {
    val url = "https://photos.example/".toHttpUrl()
    val proxy = Cookie.Builder().name("CF_Authorization").value("jwt").domain(url.host).build()
    val session = Cookie.Builder().name("immich_access_token").value("new").domain(url.host).build()
    assertEquals(emptyList<Cookie>(), emptyList<Cookie>().withSession(url, "token"))
    assertEquals(listOf(proxy), listOf(proxy).withSession(url, null))
    assertEquals(listOf(proxy, session), listOf(proxy, session).withSession(url, "old"))
  }
}
