package com.meteoalert.miapp.data

import org.json.JSONException
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * Avisos OFICIALES de AEMET publicados en MeteoAlarm, sin clave:
 *   GET https://feeds.meteoalarm.org/api/v1/warnings/feeds-spain   (JSON, ~1,7 MB, sin gzip)
 * Verificado con curl el 2026-12-16 (200 OK, 276 avisos, es-ES + en-GB). Cada aviso trae uno o varios `info` con
 * zonas AEMET (geocode EMMA_ID "ESnnn"), nivel (awareness_level 1..4) y tipo (awareness_type 1..12 (+13 otros)).
 */
object MeteoAlarm {
    const val URL = "https://feeds.meteoalarm.org/api/v1/warnings/feeds-spain"

    /**
     * Rangos de códigos EMMA_ID (AEMET) -> id de comunidad (Communities). Las zonas están numeradas por provincia
     * en orden alfabético y las zonas costeras (840..890) por comunidad. Derivado de las areaDesc del feed real.
     */
    private val ZONES: List<Triple<Int, Int, String>> = listOf(
        Triple(70, 98, "AND"), Triple(851, 858, "AND"),
        Triple(99, 107, "ARA"),
        Triple(108, 112, "AST"), Triple(843, 844, "AST"),
        Triple(113, 119, "BAL"), Triple(873, 878, "BAL"),
        Triple(120, 132, "CAN"), Triple(879, 889, "CAN"),
        Triple(133, 136, "CNT"), Triple(842, 842, "CNT"),
        Triple(137, 160, "CYL"),
        Triple(161, 177, "CLM"),
        Triple(178, 193, "CAT"), Triple(867, 870, "CAT"), Triple(890, 890, "CAT"),
        Triple(194, 201, "EXT"),
        Triple(202, 217, "GAL"), Triple(845, 850, "GAL"),
        Triple(218, 220, "MAD"),
        Triple(221, 225, "MUR"), Triple(859, 860, "MUR"),
        Triple(226, 229, "NAV"),
        Triple(230, 236, "PVA"), Triple(840, 841, "PVA"),
        Triple(237, 238, "RIO"),
        Triple(239, 249, "VAL"), Triple(861, 866, "VAL"),
        Triple(250, 250, "CEU"), Triple(871, 871, "CEU"),
        Triple(251, 251, "MEL"), Triple(872, 872, "MEL"),
    )

    /** "ES192" -> "CAT". null si no es una zona conocida. */
    fun communityOf(emma: String): String? {
        val n = emma.removePrefix("ES").toIntOrNull() ?: return null
        return ZONES.firstOrNull { n in it.first..it.second }?.third
    }

    /** "ES092" -> "AND/Málaga" (id de [Provinces]); null en comunidades de una sola provincia o zonas desconocidas. */
    fun provinceOf(emma: String): String? = emma.removePrefix("ES").toIntOrNull()?.let { PROVINCE_BY_CODE[it] }

