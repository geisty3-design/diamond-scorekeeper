package com.chadgeist.diamondscorekeeper.network

import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.roundToInt

data class BallparkWeatherSnapshot(
    val tempF: Int,
    val condition: String,
    val windMph: Int,
    val windDirLabel: String,
    val windAngleDeg: Float,
    val summaryStamp: String,
)

/**
 * Zero-Key Live Ballpark Weather & Outfield Wind Vector Client (Open-Meteo).
 * Stamps official MLB-style first-pitch conditions ("72°F • Clear • Wind 11 mph Out to RF")
 * onto games and drives the live outfield Wind Vector arrow on the field diamond.
 */
object BallparkWeatherClient {

    // Default Central Pennsylvania ballpark coordinates when location is a generic field number
    private const val DEFAULT_PA_LAT = 40.2732
    private const val DEFAULT_PA_LON = -76.8867

    fun fetchCurrentBallparkWeather(locationQuery: String): Result<BallparkWeatherSnapshot> = runCatching {
        val (lat, lon) = resolveCoordinates(locationQuery)
        val url = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
            "&current=temperature_2m,weather_code,wind_speed_10m,wind_direction_10m" +
            "&temperature_unit=fahrenheit&wind_speed_unit=mph"
        val json = getJson(url)
        val cur = json.getJSONObject("current")
        val tempF = cur.optDouble("temperature_2m", 72.0).roundToInt()
        val code = cur.optInt("weather_code", 0)
        val windMph = cur.optDouble("wind_speed_10m", 6.0).roundToInt()
        val metDeg = cur.optDouble("wind_direction_10m", 225.0).toFloat()

        val condition = weatherCodeToLabel(code)
        // Standard ballpark orientation faces ENE (~67°); map meteorological "from" degrees to diamond vector!
        val blowingToDeg = (metDeg + 180f) % 360f
        val relFieldAngle = ((blowingToDeg - 67f + 540f) % 360f) - 180f // 0 = Out to CF, +45 = Out to RF, -45 = Out to LF
        val windLabel = when {
            windMph <= 2 -> "Calm"
            relFieldAngle in -25f..25f -> "Out to CF"
            relFieldAngle in 25f..75f -> "Out to RF"
            relFieldAngle in -75f..-25f -> "Out to LF"
            relFieldAngle in 75f..115f -> "L to R"
            relFieldAngle in -115f..-75f -> "R to L"
            else -> "In from OF"
        }
        val summary = "$tempF°F • $condition"
        BallparkWeatherSnapshot(
            tempF = tempF,
            condition = condition,
            windMph = windMph,
            windDirLabel = windLabel,
            windAngleDeg = relFieldAngle,
            summaryStamp = summary,
        )
    }

    private fun resolveCoordinates(query: String): Pair<Double, Double> {
        val clean = query.trim()
        if (clean.isBlank() || clean.lowercase().startsWith("field")) {
            return DEFAULT_PA_LAT to DEFAULT_PA_LON
        }
        return runCatching {
            val enc = URLEncoder.encode(clean, "UTF-8")
            val geo = getJson("https://geocoding-api.open-meteo.com/v1/search?name=$enc&count=1&language=en&format=json")
            val first = geo.optJSONArray("results")?.optJSONObject(0)
            if (first != null) {
                first.getDouble("latitude") to first.getDouble("longitude")
            } else {
                DEFAULT_PA_LAT to DEFAULT_PA_LON
            }
        }.getOrDefault(DEFAULT_PA_LAT to DEFAULT_PA_LON)
    }

    private fun weatherCodeToLabel(code: Int): String = when (code) {
        0 -> "Clear"
        1, 2 -> "Partly Cloudy"
        3 -> "Overcast"
        in 45..48 -> "Haze"
        in 51..67 -> "Light Rain"
        in 71..77 -> "Snow"
        in 80..82 -> "Showers"
        in 95..99 -> "Thunderstorm"
        else -> "Fair"
    }

    private fun getJson(urlStr: String): JSONObject {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 6_000
            readTimeout = 6_000
            setRequestProperty("Accept", "application/json")
        }
        try {
            val txt = BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
            return JSONObject(txt)
        } finally {
            conn.disconnect()
        }
    }
}
