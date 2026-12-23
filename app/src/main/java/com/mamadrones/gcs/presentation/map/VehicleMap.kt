package com.mamadrones.gcs.presentation.map

import android.graphics.Color as AndroidColor
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.core.graphics.createBitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.mamadrones.gcs.domain.model.GeoTrackPoint
import com.mamadrones.gcs.domain.model.DraftWaypoint
import com.mamadrones.gcs.domain.model.CoverageMapLine
import com.mamadrones.gcs.domain.model.CoverageMapPoint
import com.mamadrones.gcs.domain.model.VehicleState
import com.mamadrones.gcs.domain.model.HomePositionEvidence
import com.mamadrones.gcs.domain.model.MapPositionEvidence
import com.mamadrones.gcs.domain.model.MapPositionStatus
import kotlinx.coroutines.delay
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.gestures.MoveGestureDetector
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.expressions.Expression.get
import org.maplibre.android.style.layers.PropertyFactory.textField
import org.maplibre.android.style.layers.PropertyFactory.textColor
import org.maplibre.android.style.layers.PropertyFactory.textSize
import org.maplibre.android.style.layers.PropertyFactory.textFont
import org.maplibre.android.style.layers.PropertyFactory.textAllowOverlap
import org.maplibre.android.style.layers.PropertyFactory.textIgnorePlacement
import org.maplibre.android.style.layers.PropertyFactory.iconImage
import org.maplibre.android.style.layers.PropertyFactory.iconSize
import org.maplibre.android.style.layers.PropertyFactory.iconAllowOverlap
import org.maplibre.android.style.layers.PropertyFactory.iconIgnorePlacement
import org.maplibre.android.style.layers.PropertyFactory.circleColor
import org.maplibre.android.style.layers.PropertyFactory.circleRadius
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeColor
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeWidth
import org.maplibre.android.style.layers.PropertyFactory.lineColor
import org.maplibre.android.style.layers.PropertyFactory.lineOpacity
import org.maplibre.android.style.layers.PropertyFactory.lineWidth
import org.maplibre.android.style.layers.PropertyFactory.fillColor
import org.maplibre.android.style.layers.PropertyFactory.fillOpacity
import org.maplibre.android.style.layers.PropertyFactory.fillOutlineColor
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.MultiPoint
import org.maplibre.geojson.Point
import org.maplibre.geojson.Polygon
import kotlin.math.cos
import kotlin.math.sin

private const val VEHICLE_SOURCE_ID = "mama-vehicle-source"
private const val REPORTED_ZENOH_SOURCE_ID = "mama-reported-zenoh-source"
private const val TRACK_SOURCE_ID = "mama-track-source"
private const val HEADING_SOURCE_ID = "mama-heading-source"
private const val HOME_SOURCE_ID = "mama-home-source"
private const val DRAFT_POINTS_SOURCE_ID = "mama-draft-points"
private const val DRAFT_LABELS_SOURCE_ID = "mama-draft-labels-source"
private const val DRAFT_LINE_SOURCE_ID = "mama-draft-line"
private const val DRAFT_FENCE_SOURCE_ID = "mama-draft-fence"
private const val COVERAGE_SOURCE_ID = "mama-coverage-preview"
private const val COVERAGE_GAPS_SOURCE_ID = "mama-coverage-gap-samples"
private const val OFFLINE_PACK_BOUNDS_SOURCE_ID = "mama-offline-pack-bounds"
private const val OFFLINE_PACK_BOUNDS_LAYER_ID = "mama-offline-pack-bounds-line"

private const val VEHICLE_LAYER_ID = "mama-vehicle-layer"
private const val REPORTED_ZENOH_LAYER_ID = "mama-reported-zenoh-layer"
private const val TRACK_LAYER_ID = "mama-track-layer"
private const val HEADING_LAYER_ID = "mama-heading-layer"

private const val DEFAULT_MAP_ZOOM = 17.0
private const val CAMERA_ANIMATION_MILLIS = 350
private const val HEADING_LINE_LENGTH_METERS = 10.0

/**
 * Native MapLibre map hosted by Compose. The supplied state must already be projected through the
 * presentation freshness policy so stale/disconnected coordinates are not displayed as live.
 */
