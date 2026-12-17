package com.meteoalert.miapp.data

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import kotlin.math.roundToInt

/** Precipitación prevista (mm/h) de una celda de la rejilla para +1 h, +2 h y +3 h respecto a [PrecipForecast.baseTimeMs]. */
data class PrecipCell(val lat: Double, val lon: Double, val mm: List<Double>)

/** [baseTimeMs] = hora en punto actual (epoch ms); mm[0] es la hora siguiente. [stepDeg] = paso de la rejilla peninsular. */
data class PrecipForecast(val baseTimeMs: Long, val stepDeg: Double, val cells: List<PrecipCell>)

/** Una petición Open-Meteo y los puntos (lat, lon) que pide, en el mismo orden que la respuesta. */
class PrecipBatch(val url: String, val points: List<Pair<Double, Double>>)

/** Fase 1 = rejilla gruesa (0,5 grados, rápida); fase 2 = nodos intermedios hasta 0,25 grados (progresiva). */
class PrecipPlan(val coarse: List<PrecipBatch>, val fine: List<PrecipBatch>)

/**
 * Rejilla alineada a múltiplos de 0,25: península + Baleares a 0,25 (1881 puntos) y Canarias a 0,5 (55).
 * Los nodos de índice par (múltiplos de 0,5) forman la rejilla gruesa y se piden primero.
 */
object PrecipGrid {
    const val STEP = 0.25
    const val COARSE_STEP = 0.5
    const val CANARY_STEP = 0.5
    const val CHUNK = 150
    const val HOURS = 3
    /** Open-Meteo gratuito da 429 por encima de ~600 localizaciones/min (511 en ráfaga funcionó; 834 no). */
    const val MAX_PER_MINUTE = 540
    /** Presupuesto propio por día UTC (límite gratuito: 10000 llamadas/día). */
    const val DAILY_BUDGET = 8000

    private fun axis(from: Double, to: Double, step: Double): List<Double> {
        val n = ((to - from) / step + 1e-9).toInt()
        return (0..n).map { ((from + it * step) * 100).roundToInt() / 100.0 }
    }

    private fun even(v: Double) = Math.floorMod((v / STEP).roundToInt(), 2) == 0
    private fun isCoarse(p: Pair<Double, Double>) = even(p.first) && even(p.second)

    private val pen by lazy { axis(35.75, 43.75, STEP).flatMap { la -> axis(-9.5, 4.5, STEP).map { la to it } } }
    private val can by lazy { axis(27.5, 29.5, CANARY_STEP).flatMap { la -> axis(-18.5, -13.5, CANARY_STEP).map { la to it } } }

    val coarsePoints: List<Pair<Double, Double>> by lazy { pen.filter(::isCoarse) + can }
    val finePoints: List<Pair<Double, Double>> by lazy { pen.filterNot(::isCoarse) }
    val points: List<Pair<Double, Double>> by lazy { coarsePoints + finePoints }

    fun batch(p: List<Pair<Double, Double>>) = PrecipBatch(
        "https://api.open-meteo.com/v1/forecast?latitude=${p.joinToString(",") { "%.2f".format(java.util.Locale.ROOT, it.first) }}" +
            "&longitude=${p.joinToString(",") { "%.2f".format(java.util.Locale.ROOT, it.second) }}" +
            "&hourly=precipitation&forecast_hours=5&timeformat=unixtime&timezone=UTC",
        p,
    )

    fun plan() = PrecipPlan(coarsePoints.chunked(CHUNK).map(::batch), finePoints.chunked(CHUNK).map(::batch))
    fun urls(): List<String> = plan().let { it.coarse + it.fine }.map { it.url }
}

object PrecipForecastParser {
    /** Cuerpo multi-coordenada (array) o de un punto (objeto). Toma las 3 horas posteriores a [nowMs]; NaN/null -> 0. */
    fun parse(body: String, nowMs: Long): List<PrecipCell> {
        val arr = try {
            if (body.trimStart().startsWith("[")) JSONArray(body) else JSONArray().put(JSONObject(body))
        } catch (e: JSONException) {
            throw FeedException(FeedError.Parse(e.message ?: "json"), e)
        }
        val base = baseHour(nowMs)
        return (0 until arr.length()).map { i ->
            val o = arr.optJSONObject(i) ?: throw FeedException(FeedError.Parse("celda $i"))
            val h = o.optJSONObject("hourly") ?: throw FeedException(FeedError.Parse("sin hourly"))
            val t = h.optJSONArray("time") ?: throw FeedException(FeedError.Parse("sin time"))
            val p = h.optJSONArray("precipitation") ?: throw FeedException(FeedError.Parse("sin precipitation"))
            val mm = (1..PrecipGrid.HOURS).map { k ->
                val idx = (0 until t.length()).firstOrNull { t.optLong(it) * 1000 == base + k * HOUR }
                val v = idx?.let { if (p.isNull(it)) Double.NaN else p.optDouble(it, Double.NaN) } ?: Double.NaN
                if (v.isNaN() || v < 0) 0.0 else v
            }
            PrecipCell(o.optDouble("latitude"), o.optDouble("longitude"), mm)
        }
    }

