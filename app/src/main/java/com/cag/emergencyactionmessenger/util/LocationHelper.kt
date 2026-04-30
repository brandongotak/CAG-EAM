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
        else -> "%.6f, %.6f".format(loc.latitude, loc.longitude)
    }

    private fun toDms(degrees: Double, isLat: Boolean): String {
        val a = abs(degrees)
        val d = a.toInt()
        val mFull = (a - d) * 60
        val m = mFull.toInt()
        val s = (mFull - m) * 60
        val dir = when {
            isLat && degrees >= 0 -> "N"
            isLat -> "S"
            degrees >= 0 -> "E"
            else -> "W"
        }
        return "%d°%02d'%05.2f\"%s".format(d, m, s, dir)
    }
}