@Composable
fun VehicleMap(
    state: VehicleState,
    modifier: Modifier = Modifier,
    draftWaypoints: List<DraftWaypoint> = emptyList(),
    draftFence: List<DraftWaypoint> = emptyList(),
    planningMode: Boolean = false,
    onWaypointRequested: ((Double, Double) -> Unit)? = null,
    onWaypointSelected: ((String) -> Unit)? = null,
    styleUrl: String? = MapStyleConfig.styleUrlOrNull(LocalBasemapStyle.current),
    coverageLines: List<CoverageMapLine> = emptyList(),
    compactPlanningControls: Boolean = false,
    coverageGapSamples: List<CoverageMapPoint>? = null,
    focusSavedPackId: Long? = null,
    initialFitDraft: Boolean = false,
    readOnlyPlan: Boolean = false,
    hideUnavailablePlanningControls: Boolean = false,
    reportedZenohPosition: ReportedZenohPosition? = null,
) {
    if (focusSavedPackId == null && LocalBasemapStyle.current.isGoogle) {
        GoogleVehicleMap(state, modifier, draftWaypoints, draftFence, planningMode,
            onWaypointRequested, onWaypointSelected, coverageLines, compactPlanningControls,
            coverageGapSamples, LocalBasemapStyle.current, initialFitDraft, readOnlyPlan,
            reportedZenohPosition)
        return
    }
    val mapView = rememberMapViewWithLifecycle()
    val collapseForLargeText = planningMode && LocalDensity.current.fontScale >= 1.8f
    var controlsExpanded by remember(compactPlanningControls, collapseForLargeText) {
        mutableStateOf(!compactPlanningControls && !collapseForLargeText)
    }
    var controlsWidthPx by remember { mutableIntStateOf(0) }
    val clockTick by produceState(android.os.SystemClock.elapsedRealtime()) {
        while (true) { delay(1_000); value = android.os.SystemClock.elapsedRealtime() }
    }
    // New telemetry may arrive between ticks; never compare it with an older cached clock.
    val now = remember(clockTick, state) { System.currentTimeMillis() }
    val reportedHome = HomePositionEvidence.visibleOnMap(state, now)

    var map by remember(mapView) { mutableStateOf<MapLibreMap?>(null) }
    var style by remember(mapView) { mutableStateOf<Style?>(null) }
    var mapSize by remember(mapView) { mutableStateOf(IntSize.Zero) }
    val savedFieldMaps by OfflineFieldMaps.state.collectAsState()
    val completedPackRects = if (savedFieldMaps.loading) emptyList()
        else completePackBoundaryRects(savedFieldMaps.packs)
    val focusedPackBounds = focusSavedPackId?.let { selectedCompletePackBounds(savedFieldMaps.packs, it) }
    LaunchedEffect(styleUrl) {
        if (styleUrl == MapStyleConfig.OFFLINE_FIELD_STYLE_URL) {
            OfflineFieldMaps.refresh(mapView.context)
        }
    }
    var cameraInitialized by remember(mapView) { mutableStateOf(false) }
    var initialDraftFitted by remember(mapView) { mutableStateOf(false) }
    var cameraRevision by remember(mapView) { mutableIntStateOf(0) }
    var followVehicle by remember(mapView) { mutableStateOf(!planningMode) }
    var loadFailed by remember(mapView) { mutableStateOf(false) }
    var loadAttempt by remember(mapView) { mutableIntStateOf(0) }
    val currentWaypointRequest by rememberUpdatedState(onWaypointRequested)
    val currentWaypointSelection by rememberUpdatedState(onWaypointSelected)
    val currentDraftWaypoints by rememberUpdatedState(draftWaypoints)
    val currentPlanningMode by rememberUpdatedState(planningMode)
    val longClickListener = remember(mapView) {
        MapLibreMap.OnMapLongClickListener { point ->
            val callback = currentWaypointRequest
            if (callback != null && style != null) {
                // Map gestures can report a wrapped longitude after panning across the date line.
                val longitude = ((point.longitude + 180.0) % 360.0 + 360.0) % 360.0 - 180.0
                callback(point.latitude, longitude)
                true
            } else false
        }
    }

    val waypointClickListener = remember(mapView) {
        MapLibreMap.OnMapClickListener { point ->
            val callback = currentWaypointSelection
            val loadedMap = map
            if (callback == null || loadedMap == null || style == null || loadFailed ||
                !currentPlanningMode || currentDraftWaypoints.isEmpty()) {
                false
            } else {
                val tap = loadedMap.projection.toScreenLocation(point)
                val density = mapView.resources.displayMetrics.density
                val candidates = currentDraftWaypoints.map { waypoint ->
                    val screen = loadedMap.projection.toScreenLocation(LatLng(waypoint.latitude, waypoint.longitude))
                    WaypointScreenPosition(waypoint.id, screen.x, screen.y)
                }
                val selectedId = hitTestDraftWaypoint(tap.x, tap.y, candidates, 36f * density)
                if (selectedId == null) false else {
                    callback(selectedId)
                    true
                }
            }
        }
    }

    val moveListener = remember(mapView) {
        object : MapLibreMap.OnMoveListener {
            override fun onMoveBegin(detector: MoveGestureDetector) {
                followVehicle = false
            }

            override fun onMove(detector: MoveGestureDetector) = Unit

            override fun onMoveEnd(detector: MoveGestureDetector) = Unit
        }
    }
    val cameraIdleListener = remember(mapView) {
        MapLibreMap.OnCameraIdleListener { cameraRevision++ }
    }

    DisposableEffect(mapView, styleUrl, moveListener, cameraIdleListener, longClickListener, waypointClickListener, loadAttempt, planningMode) {
        var disposed = false
        var attachedMap: MapLibreMap? = null
        loadFailed = false
        // Never display the raw SDK error: it may contain a style URL and client key.
        val failureListener = MapView.OnDidFailLoadingMapListener {
            if (!disposed) {
                loadFailed = true
                // A failed style must not leave controls or telemetry updates using an old style.
                style = null
            }
        }
        mapView.addOnDidFailLoadingMapListener(failureListener)

        if (styleUrl != null) {
            mapView.getMapAsync { loadedMap ->
                if (disposed) return@getMapAsync

                attachedMap = loadedMap
                map = loadedMap
                loadedMap.uiSettings.apply {
                    isAttributionEnabled = true
                    isLogoEnabled = true
                    isCompassEnabled = true
                    isZoomGesturesEnabled = true
                    isScrollGesturesEnabled = true
                    isRotateGesturesEnabled = true
                    isTiltGesturesEnabled = true
                }
                loadedMap.addOnMoveListener(moveListener)
                loadedMap.addOnCameraIdleListener(cameraIdleListener)
                loadedMap.addOnMapLongClickListener(longClickListener)
                loadedMap.addOnMapClickListener(waypointClickListener)
                loadedMap.setStyle(styleUrl) { loadedStyle ->
                    if (!disposed) {
                        installVehicleLayers(loadedStyle)
                        if (styleUrl == MapStyleConfig.OFFLINE_FIELD_STYLE_URL) {
                            installOfflinePackBoundaryLayer(loadedStyle)
                        }
                        if (planningMode || focusSavedPackId != null) installDraftLayers(loadedStyle,
                            styleUrl == MapStyleConfig.OFFLINE_FIELD_STYLE_URL)
                        style = loadedStyle
                        loadFailed = false
                    }
                }
            }
        }

        onDispose {
            disposed = true
            attachedMap?.removeOnMoveListener(moveListener)
            attachedMap?.removeOnCameraIdleListener(cameraIdleListener)
            attachedMap?.removeOnMapLongClickListener(longClickListener)
            attachedMap?.removeOnMapClickListener(waypointClickListener)
            mapView.removeOnDidFailLoadingMapListener(failureListener)
            style = null
            map = null
        }
    }

    val latitude = state.position.latitude
    val longitude = state.position.longitude
    val hasPosition = MapPositionEvidence.status(state, android.os.SystemClock.elapsedRealtime()) == MapPositionStatus.FRESH
    val vehicleTarget = if (hasPosition) LatLng(latitude!!, longitude!!) else null
    val reportedTarget = reportedZenohPosition?.takeIf {
        it.latitude.isFinite() && it.latitude in -90.0..90.0 &&
            it.longitude.isFinite() && it.longitude in -180.0..180.0 &&
            !(it.latitude == 0.0 && it.longitude == 0.0)
    }?.let { LatLng(it.latitude, it.longitude) }

    LaunchedEffect(style, reportedHome) {
        style?.getSourceAs<GeoJsonSource>(HOME_SOURCE_ID)?.setGeoJson(
            reportedHome?.let {
                FeatureCollection.fromFeatures(arrayOf(Feature.fromGeometry(
                    Point.fromLngLat(it.longitude!!, it.latitude!!))))
            } ?: emptyFeatureCollection()
        )
    }

    LaunchedEffect(style, reportedTarget) {
        val loadedStyle = style ?: return@LaunchedEffect
        loadedStyle.getSourceAs<GeoJsonSource>(REPORTED_ZENOH_SOURCE_ID)?.setGeoJson(
            reportedTarget?.let {
                FeatureCollection.fromFeatures(arrayOf(
                    Feature.fromGeometry(Point.fromLngLat(it.longitude, it.latitude))))
            } ?: emptyFeatureCollection()
        )
        val target = reportedTarget ?: return@LaunchedEffect
        // This display-only marker may guide the camera, never a route or command.
        if (vehicleTarget != null) return@LaunchedEffect
        val loadedMap = map ?: return@LaunchedEffect
        if (!cameraInitialized) {
            loadedMap.cameraPosition = CameraPosition.Builder().target(target)
                .zoom(DEFAULT_MAP_ZOOM).bearing(0.0).tilt(0.0).build()
            cameraInitialized = true
        } else if (followVehicle && !planningMode) {
            loadedMap.animateCamera(CameraUpdateFactory.newLatLng(target), CAMERA_ANIMATION_MILLIS)
        }
    }

    LaunchedEffect(style, styleUrl, completedPackRects) {
        if (styleUrl != MapStyleConfig.OFFLINE_FIELD_STYLE_URL) return@LaunchedEffect
        val features = completedPackRects.map { rectangle ->
            val ring = listOf(
                Point.fromLngLat(rectangle.west, rectangle.south),
                Point.fromLngLat(rectangle.east, rectangle.south),
                Point.fromLngLat(rectangle.east, rectangle.north),
                Point.fromLngLat(rectangle.west, rectangle.north),
                Point.fromLngLat(rectangle.west, rectangle.south),
            )
            Feature.fromGeometry(LineString.fromLngLats(ring))
        }
        style?.getSourceAs<GeoJsonSource>(OFFLINE_PACK_BOUNDS_SOURCE_ID)
            ?.setGeoJson(FeatureCollection.fromFeatures(features))
    }

    LaunchedEffect(style, focusSavedPackId, focusedPackBounds, mapSize) {
        if (style == null || focusSavedPackId == null || savedFieldMaps.loading ||
            mapSize.width <= 0 || mapSize.height <= 0) return@LaunchedEffect
        val rectangle = focusedPackBounds ?: return@LaunchedEffect
        val loadedMap = map ?: return@LaunchedEffect
        val bounds = LatLngBounds.from(rectangle.north, rectangle.east, rectangle.south, rectangle.west)
        val padding = minOf((48 * mapView.resources.displayMetrics.density).toInt(),
            mapSize.width / 5, mapSize.height / 5).coerceAtLeast(1)
        val fitted = loadedMap.getCameraForLatLngBounds(bounds,
            intArrayOf(padding, padding, padding, padding)) ?: return@LaunchedEffect
        // A requested saved area takes precedence over live-position following for this map view.
        followVehicle = false
        cameraInitialized = true
        loadedMap.cameraPosition = CameraPosition.Builder().target(fitted.target)
            .zoom(minOf(fitted.zoom, OfflineFieldArea.MAX_ZOOM)).bearing(0.0).tilt(0.0).build()
        // A direct fit can finish before Compose observes the new camera; refresh the warning now.
        cameraRevision++
    }

    LaunchedEffect(
        style,
        latitude,
        longitude,
        hasPosition,
        state.positionTrack,
        state.headingDegrees,
    ) {
        val loadedStyle = style ?: return@LaunchedEffect
        val target = vehicleTarget

        if (target == null) {
            clearVehicleSources(loadedStyle)
            return@LaunchedEffect
        }

        updateVehicleSources(
            style = loadedStyle,
            latitude = target.latitude,
            longitude = target.longitude,
            headingDegrees = state.headingDegrees,
            track = state.positionTrack,
        )

        if (planningMode && draftWaypoints.isNotEmpty() && !followVehicle) return@LaunchedEffect

        val loadedMap = map ?: return@LaunchedEffect
        if (!cameraInitialized) {
            loadedMap.cameraPosition = CameraPosition.Builder()
                .target(target)
                .zoom(DEFAULT_MAP_ZOOM)
                .bearing(0.0)
                .tilt(0.0)
                .build()
            cameraInitialized = true
        } else if (followVehicle) {
            loadedMap.animateCamera(
                CameraUpdateFactory.newLatLng(target),
                CAMERA_ANIMATION_MILLIS,
            )
        }
    }

    LaunchedEffect(style, draftWaypoints, draftFence) {
        val loadedStyle = style ?: return@LaunchedEffect
        if (!planningMode && focusSavedPackId == null) return@LaunchedEffect
        val points = draftWaypoints.map { Point.fromLngLat(it.longitude, it.latitude) }
        val waypointFeatures = FeatureCollection.fromFeatures(points.mapIndexed { index, point ->
            Feature.fromGeometry(point).apply { addStringProperty("label", (index + 1).toString()) }
        })
        // Keep circles independent from the symbol layer's glyph-loading failures.
        loadedStyle.getSourceAs<GeoJsonSource>(DRAFT_POINTS_SOURCE_ID)?.setGeoJson(waypointFeatures)
        loadedStyle.getSourceAs<GeoJsonSource>(DRAFT_LABELS_SOURCE_ID)?.setGeoJson(waypointFeatures)
        loadedStyle.getSourceAs<GeoJsonSource>(DRAFT_LINE_SOURCE_ID)?.setGeoJson(
            if (points.size >= 2) FeatureCollection.fromFeatures(arrayOf(Feature.fromGeometry(LineString.fromLngLats(points))))
            else emptyFeatureCollection()
        )
        val fenceFeature = if (draftFence.size >= 3) {
            val ring = draftFence.map { Point.fromLngLat(it.longitude, it.latitude) } +
                Point.fromLngLat(draftFence.first().longitude, draftFence.first().latitude)
            FeatureCollection.fromFeatures(arrayOf(Feature.fromGeometry(Polygon.fromLngLats(listOf(ring)))))
        } else emptyFeatureCollection()
        loadedStyle.getSourceAs<GeoJsonSource>(DRAFT_FENCE_SOURCE_ID)?.setGeoJson(fenceFeature)
        val draftLocations = draftWaypoints.ifEmpty { draftFence }
        if (focusSavedPackId == null && !cameraInitialized && draftLocations.isNotEmpty()) {
            val first = draftLocations.first()
            map?.cameraPosition = CameraPosition.Builder().target(LatLng(first.latitude, first.longitude))
                .zoom(DEFAULT_MAP_ZOOM).build()
            cameraInitialized = true
        }
    }

    LaunchedEffect(style, coverageLines, planningMode) {
        val loadedStyle = style ?: return@LaunchedEffect
        if (!planningMode) return@LaunchedEffect
        val features = coverageLines.map { line ->
            Feature.fromGeometry(LineString.fromLngLats(listOf(
                Point.fromLngLat(line.start.longitude, line.start.latitude),
                Point.fromLngLat(line.end.longitude, line.end.latitude),
            )))
        }
        loadedStyle.getSourceAs<GeoJsonSource>(COVERAGE_SOURCE_ID)?.setGeoJson(FeatureCollection.fromFeatures(features))
    }

    LaunchedEffect(style, coverageGapSamples, planningMode) {
        val loadedStyle = style ?: return@LaunchedEffect
        if (!planningMode) return@LaunchedEffect
        val points = coverageGapSamples.orEmpty().map { Point.fromLngLat(it.longitude, it.latitude) }
        val features = if (points.isEmpty()) emptyFeatureCollection() else
            FeatureCollection.fromFeatures(arrayOf(Feature.fromGeometry(MultiPoint.fromLngLats(points))))
        loadedStyle.getSourceAs<GeoJsonSource>(COVERAGE_GAPS_SOURCE_ID)?.setGeoJson(features)
    }

    fun fitDraft() {
        val loadedMap = map ?: return
        val targets = (draftWaypoints + draftFence).map { LatLng(it.latitude, it.longitude) }.distinct()
        if (targets.isEmpty()) return
        followVehicle = false
        // On a small map, large-text controls can consume nearly the whole fitting area.
        // Hide them after fitting and use the unobscured map for the camera calculation.
        if (collapseForLargeText) controlsExpanded = false
        val defaultPadding = (48 * mapView.resources.displayMetrics.density).toInt()
        // At large text sizes the real map can be short; fixed padding can otherwise
        // leave so little fitting height that distinct numbered points overlap.
        val padding = if (collapseForLargeText && mapView.width > 0 && mapView.height > 0) {
            minOf(defaultPadding, (minOf(mapView.width, mapView.height) / 5).coerceAtLeast(1))
        } else defaultPadding
        val update = if (targets.size == 1) CameraUpdateFactory.newLatLngZoom(targets.first(), DEFAULT_MAP_ZOOM)
        else {
            // The bottom-right controls cover map pixels. Fit the entire route to the remaining
            // width to reduce the chance of a waypoint being hidden behind an opaque button.
            val maxRight = (mapView.width - padding - 1).coerceAtLeast(padding)
            val right = (padding + if (collapseForLargeText) 0 else controlsWidthPx).coerceAtMost(maxRight)
            val bounds = LatLngBounds.Builder().includes(targets).build()
            val camera = loadedMap.getCameraForLatLngBounds(bounds, intArrayOf(padding, padding, right, padding))
            if (camera == null) CameraUpdateFactory.newLatLngBounds(bounds, padding)
            else CameraUpdateFactory.newCameraPosition(camera)
        }
        loadedMap.animateCamera(update, CAMERA_ANIMATION_MILLIS)
    }

    LaunchedEffect(style, mapSize, draftWaypoints, draftFence, initialFitDraft, initialDraftFitted) {
        if (initialFitDraft && !initialDraftFitted && style != null &&
            mapSize.width > 0 && mapSize.height > 0 && (draftWaypoints.isNotEmpty() || draftFence.isNotEmpty())) {
            fitDraft()
            initialDraftFitted = true
        }
    }

    fun centerOnVehicle(enableFollow: Boolean) {
        val loadedMap = map ?: return
        val target = vehicleTarget ?: reportedTarget ?: return
        followVehicle = enableFollow
        loadedMap.animateCamera(
            CameraUpdateFactory.newLatLngZoom(target, DEFAULT_MAP_ZOOM),
            CAMERA_ANIMATION_MILLIS,
        )
    }

    Column(modifier = modifier) {
        // Opaque controls remain legible over both bright and dark map tiles.
        val mapButtonColors = ButtonDefaults.filledTonalButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.primary,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
        )
        val coverageLegend = when {
            coverageGapSamples == null -> "Preview only · cyan: passes. Gap estimate unavailable. Gaps can be missed."
            coverageGapSamples.isEmpty() -> "Preview only · cyan: passes. No sampled gaps detected in main area. Gaps can be missed."
            else -> "Preview only · cyan: passes; magenta: sampled gap centers (main area only). Gaps can be missed. Dots can merge or extend past the outline."
        }
        if (compactPlanningControls && planningMode && coverageLines.isNotEmpty() && style != null) {
            Text(coverageLegend, modifier = Modifier.padding(8.dp).testTag("coverage-map-legend"), style = MaterialTheme.typography.labelMedium)
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
        if (styleUrl == null) {
            // The SDK's unconfigured canvas is beige; show a themed empty surface instead.
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainer)
                .onSizeChanged { mapSize = it }.testTag("coverage-map-canvas"))
        } else {
            AndroidView(
                factory = { mapView },
                modifier = Modifier.fillMaxSize().onSizeChanged { mapSize = it }
                    .testTag("coverage-map-canvas"),
            )
        }

        if (focusSavedPackId != null && !savedFieldMaps.loading && focusedPackBounds == null) {
            MapMessage(title = "SAVED MAP UNAVAILABLE",
                detail = "This saved area was removed or is incomplete. Return to Maps settings.",
                modifier = Modifier.align(Alignment.Center).testTag("offline-pack-unavailable"))
        }

        if (styleUrl == MapStyleConfig.OFFLINE_FIELD_STYLE_URL && style != null && !savedFieldMaps.loading) {
            // Use complete saved regions only; cached pixels are not proof of offline coverage.
            val camera = remember(map, cameraRevision) { map?.cameraPosition }
            val center = camera?.target
            val visibleBounds = map?.projection?.visibleRegion?.latLngBounds
            val outsideMessage = when {
                center == null -> null
                camera.zoom < OfflineFieldArea.MIN_ZOOM || camera.zoom > OfflineFieldArea.MAX_ZOOM ->
                    "NOT SAVED OFFLINE · Field maps cover zoom 12–18 only."
                savedFieldMaps.packs.none { it.complete && it.bounds.contains(center) } ->
                    "NOT SAVED OFFLINE · Map center is outside saved field packs."
                visibleBounds != null && !OfflineViewportCoverage.contains(
                    OfflineMapRectangle(visibleBounds.latitudeSouth, visibleBounds.longitudeWest,
                        visibleBounds.latitudeNorth, visibleBounds.longitudeEast),
                    savedFieldMaps.packs.filter { it.complete }.map {
                        OfflineMapRectangle(it.bounds.latitudeSouth, it.bounds.longitudeWest,
                            it.bounds.latitudeNorth, it.bounds.longitudeEast)
                    },
                ) -> "VIEW NOT FULLY SAVED OFFLINE · Some map area may be unavailable."
                else -> null
            }
            if (outsideMessage != null) {
                // A selected pack is fitted near the map center. Keep its warning below
                // the route overlay so the planned points remain visible at large text sizes.
                Surface(modifier = Modifier.align(if (focusSavedPackId != null) Alignment.BottomEnd else Alignment.TopEnd)
                    .padding(8.dp)
                    .testTag("offline-field-outside-notice"),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                    shape = MaterialTheme.shapes.small) {
                    Text(outsideMessage, Modifier.padding(8.dp), style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        if (!compactPlanningControls && planningMode && coverageLines.isNotEmpty() && style != null) {
            Surface(modifier = Modifier.align(Alignment.TopStart).padding(8.dp).testTag("coverage-map-legend"),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f), shape = MaterialTheme.shapes.small) {
                Text(coverageLegend, modifier = Modifier.padding(8.dp), style = MaterialTheme.typography.labelMedium)
            }
        }

        // Full-size planning controls occupy the right edge of a shallow map.
        // Keep status text in the remaining lane so disabled controls cannot cover it.
        val statusMessageModifier = if (planningMode && !compactPlanningControls && !collapseForLargeText &&
            !(hideUnavailablePlanningControls && style == null))
            Modifier.align(Alignment.CenterStart).padding(end = 136.dp)
        else Modifier.align(Alignment.Center)
        when {
            styleUrl == null -> MapMessage(
                title = if (collapseForLargeText) "Map unavailable" else "Map not configured",
                detail = if (collapseForLargeText) "Open Maps" else "Choose a map source in Maps settings. Telemetry is still available.",
                modifier = statusMessageModifier,
                compact = collapseForLargeText,
            )

            loadFailed -> MapMessage(
                title = "MAP LOAD FAILED",
                detail = "Check network access and map-provider configuration.",
                modifier = statusMessageModifier,
                onRetry = { loadAttempt++ },
            )

            style == null -> MapMessage(
                title = "LOADING MAP",
                detail = if (styleUrl == MapStyleConfig.OFFLINE_FIELD_STYLE_URL)
                    "Opening the saved OpenFreeMap field map. Outside downloaded bounds, internet may be needed."
                else "Connecting to the configured MapTiler map style.",
                modifier = statusMessageModifier,
            )
        }

        if (styleUrl == MapStyleConfig.OFFLINE_FIELD_STYLE_URL) {
            Surface(modifier = Modifier.align(Alignment.BottomStart)
                .padding(start = 8.dp, bottom = if (focusSavedPackId != null) 8.dp else 40.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f), shape = MaterialTheme.shapes.small) {
                Text("© OpenStreetMap contributors · OpenFreeMap", Modifier.padding(4.dp),
                    style = MaterialTheme.typography.labelSmall)
            }
        }

        if (styleUrl == MapStyleConfig.OFFLINE_FIELD_STYLE_URL && style != null &&
            completedPackRects.isNotEmpty()) {
            // On the short selected-pack viewport, bottom anchoring clips this legend
            // above the map. The upper-left corner is clear of the fitted pack.
            Surface(modifier = Modifier.align(if (focusSavedPackId != null) Alignment.TopStart else Alignment.BottomStart)
                .padding(start = 8.dp, top = if (focusSavedPackId != null) 8.dp else 0.dp,
                    bottom = if (focusSavedPackId != null) 0.dp else 80.dp)
                .testTag("offline-pack-boundary-legend"),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                shape = MaterialTheme.shapes.small) {
                Text("BLUE BORDER · Saved map area · ${completedPackRects.size} ready\n" +
                    "Orange · planning outline (if shown)", Modifier.padding(8.dp),
                    style = MaterialTheme.typography.labelSmall)
            }
        }

        if (!hideUnavailablePlanningControls || style != null) Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(start = 8.dp, end = 8.dp, bottom = 32.dp)
                .onSizeChanged { controlsWidthPx = it.width }
                .testTag("map-control-overlay"),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalAlignment = Alignment.End,
        ) {
            if (controlsExpanded) {
            if (planningMode) FilledTonalButton(onClick = ::fitDraft,
                enabled = (draftWaypoints.isNotEmpty() || draftFence.size >= 3) && style != null, colors = mapButtonColors,
                modifier = Modifier.heightIn(min = 48.dp).testTag("mission-fit")) {
                Text(if (readOnlyPlan) "Fit area" else "Fit draft")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                FilledTonalButton(onClick = { map?.animateCamera(CameraUpdateFactory.zoomIn()) }, enabled = style != null, colors = mapButtonColors,
                    modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = "Zoom in" }) { Text("+") }
                FilledTonalButton(onClick = { map?.animateCamera(CameraUpdateFactory.zoomOut()) }, enabled = style != null, colors = mapButtonColors,
                    modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = "Zoom out" }) { Text("−") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            FilledTonalButton(
                onClick = { centerOnVehicle(enableFollow = false) },
                colors = mapButtonColors,
                enabled = (vehicleTarget != null || reportedTarget != null) && style != null,
                modifier = Modifier.heightIn(min = 48.dp).testTag("map-center"),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            ) {
                Text(if (vehicleTarget == null && reportedTarget != null) "Center report" else "Center")
            }
            FilledTonalButton(
                onClick = { centerOnVehicle(enableFollow = true) },
                colors = mapButtonColors,
                enabled = (vehicleTarget != null || reportedTarget != null) && style != null,
                modifier = Modifier.heightIn(min = 48.dp).testTag("map-follow"),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            ) {
                Text(if (followVehicle && (vehicleTarget != null || reportedTarget != null) && style != null)
                    "Following" else if (vehicleTarget == null && reportedTarget != null) "Follow report" else "Follow")
            }
            }
            }
        }
        }
        if ((!hideUnavailablePlanningControls || style != null) && (compactPlanningControls || collapseForLargeText)) FilledTonalButton(
            onClick = { controlsExpanded = !controlsExpanded }, colors = mapButtonColors,
            modifier = Modifier.heightIn(min = 48.dp).testTag("coverage-map-controls"),
        ) { Text(if (controlsExpanded) "Hide controls" else "Map controls") }
    }
}