    /** Código EMMA_ID -> provincia (zonas terrestres y «Costa - …»). Generado a partir del feed de AEMET. */
    private val PROVINCE_BY_CODE: Map<Int, String> by lazy {
        "70:AND/Almería,71:AND/Almería,72:AND/Almería,73:AND/Almería,74:AND/Cádiz,75:AND/Cádiz,76:AND/Cádiz,77:AND/Cádiz,78:AND/Córdoba,79:AND/Córdoba,80:AND/Córdoba,81:AND/Granada,82:AND/Granada,83:AND/Granada,84:AND/Granada,85:AND/Huelva,86:AND/Huelva,87:AND/Huelva,88:AND/Jaén,89:AND/Jaén,90:AND/Jaén,91:AND/Jaén,92:AND/Málaga,93:AND/Málaga,94:AND/Málaga,95:AND/Málaga,96:AND/Sevilla,97:AND/Sevilla,98:AND/Sevilla,99:ARA/Huesca,100:ARA/Huesca,101:ARA/Huesca,102:ARA/Teruel,103:ARA/Teruel,104:ARA/Teruel,105:ARA/Zaragoza,106:ARA/Zaragoza,107:ARA/Zaragoza,120:CAN/Las Palmas,121:CAN/Las Palmas,122:CAN/Las Palmas,123:CAN/Las Palmas,124:CAN/Las Palmas,125:CAN/Santa Cruz de Tenerife,126:CAN/Santa Cruz de Tenerife,127:CAN/Santa Cruz de Tenerife,128:CAN/Santa Cruz de Tenerife,129:CAN/Santa Cruz de Tenerife,130:CAN/Santa Cruz de Tenerife,131:CAN/Santa Cruz de Tenerife,132:CAN/Santa Cruz de Tenerife,137:CYL/Ávila,138:CYL/Ávila,139:CYL/Ávila,140:CYL/Burgos,141:CYL/Burgos,142:CYL/Burgos,143:CYL/Burgos,144:CYL/Burgos,145:CYL/León,146:CYL/León,147:CYL/León,148:CYL/Palencia,149:CYL/Palencia,150:CYL/Salamanca,151:CYL/Salamanca,152:CYL/Salamanca,153:CYL/Segovia,154:CYL/Segovia,155:CYL/Soria,156:CYL/Soria,157:CYL/Soria,158:CYL/Valladolid,159:CYL/Zamora,160:CYL/Zamora,161:CLM/Albacete,162:CLM/Albacete,163:CLM/Albacete,164:CLM/Ciudad Real,165:CLM/Ciudad Real,166:CLM/Ciudad Real,167:CLM/Ciudad Real,168:CLM/Cuenca,169:CLM/Cuenca,170:CLM/Cuenca,171:CLM/Guadalajara,172:CLM/Guadalajara,173:CLM/Guadalajara,174:CLM/Toledo,175:CLM/Toledo,176:CLM/Toledo,177:CLM/Toledo,178:CAT/Barcelona,179:CAT/Barcelona,180:CAT/Barcelona,181:CAT/Barcelona,182:CAT/Girona,183:CAT/Girona,184:CAT/Girona,185:CAT/Girona,186:CAT/Lleida,187:CAT/Lleida,188:CAT/Lleida,189:CAT/Tarragona,190:CAT/Tarragona,191:CAT/Tarragona,192:CAT/Tarragona,193:CAT/Tarragona,194:EXT/Badajoz,195:EXT/Badajoz,196:EXT/Badajoz,197:EXT/Badajoz,198:EXT/Cáceres,199:EXT/Cáceres,200:EXT/Cáceres,201:EXT/Cáceres,202:GAL/A Coruña,203:GAL/A Coruña,204:GAL/A Coruña,205:GAL/A Coruña,206:GAL/Lugo,207:GAL/Lugo,208:GAL/Lugo,209:GAL/Lugo,210:GAL/Ourense,211:GAL/Ourense,212:GAL/Ourense,213:GAL/Ourense,214:GAL/Ourense,215:GAL/Pontevedra,216:GAL/Pontevedra,217:GAL/Pontevedra,230:PVA/Bizkaia,231:PVA/Álava,232:PVA/Álava,233:PVA/Gipuzkoa,234:PVA/Gipuzkoa,235:PVA/Bizkaia,236:PVA/Bizkaia,239:VAL/Alicante,240:VAL/Alicante,241:VAL/Alicante,242:VAL/Castellón,243:VAL/Castellón,244:VAL/Castellón,245:VAL/Castellón,246:VAL/Valencia,247:VAL/Valencia,248:VAL/Valencia,249:VAL/Valencia,840:PVA/Gipuzkoa,841:PVA/Bizkaia,845:GAL/Lugo,846:GAL/A Coruña,847:GAL/A Coruña,848:GAL/A Coruña,849:GAL/Pontevedra,850:GAL/Pontevedra,851:AND/Huelva,852:AND/Cádiz,853:AND/Cádiz,854:AND/Málaga,855:AND/Málaga,856:AND/Granada,857:AND/Almería,858:AND/Almería,861:VAL/Alicante,862:VAL/Alicante,863:VAL/Valencia,864:VAL/Valencia,865:VAL/Castellón,866:VAL/Castellón,867:CAT/Tarragona,868:CAT/Tarragona,869:CAT/Barcelona,870:CAT/Girona,879:CAN/Santa Cruz de Tenerife,880:CAN/Santa Cruz de Tenerife,881:CAN/Santa Cruz de Tenerife,882:CAN/Santa Cruz de Tenerife,883:CAN/Santa Cruz de Tenerife,884:CAN/Santa Cruz de Tenerife,885:CAN/Santa Cruz de Tenerife,886:CAN/Las Palmas,887:CAN/Las Palmas,888:CAN/Las Palmas,889:CAN/Las Palmas,890:CAT/Girona".split(',').associate { e -> e.substringBefore(':').toInt() to e.substringAfter(':') }
    }

