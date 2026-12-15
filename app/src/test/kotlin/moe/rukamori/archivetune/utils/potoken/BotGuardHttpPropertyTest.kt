/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.utils.potoken

import moe.rukamori.archivetune.testing.Gen
import moe.rukamori.archivetune.testing.PropertyRunner.forAllSuspend
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Collections

class BotGuardHttpPropertyTest {
    private val trustedHosts = listOf("www.youtube.com", "www.google.com", "www.gstatic.com")

    @Test
    fun untrustedOriginsAndNonHttpsSchemesAlwaysFailWithZeroRequests() {
        val untrustedUrlGen =
            Gen.create(
                edgeCases =
                    listOf(
                        "http://www.youtube.com/?hl=en",
                        "http://www.google.com/js/th/interpreter.js",
                        "https://consent.youtube.com/m",
                        "https://youtube.com/",
                        "https://evil.example.com/botguard",
                        "not-a-valid-url",
                        "",
                    ),
            ) { rng ->
                when (rng.nextInt(4)) {
                    0 -> "http://${trustedHosts[rng.nextInt(trustedHosts.size)]}/path/${rng.nextInt(1000)}"
                    1 -> "https://sub${rng.nextInt(100)}.example.com/p/${rng.nextInt(100)}"
                    2 -> "https://consent.youtube.com/m?id=${rng.nextInt(1000)}"
                    else -> "ftp://www.youtube.com/${rng.nextInt(100)}"
                }
            }

        forAllSuspend(
            gen = untrustedUrlGen,
            iterations = 250,
            name = "BotGuardHttp rejects untrusted origins with zero network calls",
        ) { url ->
            val recorder = FakeClient { req -> response(req, 200, "should not be reached") }
            val result = runCatching { recorder.http().fetch(url) }

            assertTrue("Expected PoTokenException for $url", result.exceptionOrNull() is PoTokenException)
            assertEquals(0, recorder.requests.size)
        }
    }

    @Test
    fun consentCookieIsAttachedStrictlyToYoutubeHostOnly() {
        val trustedUrlGen =
            Gen.create(
                edgeCases = trustedHosts.map { "https://$it/test" },
            ) { rng ->
                val host = trustedHosts[rng.nextInt(trustedHosts.size)]
                "https://$host/resource/${rng.nextInt(10_000)}"
            }

        forAllSuspend(
            gen = trustedUrlGen,
            iterations = 250,
            name = "BotGuardHttp sends SOCS=CAE= only to youtube.com",
        ) { url ->
            val recorder = FakeClient { req -> response(req, 200, "ok-body") }
            val body = recorder.http().fetch(url)

            assertEquals("ok-body", body)
            assertEquals(1, recorder.requests.size)
            val sent = recorder.requests.single()
            if (sent.url.host == "www.youtube.com") {
                assertEquals("SOCS=CAE=", sent.header("Cookie"))
            } else {
                assertNull(sent.header("Cookie"))
            }
        }
    }

    @Test
    fun getRedirectChainsRespectExactMaxRedirectsBound() {
        forAllSuspend(
            gen = Gen.int(0..(BotGuardHttp.MAX_REDIRECTS + 4)),
            iterations = 200,
            name = "BotGuardHttp redirect hop limit",
        ) { hopCount ->
            val recorder =
                FakeClient { req ->
                    val currentHop = req.url.queryParameter("hop")?.toInt() ?: 0
                    if (currentHop < hopCount) {
                        val nextHost = trustedHosts[(currentHop + 1) % trustedHosts.size]
                        redirect(req, "https://$nextHost/step?hop=${currentHop + 1}", 302)
                    } else {
                        response(req, 200, "done-$hopCount")
                    }
                }

            val result = runCatching { recorder.http().fetch("https://www.youtube.com/step?hop=0") }
            if (hopCount <= BotGuardHttp.MAX_REDIRECTS) {
                assertEquals("done-$hopCount", result.getOrThrow())
                assertEquals(hopCount + 1, recorder.requests.size)
            } else {
                assertTrue(result.exceptionOrNull() is PoTokenException)
                assertEquals(BotGuardHttp.MAX_REDIRECTS + 1, recorder.requests.size)
            }
        }
    }

    @Test
    fun postRequestsNeverFollowRedirectsEvenToTrustedHosts() {
        val redirectCodeGen = Gen.elementOf(301, 302, 303, 307, 308)
        forAllSuspend(
            genA = redirectCodeGen,
            genB = Gen.elementOf(trustedHosts),
            iterations = 200,
            name = "BotGuardHttp never replays POST across redirect",
        ) { code, targetHost ->
            val recorder =
                FakeClient { req ->
                    redirect(req, "https://$targetHost/api/jnn/v1/Other", code)
                }

            val result =
                runCatching {
                    recorder.http().fetch(
                        url = "https://www.youtube.com/api/jnn/v1/GenerateIT",
                        jsonBody = "[\"key\",\"payload\"]",
                    )
                }

            assertTrue(result.exceptionOrNull() is PoTokenException)
            assertEquals(1, recorder.requests.size)
        }
    }

    @Test
    fun non200NonRedirectStatusAlwaysThrowsPoTokenExceptionWithCode() {
        val errorStatusGen = Gen.elementOf(204, 400, 401, 403, 404, 429, 500, 502, 503)
        forAllSuspend(
            gen = errorStatusGen,
            iterations = 200,
            name = "BotGuardHttp non-200 status fails with HTTP code",
        ) { statusCode ->
            val recorder = FakeClient { req -> response(req, statusCode, "err") }
            val failure =
                runCatching { recorder.http().fetch("https://www.youtube.com/?hl=en") }
                    .exceptionOrNull()

            assertTrue(failure is PoTokenException)
            assertEquals("BotGuard HTTP $statusCode", failure?.message)
        }
    }

    private class FakeClient(
        private val respond: (Request) -> Response,
    ) {
        val requests: MutableList<Request> = Collections.synchronizedList(mutableListOf())

        private val client =
            OkHttpClient
                .Builder()
                .followRedirects(false)
                .followSslRedirects(false)
                .addInterceptor { chain ->
                    requests += chain.request()
                    respond(chain.request())
                }.build()

        fun http(): BotGuardHttp = BotGuardHttp(client, "Mozilla/5.0 PBT")
    }

    private companion object {
        fun response(
            request: Request,
            code: Int,
            body: String,
        ): Response =
            Response
                .Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(code)
                .message("HTTP $code")
                .body(body.toResponseBody())
                .build()

        fun redirect(
            request: Request,
            location: String,
            code: Int,
        ): Response =
            response(request, code, "")
                .newBuilder()
                .header("Location", location)
                .build()
    }
}