@Composable
private fun MapMessage(
    title: String,
    detail: String,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    onRetry: (() -> Unit)? = null,
) {
    Surface(
        modifier = modifier.padding(8.dp).testTag("map-message"),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        shape = MaterialTheme.shapes.medium,
        tonalElevation = 6.dp,
    ) {
        if (compact) Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.labelMedium, maxLines = 1,
                modifier = Modifier.testTag("map-message-title"))
            Text("·", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(detail, style = MaterialTheme.typography.labelMedium, maxLines = 1,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("map-message-detail").semantics {
                    contentDescription = "Choose a map source in Maps settings. Telemetry is still available."
                })
        } else Column(
            // A landscape planning map can be shallow at large text. Keep its status
            // readable and let the explanation/retry scroll rather than clip the whole card.
            modifier = Modifier.verticalScroll(rememberScrollState()).padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(title, style = MaterialTheme.typography.labelMedium, modifier = Modifier.testTag("map-message-title"))
            Text(
                detail,
                modifier = Modifier.testTag("map-message-detail"),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            onRetry?.let { TextButton(onClick = it, modifier = Modifier.heightIn(min = 48.dp)) { Text("Retry map") } }
        }
    }
}

@Composable
private fun rememberMapViewWithLifecycle(): MapView {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val mapView = remember(context) {
        MapView(context).apply { onCreate(null) }
    }

    DisposableEffect(lifecycle, mapView) {
        var started = false
        var resumed = false
        var destroyed = false

        fun start() {
            if (!started && !destroyed) {
                mapView.onStart()
                started = true
            }
        }

        fun resume() {
            if (!resumed && !destroyed) {
                start()
                mapView.onResume()
                resumed = true
            }
        }

        fun pause() {
            if (resumed && !destroyed) {
                mapView.onPause()
                resumed = false
            }
        }

        fun stop() {
            if (started && !destroyed) {
                pause()
                mapView.onStop()
                started = false
            }
        }

        fun destroy() {
            if (!destroyed) {
                stop()
                mapView.onDestroy()
                destroyed = true
            }
        }

        if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) start()
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) resume()

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> start()
                Lifecycle.Event.ON_RESUME -> resume()
                Lifecycle.Event.ON_PAUSE -> pause()
                Lifecycle.Event.ON_STOP -> stop()
                Lifecycle.Event.ON_DESTROY -> destroy()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)

        onDispose {
            lifecycle.removeObserver(observer)
            destroy()
        }
    }

    return mapView
}