    const val HOUR = 3_600_000L
    fun baseHour(nowMs: Long) = nowMs - Math.floorMod(nowMs, HOUR)
}

/** Caché en disco de la previsión (nodos ya descargados) y del gasto diario de localizaciones. */
class PrecipSnapshot(
    val fetchedAtMs: Long, val baseTimeMs: Long, val cells: List<PrecipCell>,
    val budgetDay: Long = 0, val budgetUsed: Int = 0,
)

interface PrecipStore { fun load(): PrecipSnapshot?; fun save(s: PrecipSnapshot) }

/** Archivo JSON (p. ej. File(context.cacheDir, "precip.json")). Escritura atómica (tmp + rename). */
class FilePrecipStore(private val file: java.io.File) : PrecipStore {
    override fun load(): PrecipSnapshot? = try {
        if (!file.exists()) null else {
            val o = JSONObject(file.readText())
            val a = o.getJSONArray("cells")
            PrecipSnapshot(
                o.getLong("fetchedAt"), o.getLong("base"),
                (0 until a.length()).map { i ->
                    val c = a.getJSONArray(i)
                    PrecipCell(c.getDouble(0), c.getDouble(1), (2 until c.length()).map { c.getDouble(it) })
                },
                o.optLong("budgetDay"), o.optInt("budgetUsed"),
            )
        }
    } catch (e: Exception) { null }

    override fun save(s: PrecipSnapshot) {
        val a = JSONArray()
        s.cells.forEach { c -> a.put(JSONArray().put(c.lat).put(c.lon).also { r -> c.mm.forEach { r.put(it) } }) }
        val o = JSONObject().put("fetchedAt", s.fetchedAtMs).put("base", s.baseTimeMs).put("cells", a)
            .put("budgetDay", s.budgetDay).put("budgetUsed", s.budgetUsed)
        val tmp = java.io.File(file.parentFile, file.name + ".tmp")
        tmp.writeText(o.toString())
        if (!tmp.renameTo(file)) { file.delete(); tmp.renameTo(file) }
    }
}

/**
 * Previsión de lluvia a 3 h. [fetch] es bloqueante pero solo espera a la rejilla gruesa (0,5 grados);
 * después refina hasta 0,25 grados en un hilo de fondo (lotes de 150, ventana de [perMinute] localizaciones/min,
 * espera ante 429) y avisa por [onUpdate]. Caché en memoria + disco ([store]) con TTL; ante fallo devuelve la última válida.
 * Con [background] = false el refinado se hace dentro de [fetch] (tests).
 */
