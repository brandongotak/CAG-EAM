package com.cag.emergencyactionmessenger.util

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.os.Looper
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

object LocationHelper {

    @SuppressLint("MissingPermission")
    fun locationFlow(context: Context): Flow<Location> = callbackFlow {
        val client = LocationServices.getFusedLocationProviderClient(context)
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 2000L)
            .setMinUpdateIntervalMillis(1000L)
            .build()
        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.lastLocation?.let { trySend(it) }
            }
        }
        client.requestLocationUpdates(request, callback, Looper.getMainLooper())
        awaitClose { client.removeLocationUpdates(callback) }
    }

    fun formatLocation(loc: Location, format: String): String = when (format) {
        "Deg/Min/Sec" -> "${toDms(loc.latitude, isLat = true)} ${toDms(loc.longitude, isLat = false)}"
        "MGRS"        -> toMGRS(loc.latitude, loc.longitude)
        else          -> "%.6f, %.6f".format(loc.latitude, loc.longitude)
    }

    fun formatMGRS(lat: Double, lon: Double): String = toMGRS(lat, lon)

    fun formatElevation(meters: Double): String =
        "%.0f ft  /  %.0f m MSL".format(meters * 3.28084, meters)

    /** Returns (formattedLine1, mgrs, elevation). Elevation is empty when unavailable. */
    fun formatAll(loc: Location, gpsFormat: String): Triple<String, String, String> = Triple(
        formatLocation(loc, gpsFormat),
        toMGRS(loc.latitude, loc.longitude),
        if (loc.hasAltitude()) formatElevation(loc.altitude) else ""
    )

    // ── MGRS conversion (WGS84, standard zones, non-polar) ──────────────────

    private const val A  = 6378137.0          // WGS84 semi-major axis
    private const val E2 = 0.00669437999014   // first eccentricity squared
    private const val K0 = 0.9996             // UTM scale factor

    private const val LAT_BANDS   = "CDEFGHJKLMNPQRSTUVWX"
    private val       COL_LETTERS = arrayOf("ABCDEFGH", "JKLMNPQR", "STUVWXYZ")
    private val       ROW_LETTERS = arrayOf("ABCDEFGHJKLMNPQRSTUV", "FGHJKLMNPQRSTUVABCDE")

    fun toMGRS(lat: Double, lon: Double): String {
        if (lat > 84.0 || lat < -80.0) return "Polar region"

        // UTM zone number (with Norway/Svalbard exceptions)
        var zone = ((lon + 180.0) / 6.0).toInt() + 1
        if (lat in 56.0..63.9 && lon in 3.0..11.9) zone = 32
        if (lat >= 72.0) zone = when {
            lon in  0.0..  8.9 -> 31;  lon in  9.0.. 20.9 -> 33
            lon in 21.0.. 32.9 -> 35;  lon in 33.0.. 41.9 -> 37
            else -> zone
        }

        val latR  = Math.toRadians(lat)
        val lonR  = Math.toRadians(lon)
        val lon0R = Math.toRadians((zone - 1) * 6 - 180 + 3.0)

        val sinLat = sin(latR);  val cosLat = cos(latR);  val tanLat = tan(latR)
        val N   = A / sqrt(1 - E2 * sinLat * sinLat)
        val T   = tanLat * tanLat
        val C   = (E2 / (1 - E2)) * cosLat * cosLat
        val Av  = cosLat * (lonR - lon0R)

        val e4 = E2 * E2;  val e6 = e4 * E2
        val M = A * (
            (1 - E2/4 - 3*e4/64 - 5*e6/256) * latR
            - (3*E2/8 + 3*e4/32 + 45*e6/1024) * sin(2*latR)
            + (15*e4/256 + 45*e6/1024) * sin(4*latR)
            - (35*e6/3072) * sin(6*latR)
        )

        val easting  = K0*N*(Av+(1-T+C)*Av*Av*Av/6+(5-18*T+T*T+72*C-58*E2/(1-E2))*Av*Av*Av*Av*Av/120)+500000.0
        val northing = (K0*(M+N*tanLat*(Av*Av/2+(5-T+9*C+4*C*C)*Av*Av*Av*Av/24+(61-58*T+T*T+600*C-330*E2/(1-E2))*Av*Av*Av*Av*Av*Av/720)))
            .let { if (lat < 0) it + 10_000_000.0 else it }

        val bandChar = LAT_BANDS[((lat + 80.0) / 8.0).toInt().coerceIn(0, 19)]
        val colStr   = COL_LETTERS[(zone - 1) % 3]
        val rowStr   = ROW_LETTERS[(zone - 1) % 2]
        val colChar  = colStr[((easting  / 100_000).toInt() - 1).coerceIn(0, colStr.length - 1)]
        val rowChar  = rowStr[((northing / 100_000).toInt() % 20).coerceIn(0, rowStr.length - 1)]
        val eSq      = (easting  % 100_000).toInt()
        val nSq      = (northing % 100_000).toInt()

        return "%d%c %c%c %05d %05d".format(zone, bandChar, colChar, rowChar, eSq, nSq)
    }

    // ────────────────────────────────────────────────────────────────────────

    private fun toDms(degrees: Double, isLat: Boolean): String {
        val a = abs(degrees)
        val d = a.toInt()
        val mFull = (a - d) * 60
        val m = mFull.toInt()
        val s = (mFull - m) * 60
        val dir = when {
            isLat && degrees >= 0 -> "N";  isLat -> "S"
            degrees >= 0 -> "E";           else  -> "W"
        }
        return "%d°%02d'%05.2f\"%s".format(d, m, s, dir)
    }
}