internal data class WaypointScreenPosition(val id: String, val x: Float, val y: Float)

/** Pick a route point only when the tap is close enough; other taps remain normal map gestures. */
internal fun hitTestDraftWaypoint(
    tapX: Float,
    tapY: Float,
    candidates: List<WaypointScreenPosition>,
    maxDistancePx: Float,
): String? {
    if (!tapX.isFinite() || !tapY.isFinite() || !maxDistancePx.isFinite() || maxDistancePx <= 0f) return null
    val maxDistanceSquared = maxDistancePx * maxDistancePx
    var closestId: String? = null
    var closestDistanceSquared = Float.POSITIVE_INFINITY
    candidates.forEach { candidate ->
        if (!candidate.x.isFinite() || !candidate.y.isFinite()) return@forEach
        val dx = tapX - candidate.x
        val dy = tapY - candidate.y
        val distanceSquared = dx * dx + dy * dy
        if (distanceSquared <= maxDistanceSquared && distanceSquared < closestDistanceSquared) {
            closestId = candidate.id
            closestDistanceSquared = distanceSquared
        }
    }
    return closestId
}

private fun installVehicleLayers(style: Style) {
    if (style.getSource(HOME_SOURCE_ID) == null) {
        style.addSource(GeoJsonSource(HOME_SOURCE_ID, emptyFeatureCollection()))
        style.addLayer(CircleLayer("mama-home-marker", HOME_SOURCE_ID).withProperties(
            circleColor(AndroidColor.rgb(114, 74, 200)), circleRadius(14f),
            circleStrokeColor(AndroidColor.WHITE), circleStrokeWidth(2f)))
        // A telemetry marker must not depend on the basemap's remote font/glyph service.
        val homeIcon = createBitmap(48, 48, Bitmap.Config.ARGB_8888).apply {
            density = android.util.DisplayMetrics.DENSITY_DEFAULT
            val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.WHITE; strokeWidth = 4f }
            Canvas(this).apply {
                drawLine(15f, 10f, 15f, 38f, pen)
                drawLine(33f, 10f, 33f, 38f, pen)
                drawLine(15f, 24f, 33f, 24f, pen)
            }
        }
        style.addImage("mama-home-icon", homeIcon)
        style.addLayer(SymbolLayer("mama-home-label", HOME_SOURCE_ID).withProperties(
            // Keep the locally drawn H legible inside the home circle at handset density.
            iconImage("mama-home-icon"), iconSize(1f),
            iconAllowOverlap(true), iconIgnorePlacement(true)))
    }
    if (style.getSource(TRACK_SOURCE_ID) == null) {
        style.addSource(GeoJsonSource(TRACK_SOURCE_ID, emptyFeatureCollection()))
    }
    if (style.getSource(HEADING_SOURCE_ID) == null) {
        style.addSource(GeoJsonSource(HEADING_SOURCE_ID, emptyFeatureCollection()))
    }
    if (style.getSource(VEHICLE_SOURCE_ID) == null) {
        style.addSource(GeoJsonSource(VEHICLE_SOURCE_ID, emptyFeatureCollection()))
    }
    if (style.getSource(REPORTED_ZENOH_SOURCE_ID) == null) {
        style.addSource(GeoJsonSource(REPORTED_ZENOH_SOURCE_ID, emptyFeatureCollection()))
    }

    if (style.getLayer(TRACK_LAYER_ID) == null) {
        style.addLayer(
            LineLayer(TRACK_LAYER_ID, TRACK_SOURCE_ID).withProperties(
                lineColor(AndroidColor.rgb(58, 166, 255)),
                lineWidth(5f),
                lineOpacity(0.85f),
            ),
        )
    }
    if (style.getLayer(HEADING_LAYER_ID) == null) {
        style.addLayer(
            LineLayer(HEADING_LAYER_ID, HEADING_SOURCE_ID).withProperties(
                lineColor(AndroidColor.rgb(255, 193, 7)),
                lineWidth(4f),
                lineOpacity(1f),
            ),
        )
    }
    if (style.getLayer(VEHICLE_LAYER_ID) == null) {
        style.addLayer(
            CircleLayer(VEHICLE_LAYER_ID, VEHICLE_SOURCE_ID).withProperties(
                circleColor(AndroidColor.rgb(48, 209, 88)),
                circleRadius(9f),
                circleStrokeColor(AndroidColor.WHITE),
                circleStrokeWidth(3f),
            ),
        )
    }
    if (style.getLayer(REPORTED_ZENOH_LAYER_ID) == null) {
        style.addLayer(CircleLayer(REPORTED_ZENOH_LAYER_ID, REPORTED_ZENOH_SOURCE_ID).withProperties(
            circleColor(AndroidColor.rgb(48, 145, 224)), circleRadius(9f),
            circleStrokeColor(AndroidColor.WHITE), circleStrokeWidth(3f)))
    }
}

