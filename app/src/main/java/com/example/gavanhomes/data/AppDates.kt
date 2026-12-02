package com.example.gavanhomes.data

import android.content.Context
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The date and time style chosen on the website (App Settings → Date style). It comes with GET /app-info, is remembered for the next start,
 * and every date the app draws uses it — so the app and the website agree.
 */
object AppDates {
    private const val PREFS = "app_dates"
    private const val DEFAULT_DATE = "dd MMM yyyy"
    private const val DEFAULT_TIME = "h:mm a"

    @Volatile var datePattern: String = DEFAULT_DATE
    @Volatile var timePattern: String = DEFAULT_TIME

    /** Loads what was remembered. Call once at start. */
    fun init(context: Context) {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        datePattern = p.getString("date", null) ?: DEFAULT_DATE
        timePattern = p.getString("time", null) ?: DEFAULT_TIME
    }

    /** Asks the server for the current style in the background and remembers it; offline keeps the last one. */
    fun refresh(context: Context) {
        val app = context.applicationContext
        Thread {
            runCatching {
                val conn = URL(ApiConfig.BASE_URL.trimEnd('/') + ApiConfig.PREFIX + "/app-info").openConnection() as HttpURLConnection
                conn.connectTimeout = 8000; conn.readTimeout = 8000
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                update(app, JSONObject(body).getJSONObject("data"))
            }
        }.start()
    }

    /** Takes the "dates" block of an app-info answer. */
    fun update(context: Context, info: JSONObject) {
        val d = info.optJSONObject("dates") ?: return
        val date = d.optString("date").takeIf { valid(it) } ?: return
        val time = d.optString("time").takeIf { valid(it) } ?: DEFAULT_TIME
        datePattern = date; timePattern = time
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("date", date).putString("time", time).apply()
    }

    private fun valid(p: String) = p.isNotBlank() && runCatching { DateTimeFormatter.ofPattern(p, Locale.ENGLISH) }.isSuccess

    /** 04 Dec 2026 (or the chosen style). */
    fun date(): DateTimeFormatter = DateTimeFormatter.ofPattern(datePattern, Locale.ENGLISH)

    /** The same without the year: 04 Dec, 04/12 … */
    fun short(): DateTimeFormatter {
        val p = datePattern.replace(Regex("[ ,/.-]*y+[ ,/.-]*"), " ").trim().trim(',', '/', '-', '.', ' ')
        return runCatching { DateTimeFormatter.ofPattern(p.ifBlank { "dd MMM" }, Locale.ENGLISH) }.getOrElse { DateTimeFormatter.ofPattern("dd MMM", Locale.ENGLISH) }
    }

    fun time(): DateTimeFormatter = DateTimeFormatter.ofPattern(timePattern, Locale.ENGLISH)

    fun dateTime(): DateTimeFormatter = DateTimeFormatter.ofPattern("$datePattern, $timePattern", Locale.ENGLISH)

    fun shortDateTime(): DateTimeFormatter = DateTimeFormatter.ofPattern("${short().toString().let { _ -> shortPattern() }}, $timePattern", Locale.ENGLISH)

    private fun shortPattern(): String = datePattern.replace(Regex("[ ,/.-]*y+[ ,/.-]*"), " ").trim().trim(',', '/', '-', '.', ' ').ifBlank { "dd MMM" }
}
