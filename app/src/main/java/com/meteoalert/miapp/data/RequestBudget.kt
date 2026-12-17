package com.meteoalert.miapp.data

/** Persistencia del contador diario (SharedPreferences en la app; en memoria en tests). */
interface BudgetStore {
    fun load(): Pair<String, Int>?
    fun save(day: String, used: Int)
}

/**
 * Presupuesto de peticiones a Open-Meteo (límite gratuito ≈ 600 localizaciones/min y ≈ 10 000/día por IP).
 * Cada petición cuesta tantas unidades como localizaciones lleva. Compartido por Alertas y Tiempo.
 *  - [acquire]: lanza RateLimited si superaría el minuto, el día o hay un 429 reciente (pausa).
 *  - [ttlFactor]: alarga los TTL de caché al gastar presupuesto (×1 <50 %, ×2 <80 %, ×4 después).
 */
class RequestBudget(
    private val store: BudgetStore? = null,
    private val clock: () -> Long = System::currentTimeMillis,
    val perMinute: Int = 450,
    val daily: Int = 6000,
) {
    private var day = ""
    private var used = 0
    private val recent = ArrayDeque<Pair<Long, Int>>()
    private var pausedUntil = 0L

    private fun dayKey() = (clock() / 86_400_000L).toString()

    @Synchronized private fun roll() {
        val k = dayKey()
        if (day.isEmpty()) store?.load()?.let { if (it.first == k) { day = k; used = it.second } }
        if (day != k) { day = k; used = 0 }
        val now = clock()
        while (recent.isNotEmpty() && now - recent.first().first >= 60_000) recent.removeFirst()
    }

    @Synchronized fun usedToday(): Int { roll(); return used }

    @Synchronized fun ttlFactor(): Int {
        roll()
        val f = used.toDouble() / daily
        return if (f < 0.5) 1 else if (f < 0.8) 2 else 4
    }

    @Synchronized fun exhausted(): Boolean { roll(); return used >= daily || clock() < pausedUntil }

    @Synchronized fun acquire(cost: Int) {
        roll()
        if (clock() < pausedUntil || used + cost > daily || recent.sumOf { it.second } + cost > perMinute) {
            throw FeedException(FeedError.RateLimited)
        }
    }

    @Synchronized fun record(cost: Int) {
        roll()
        used += cost
        recent.addLast(clock() to cost)
        store?.save(day, used)
    }

    /** El servidor devolvió 429: pausa 60 s y cuenta lo gastado como ya consumido en el minuto. */
    @Synchronized fun rateLimited() { pausedUntil = clock() + 60_000 }

    companion object {
        /** Instancia global; la app le asigna un [BudgetStore] persistente al arrancar. */
        @Volatile var shared = RequestBudget()
    }
}

class PrefsBudgetStore(private val prefs: android.content.SharedPreferences) : BudgetStore {
    override fun load(): Pair<String, Int>? = prefs.getString("day", null)?.let { it to prefs.getInt("used", 0) }
    override fun save(day: String, used: Int) { prefs.edit().putString("day", day).putInt("used", used).apply() }
}