private fun installOfflinePackBoundaryLayer(style: Style) {
    style.addSource(GeoJsonSource(OFFLINE_PACK_BOUNDS_SOURCE_ID, emptyFeatureCollection()))
    style.addLayer(LineLayer(OFFLINE_PACK_BOUNDS_LAYER_ID, OFFLINE_PACK_BOUNDS_SOURCE_ID).withProperties(
        lineColor(AndroidColor.rgb(25, 118, 210)), lineWidth(3.5f), lineOpacity(0.95f)))
}

private fun installDraftLayers(style: Style, offlineField: Boolean) {
    style.addSource(GeoJsonSource(DRAFT_LINE_SOURCE_ID, emptyFeatureCollection()))
    style.addSource(GeoJsonSource(DRAFT_FENCE_SOURCE_ID, emptyFeatureCollection()))
    style.addSource(GeoJsonSource(DRAFT_POINTS_SOURCE_ID, emptyFeatureCollection()))
    style.addSource(GeoJsonSource(DRAFT_LABELS_SOURCE_ID, emptyFeatureCollection()))
    style.addSource(GeoJsonSource(COVERAGE_SOURCE_ID, emptyFeatureCollection()))
    style.addSource(GeoJsonSource(COVERAGE_GAPS_SOURCE_ID, emptyFeatureCollection()))
    style.addLayer(FillLayer("mama-draft-fence-fill", DRAFT_FENCE_SOURCE_ID).withProperties(
        fillColor("#FFB547"), fillOpacity(0.16f), fillOutlineColor("#FFB547"),
    ))
    style.addLayer(CircleLayer("mama-coverage-gap-samples-layer", COVERAGE_GAPS_SOURCE_ID).withProperties(
        circleColor(AndroidColor.rgb(205, 35, 140)), circleRadius(2.5f)))
    style.addLayer(LineLayer("mama-coverage-preview-layer", COVERAGE_SOURCE_ID).withProperties(
        lineColor(AndroidColor.rgb(0, 157, 170)), lineWidth(4f), lineOpacity(0.95f)))
    style.addLayer(LineLayer("mama-draft-route", DRAFT_LINE_SOURCE_ID).withProperties(
        lineColor(AndroidColor.rgb(255, 159, 67)), lineWidth(3f), lineOpacity(0.9f)))
    style.addLayer(CircleLayer("mama-draft-waypoints", DRAFT_POINTS_SOURCE_ID).withProperties(
        circleColor(AndroidColor.rgb(255, 159, 67)), circleRadius(12f),
        circleStrokeColor(AndroidColor.BLACK), circleStrokeWidth(2f)))
    style.addLayer(SymbolLayer("mama-draft-labels", DRAFT_LABELS_SOURCE_ID).withProperties(
        textField(get("label")), textColor(AndroidColor.BLACK), textSize(12f),
        // OpenFreeMap's glyph endpoint has Noto Sans, but not MapLibre's default Open Sans stack.
        // Keep the existing stack for other providers and use the downloaded font for field maps.
        textFont(if (offlineField) arrayOf("Noto Sans Regular")
            else arrayOf("Open Sans Regular", "Arial Unicode MS Regular")),
        textAllowOverlap(true), textIgnorePlacement(true)))
}

