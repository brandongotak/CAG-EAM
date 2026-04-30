package com.cag.emergencyactionmessenger.ui.screens

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.cag.emergencyactionmessenger.ui.AppViewModel
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker

@Composable
fun MapScreen(viewModel: AppViewModel) {
    val locations by viewModel.receivedWithLocation.collectAsState()
    val context = LocalContext.current

    val defaultCenter = GeoPoint(39.5, -98.35)
    val startPoint = remember(locations) {
        locations.firstOrNull()?.let { GeoPoint(it.latitude!!, it.longitude!!) } ?: defaultCenter
    }
    val startZoom = if (locations.isEmpty()) 4.0 else 10.0

    val mapViewRef = remember { mutableListOf<MapView>() }

    DisposableEffect(Unit) {
        mapViewRef.firstOrNull()?.onResume()
        onDispose {
            mapViewRef.firstOrNull()?.onPause()
            mapViewRef.firstOrNull()?.onDetach()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = { ctx ->
                // Config must be set before MapView is instantiated
                Configuration.getInstance().apply {
                    load(ctx, ctx.getSharedPreferences("osmdroid", Context.MODE_PRIVATE))
                    userAgentValue = ctx.packageName
                }
                MapView(ctx).also { mapView ->
                    mapViewRef.clear()
                    mapViewRef.add(mapView)
                    mapView.setTileSource(TileSourceFactory.MAPNIK)
                    mapView.setMultiTouchControls(true)
                    mapView.controller.setZoom(startZoom)
                    mapView.controller.setCenter(startPoint)
                    mapView.onResume() // required for tile loading to start
                }
            },
            update = { mapView ->
                mapView.overlays.clear()
                locations.forEach { msg ->
                    Marker(mapView).apply {
                        position = GeoPoint(msg.latitude!!, msg.longitude!!)
                        title = msg.senderName ?: msg.senderNumber
                        snippet = "EAM #${msg.eamNumber ?: "?"}"
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                        mapView.overlays.add(this)
                    }
                }
                mapView.invalidate()
            },
            modifier = Modifier.fillMaxSize()
        )

        // Close button — statusBarsPadding keeps it below the system status bar
        TextButton(
            onClick = { viewModel.closeMap() },
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(8.dp)
                .background(
                    MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                    RoundedCornerShape(8.dp)
                )
        ) {
            Text("✕  Close Map")
        }

        if (locations.isEmpty()) {
            Card(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(16.dp)
            ) {
                Text(
                    "No EAM locations yet.\n" +
                    "Markers appear when received EAMs contain decimal GPS in Line 1.",
                    modifier = Modifier.padding(12.dp),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}
