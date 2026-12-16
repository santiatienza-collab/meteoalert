package com.meteoalert.miapp.data

import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit

/** Abstracción HTTP (permite falsearla en tests). Lanza FeedException. */
fun interface HttpGetter { fun get(url: String): String }

class OkHttpGetter(
    callTimeoutSeconds: Long = 15,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS).callTimeout(callTimeoutSeconds, TimeUnit.SECONDS).build(),
) : HttpGetter {
    override fun get(url: String): String = try {
        client.newCall(Request.Builder().url(url).build()).execute().use { r ->
            when {
                r.code == 429 -> throw FeedException(FeedError.RateLimited)
                !r.isSuccessful -> throw FeedException(FeedError.Http(r.code))
                else -> r.body?.string() ?: throw FeedException(FeedError.Parse("cuerpo vacío"))
            }
        }
    } catch (e: SocketTimeoutException) {
        throw FeedException(FeedError.Timeout, e)
    } catch (e: IOException) {
        throw FeedException(FeedError.Network, e)
    }
}
