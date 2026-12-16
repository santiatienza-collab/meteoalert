package com.meteoalert.miapp.data

/** Reintenta [block] con backoff exponencial ante errores recuperables. */
fun <T> withRetry(
    attempts: Int = 3,
    baseDelayMs: Long = 500,
    sleep: (Long) -> Unit = { Thread.sleep(it) },
    block: () -> T,
): T {
    var last: FeedException? = null
    for (n in 0 until attempts) {
        try {
            return block()
        } catch (e: FeedException) {
            if (!isRetryable(e.error)) throw e
            last = e
            if (n < attempts - 1) sleep(baseDelayMs shl n)
        }
    }
    throw last!!
}

fun isRetryable(e: FeedError) = when (e) {
    is FeedError.Parse -> false
    is FeedError.Http -> e.code >= 500
    else -> true
}