private fun updateVehicleSources(
    style: Style,
    latitude: Double,
    longitude: Double,
    headingDegrees: Double?,
    track: List<GeoTrackPoint>,
) {
    style.getSourceAs<GeoJsonSource>(VEHICLE_SOURCE_ID)
        ?.setGeoJson(Feature.fromGeometry(Point.fromLngLat(longitude, latitude)))
    updateTrackSource(style, track)
    updateHeadingSource(style, latitude, longitude, headingDegrees)
}

private fun updateTrackSource(style: Style, track: List<GeoTrackPoint>) {
    val source = style.getSourceAs<GeoJsonSource>(TRACK_SOURCE_ID) ?: return
    val points = track
        .filter { point ->
            point.latitude.isFinite() && point.longitude.isFinite() &&
                point.latitude in -90.0..90.0 && point.longitude in -180.0..180.0
        }
        .map { point -> Point.fromLngLat(point.longitude, point.latitude) }

    if (points.size >= 2) {
        source.setGeoJson(Feature.fromGeometry(LineString.fromLngLats(points)))
    } else {
        source.setGeoJson(emptyFeatureCollection())
    }
}

private fun updateHeadingSource(
    style: Style,
    latitude: Double,
    longitude: Double,
    headingDegrees: Double?,
) {
    val source = style.getSourceAs<GeoJsonSource>(HEADING_SOURCE_ID) ?: return
    if (headingDegrees == null || !headingDegrees.isFinite()) {
        source.setGeoJson(emptyFeatureCollection())
        return
    }

    val headingRadians = Math.toRadians(headingDegrees)
    val endLatitude = latitude +
        cos(headingRadians) * HEADING_LINE_LENGTH_METERS / 110_540.0
    val longitudeScale = 111_320.0 *
        cos(Math.toRadians(latitude)).coerceAtLeast(0.01)
    val endLongitude = longitude +
        sin(headingRadians) * HEADING_LINE_LENGTH_METERS / longitudeScale

    source.setGeoJson(
        Feature.fromGeometry(
            LineString.fromLngLats(
                listOf(
                    Point.fromLngLat(longitude, latitude),
                    Point.fromLngLat(endLongitude, endLatitude),
                ),
            ),
        ),
    )
}

private fun clearVehicleSources(style: Style) {
    style.getSourceAs<GeoJsonSource>(VEHICLE_SOURCE_ID)?.setGeoJson(emptyFeatureCollection())
    style.getSourceAs<GeoJsonSource>(TRACK_SOURCE_ID)?.setGeoJson(emptyFeatureCollection())
    style.getSourceAs<GeoJsonSource>(HEADING_SOURCE_ID)?.setGeoJson(emptyFeatureCollection())
}

private fun emptyFeatureCollection(): FeatureCollection =
    FeatureCollection.fromFeatures(emptyArray())