    fun typeOf(awarenessType: Int): AlertType? = when (awarenessType) {
        1 -> AlertType.WIND
        2 -> AlertType.SNOW_COLD
        3 -> AlertType.STORM
        4 -> AlertType.FOG
        5 -> AlertType.HEAT
        6 -> AlertType.SNOW_COLD
        7 -> AlertType.WAVES
        8 -> AlertType.FIRE
        9 -> AlertType.AVALANCHE
        10, 12 -> AlertType.RAIN // lluvia, lluvia-inundación
        11 -> AlertType.FLOOD
        else -> if (awarenessType >= 13) AlertType.OTHER else null // 13+ (otros): aviso genérico, nunca se pierde
    }

    fun severityOf(level: Int): Severity? = when (level) {
        2 -> Severity.YELLOW
        3 -> Severity.ORANGE
        4 -> Severity.RED
        else -> null // 1 = verde (sin aviso)
    }
}

/** Un `info` oficial ya filtrado (vigente, nivel >= amarillo, tipo conocido). */
data class OfficialWarning(
    val identifier: String,
    val type: AlertType,
    val severity: Severity,
    val onsetMs: Long,
    val expiresMs: Long,
    val communities: Set<String>,
    val zones: List<String>,
    val description: String,
    /** Pares (EMMA_ID, areaDesc) de las zonas reconocidas; permite avisar por zona costera. */
    val areas: List<Pair<String, String>> = emptyList(),
)

object MeteoAlarmParser {
    private val OFFSET = "yyyy-MM-dd'T'HH:mm:ssXXX"

    /** Fecha ISO con offset ("...-00:00", "...+01:00") a epoch ms; null si no parsea. */
    fun parseTime(s: String): Long? = try {
        SimpleDateFormat(OFFSET, Locale.ROOT).parse(s)?.time
    } catch (e: Exception) {
        null
    }