class PrecipForecastFeed(
    private val http: HttpGetter = OkHttpGetter(callTimeoutSeconds = 20),
    private val clock: () -> Long = System::currentTimeMillis,
    private val sleep: (Long) -> Unit = { Thread.sleep(it) },
    private val ttlMs: Long = 60 * 60_000L,
    private val plan: PrecipPlan = PrecipGrid.plan(),
    private val store: PrecipStore? = null,
    private val background: Boolean = true,
    private val dailyBudget: Int = PrecipGrid.DAILY_BUDGET,
    private val perMinute: Int = PrecipGrid.MAX_PER_MINUTE,
) {
    @Volatile var onUpdate: ((PrecipForecast) -> Unit)? = null

    private val lock = Any()
    private var cached: PrecipForecast? = null
    private var fetchedAt = 0L
    private var baseMs = 0L
    private var nodes = HashMap<Long, PrecipCell>()
    private var generation = 0
    private var restored = false
    private var budgetDay = 0L
    private var budgetUsed = 0
    private var refiner: Thread? = null
    private val window = ArrayDeque<Pair<Long, Int>>() // (instante, localizaciones) del último minuto

    private fun key(lat: Double, lon: Double) =
        (Math.round(lat / PrecipGrid.STEP) shl 32) xor (Math.round(lon / PrecipGrid.STEP) and 0xFFFFFFFFL)

    private fun has(p: Pair<Double, Double>) = key(p.first, p.second) in nodes

    fun fetch(force: Boolean = false): PrecipForecast? = synchronized(lock) {
        val now = clock()
        if (!restored) { restored = true; restore() }
        cached?.let { c ->
            if (!force && now - fetchedAt < ttlMs) { resumeRefine(); return@synchronized c }
        }
        try {
            val fresh = HashMap<Long, PrecipCell>()
            runBatches(plan.coarse, now, generation, fresh)
            nodes = fresh; baseMs = PrecipForecastParser.baseHour(now); fetchedAt = now; generation++
            cached = build(); persist()
        } catch (e: FeedException) {
            return@synchronized cached
        }
        resumeRefine()
        cached
    }

    private fun restore() {
        val s = store?.load() ?: return
        nodes = HashMap<Long, PrecipCell>().also { m -> s.cells.forEach { m[key(it.lat, it.lon)] = it } }
        baseMs = s.baseTimeMs; fetchedAt = s.fetchedAtMs; budgetDay = s.budgetDay; budgetUsed = s.budgetUsed
        if (nodes.isNotEmpty()) cached = build()
    }

    private fun resumeRefine() {
        if (plan.fine.all { b -> b.points.all(::has) }) return
        if (refiner?.isAlive == true) return
        val gen = generation
        if (!background) { refine(gen); return }
        refiner = Thread { refine(gen) }.apply { isDaemon = true; start() }
    }

    private fun refine(gen: Int) {
        try { runBatches(plan.fine, baseMs, gen, null) } catch (e: FeedException) { /* se conserva lo ya descargado */ }
    }

    /** Descarga [batches]; [into] = mapa local (fase gruesa, transaccional) o null para fusionar en [nodes] y publicar. */
    private fun runBatches(batches: List<PrecipBatch>, parseNow: Long, gen: Int, into: HashMap<Long, PrecipCell>?) {
        for (b in batches) {
            if (into == null) {
                val skip = synchronized(lock) { if (generation != gen) return; b.points.all(::has) }
                if (skip) continue
            }
            if (!canSpend(b.points.size)) {
                if (into != null) throw FeedException(FeedError.RateLimited) else return
            }
            waitForSlot(b.points.size)
            val raw = PrecipForecastParser.parse(download(b.url), parseNow)
            val cells = if (raw.size == b.points.size) raw.mapIndexed { i, c -> c.copy(lat = b.points[i].first, lon = b.points[i].second) } else raw
            if (into != null) { cells.forEach { into[key(it.lat, it.lon)] = it }; continue }
            synchronized(lock) {
                if (generation != gen) return
                cells.forEach { nodes[key(it.lat, it.lon)] = it }
                build().also { cached = it; onUpdate?.invoke(it) }
                persist()
            }
        }
    }

    private fun download(url: String): String {
        var waits = 0
        return withRetry(sleep = sleep) {
            while (true) {
                try { return@withRetry http.get(url) }
                catch (e: FeedException) {
                    // HttpGetter no expone Retry-After: se espera la ventana de 1 min de Open-Meteo, 2 veces como máximo
                    if (e.error is FeedError.RateLimited && waits < 2) { waits++; sleep(61_000L * waits) } else throw e
                }
            }
            @Suppress("UNREACHABLE_CODE") ""
        }
    }

    private fun canSpend(n: Int): Boolean = synchronized(lock) {
        val day = clock() / 86_400_000L
        if (day != budgetDay) { budgetDay = day; budgetUsed = 0 }
        if (budgetUsed + n > dailyBudget) false else { budgetUsed += n; true }
    }

    /** Ventana deslizante de 1 min: no supera [perMinute] localizaciones; espera a que expire la más antigua. */
    private fun waitForSlot(n: Int) {
        while (true) {
            val wait = synchronized(window) {
                val now = clock()
                while (window.isNotEmpty() && now - window.first().first >= 60_000L) window.removeFirst()
                if (window.sumOf { it.second } + n <= perMinute) { window.addLast(now to n); return }
                60_000L - (now - window.first().first)
            }
            sleep(wait.coerceAtLeast(1))
        }
    }

    private fun persist() {
        runCatching { store?.save(PrecipSnapshot(fetchedAt, baseMs, nodes.values.toList(), budgetDay, budgetUsed)) }
    }

    private fun odd(deg: Double) = Math.floorMod(Math.round(deg / PrecipGrid.STEP).toInt(), 2) == 1

    /** Solo gruesa -> paso 0,5; con nodos finos -> paso 0,25 rellenando los que faltan interpolando la gruesa. */
    private fun build(): PrecipForecast {
        val all = nodes.values.toList()
        if (all.none { odd(it.lat) || odd(it.lon) }) return PrecipForecast(baseMs, PrecipGrid.COARSE_STEP, all)
        return PrecipForecast(baseMs, PrecipGrid.STEP, all + interpolateMissing())
    }

    private fun interpolateMissing(): List<PrecipCell> {
        val s = PrecipGrid.STEP
        val ii = nodes.values.map { Math.round(it.lat / s).toInt() }
        val jj = nodes.values.map { Math.round(it.lon / s).toInt() }
        if (ii.isEmpty()) return emptyList()
        val out = ArrayList<PrecipCell>()
        for (i in ii.min()..ii.max()) for (j in jj.min()..jj.max()) {
            if (key(i * s, j * s) in nodes) continue
            val i0 = Math.floorDiv(i, 2) * 2; val j0 = Math.floorDiv(j, 2) * 2
            val corners = listOf(i0 to j0, i0 + 2 to j0, i0 to j0 + 2, i0 + 2 to j0 + 2)
                .mapNotNull { (a, b) -> nodes[key(a * s, b * s)] }
            if (corners.isEmpty()) continue
            out += PrecipCell(i * s, j * s, (0 until PrecipGrid.HOURS).map { h -> corners.sumOf { it.mm[h] } / corners.size })
        }
        return out
    }
}