    /**
     * Avisos vigentes en [nowMs]. Descarta: status != Actual, msgType Cancel, caducados, nivel verde, tipos no
     * soportados y avisos sustituidos por otro (campo `references` de un Update).
     */
    fun parse(body: String, nowMs: Long): List<OfficialWarning> {
        val warnings = try {
            JSONObject(body).getJSONArray("warnings")
        } catch (e: JSONException) {
            throw FeedException(FeedError.Parse(e.message ?: "json"), e)
        }
        val superseded = HashSet<String>()
        for (i in 0 until warnings.length()) {
            val a = warnings.optJSONObject(i)?.optJSONObject("alert") ?: continue
            // references: "sender,identifier,sent sender,identifier,sent ..."
            a.optString("references").split(' ').filter { it.isNotBlank() }
                .mapNotNull { it.split(',').getOrNull(1) }.forEach { superseded += it }
        }
        val out = mutableListOf<OfficialWarning>()
        for (i in 0 until warnings.length()) {
            val a = warnings.optJSONObject(i)?.optJSONObject("alert") ?: continue
            val id = a.optString("identifier")
            if (a.optString("status") != "Actual" || a.optString("msgType") == "Cancel" || id in superseded) continue
            val infos = a.optJSONArray("info") ?: continue
            // un solo idioma: es-ES si existe, si no el primero
            val chosen = (0 until infos.length()).mapNotNull { infos.optJSONObject(it) }
            val info = chosen.firstOrNull { it.optString("language").startsWith("es") } ?: chosen.firstOrNull() ?: continue
            val params = HashMap<String, String>()
            info.optJSONArray("parameter")?.let { p ->
                for (k in 0 until p.length()) p.optJSONObject(k)?.let { params[it.optString("valueName")] = it.optString("value") }
            }
            // "2; yellow; Moderate" / "1; Wind"
            val level = params["awareness_level"]?.substringBefore(';')?.trim()?.toIntOrNull() ?: continue
            val type = params["awareness_type"]?.substringBefore(';')?.trim()?.toIntOrNull()?.let(MeteoAlarm::typeOf) ?: continue
            val sev = MeteoAlarm.severityOf(level) ?: continue
            val expires = parseTime(info.optString("expires")) ?: continue
            if (expires <= nowMs) continue
            val onset = parseTime(info.optString("onset")) ?: parseTime(info.optString("effective")) ?: continue
            val comms = HashSet<String>()
            val zones = mutableListOf<String>()
            val areaPairs = mutableListOf<Pair<String, String>>()
            info.optJSONArray("area")?.let { areas ->
                for (k in 0 until areas.length()) {
                    val ar = areas.optJSONObject(k) ?: continue
                    val gc = ar.optJSONArray("geocode")
                    var matched = false
                    if (gc != null) for (g in 0 until gc.length()) {
                        val code = gc.optJSONObject(g)?.optString("value").orEmpty()
                        MeteoAlarm.communityOf(code)?.let { comms += it; matched = true; areaPairs += code to ar.optString("areaDesc") }
                    }
                    if (matched) zones += ar.optString("areaDesc")
                }
            }
            if (comms.isEmpty()) continue
            out += OfficialWarning(id, type, sev, onset, expires, comms, zones, info.optString("description"), areaPairs)
        }
        return out
    }
}

/** Fuente oficial: AEMET vía MeteoAlarm. Solo avisos >= amarillo y vigentes. */
class MeteoAlarmFeed(
    private val http: HttpGetter = OkHttpGetter(callTimeoutSeconds = 40),
    private val clock: () -> Long = System::currentTimeMillis,
    private val sleep: (Long) -> Unit = { Thread.sleep(it) },
    private val url: String = MeteoAlarm.URL,
) : AlertsFeed {
    @Volatile override var lastProvinces: Map<String, List<WeatherAlert>> = emptyMap()
        private set

    override fun fetchAlerts(communities: List<Community>): Map<String, List<WeatherAlert>> {
        val now = clock()
        val warnings = MeteoAlarmParser.parse(withRetry(sleep = sleep) { http.get(url) }, now)
        lastProvinces = provinceAlerts(warnings)
        return communities.associate { c -> c.id to toAlerts(c, warnings.filter { c.id in it.communities }) }
    }

    /** Avisos oficiales por PROVINCIA: cada aviso cuenta en las provincias cuyas zonas AEMET afecta (sin oleaje, que es de costa). */
    fun provinceAlerts(ws: List<OfficialWarning>): Map<String, List<WeatherAlert>> {
        val byProv = HashMap<String, MutableList<Pair<OfficialWarning, List<String>>>>()
        for (w in ws) {
            if (w.type == AlertType.WAVES) continue
            w.areas.groupBy({ MeteoAlarm.provinceOf(it.first) }, { it.second }).forEach { (p, z) ->
                if (p != null) byProv.getOrPut(p) { mutableListOf() }.add(w to z)
            }
        }
        return byProv.mapValues { (id, l) ->
            val c = Communities.byId(id.substringBefore('/')) ?: return@mapValues emptyList()
            val tz = zoneId(c)
            l.groupBy { it.first.type }.map { (type, ents) ->
                val top = ents.maxOf { it.first.severity.ordinal }
                val sel = ents.filter { it.first.severity.ordinal == top }
                make(c, tz, type, sel.map { it.first }, sel.flatMap { it.second }.distinct().sorted(), null)
            }.sortedByDescending { it.severity.ordinal }
        }.filterValues { it.isNotEmpty() }
    }

    private fun zoneId(c: Community) = if (c.id == "CAN") "Atlantic/Canary" else "Europe/Madrid"

    private fun local(ms: Long, tz: String): String =
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.ROOT).apply { timeZone = TimeZone.getTimeZone(tz) }.format(ms)

    private fun toAlerts(c: Community, ws: List<OfficialWarning>): List<WeatherAlert> {
        val tz = zoneId(c)
        val waves = ws.filter { it.type == AlertType.WAVES }
        // Oleaje/costero: UNA alerta por zona costera oficial, colocada en su punto de MAR (el feed no trae geometría).
        val perZone = waves.flatMap { w -> w.areas.filter { MeteoAlarm.communityOf(it.first) == c.id }.map { it to w } }
            .groupBy({ it.first.first }, { it.first.second to it.second })
            .map { (code, entries) ->
                val list = entries.map { it.second }
                val top = list.maxOf { it.severity.ordinal }
                val sz = SeaZones.byEmma(code)
                val name = sz?.name ?: entries.first().first.removePrefix("Costa - ")
                val pt = sz?.point ?: SeaZones.fallback(c.id)
                make(c, tz, AlertType.WAVES, list.filter { it.severity.ordinal == top }, listOf(name), pt)
            }
        val noArea = waves.filter { w -> w.areas.none { MeteoAlarm.communityOf(it.first) == c.id } }
        return (ws.filter { it.type != AlertType.WAVES } + noArea).groupBy { it.type }.map { (type, list) ->
            val top = list.maxOf { it.severity.ordinal }
            val sel = list.filter { it.severity.ordinal == top }
            make(c, tz, type, sel, sel.flatMap { it.zones }.distinct().sorted(), if (type == AlertType.WAVES) SeaZones.fallback(c.id) else null)
        }.plus(perZone).sortedByDescending { it.severity.ordinal }
    }

    private fun make(c: Community, tz: String, type: AlertType, sel: List<OfficialWarning>, zones: List<String>, pt: Pair<Double, Double>?): WeatherAlert {
        run {
            val sev = sel.first().severity
            val start = local(sel.minOf { it.onsetMs }, tz)
            val end = local(sel.maxOf { it.expiresMs }, tz)
            val color = when (sev) { Severity.YELLOW -> "amarillo"; Severity.ORANGE -> "naranja"; Severity.RED -> "rojo" }
            val where = when (zones.size) {
                0 -> ""
                1 -> " en ${zones[0]}"
                2 -> " en ${zones[0]} y ${zones[1]}"
                else -> " en ${zones[0]}, ${zones[1]} y ${zones.size - 2} ${if (zones.size == 3) "zona más" else "zonas más"}"
            }
            val summary = "${AlertText.title(type)}: aviso $color de AEMET$where, ${AlertText.range(start, end)}"
                .trimEnd(' ', ',')
            val detail = sel.map { it.description }.firstOrNull { it.isNotBlank() } ?: "Aviso $color de AEMET"
            val road = if (type == AlertType.SNOW_COLD) {
                AlertText.roadNote(start, end, snow = true, ice = true).replace("Es una estimación de la zona con modelo meteorológico, no el estado real de cada vía. ", "Aviso oficial de zona, no el estado de cada vía. ")
            } else null
            return WeatherAlert(type, sev, detail, start, start, end, AlertSource.OFFICIAL, summary, zones, road, pt?.first, pt?.second)
        }
    }
}
