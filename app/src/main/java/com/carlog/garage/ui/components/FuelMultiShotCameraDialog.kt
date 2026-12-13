package com.carlog.garage.ui.components

import android.graphics.Bitmap
import android.graphics.Matrix
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.carlog.garage.domain.model.VehicleProfile
import com.carlog.garage.ui.state.FuelScanMode
import com.carlog.garage.ui.state.FuelScanSessionState
import com.carlog.garage.ui.theme.CarLogThemeExtras
import com.carlog.garage.ui.theme.TelemetryTextStyles
import com.example.R
import java.util.concurrent.Executors
import kotlinx.coroutines.delay
import kotlin.math.max
import kotlin.math.roundToInt

private const val CAMERA_TAG = "FuelMultiShotCamera"
private const val MAX_FRAME_EDGE_PX = 1600

@Composable
fun FuelMultiShotCameraDialog(
    session: FuelScanSessionState,
    profile: VehicleProfile,
    onFrameCaptured: (Bitmap) -> Unit,
    onCaptureError: (String) -> Unit,
    onDone: () -> Unit,
    onCancel: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val mainExecutor = remember(context) { ContextCompat.getMainExecutor(context) }
    val captureExecutor = remember { Executors.newSingleThreadExecutor() }

    val previewView = remember {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var torchEnabled by remember { mutableStateOf(false) }
    var cameraBindError by remember { mutableStateOf<String?>(null) }
    var flashTrigger by remember { mutableStateOf(false) }

    val shutterFlashAlpha by animateFloatAsState(
        targetValue = if (flashTrigger) 0.45f else 0f,
        animationSpec = tween(durationMillis = 120),
        label = "shutter_flash"
    )

    LaunchedEffect(flashTrigger) {
        if (flashTrigger) {
            delay(110L)
            flashTrigger = false
        }
    }

    DisposableEffect(lifecycleOwner) {
        val providerFuture = ProcessCameraProvider.getInstance(context)
        var providerRef: ProcessCameraProvider? = null

        providerFuture.addListener({
            try {
                val provider = providerFuture.get()
                providerRef = provider
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val capture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .build()

                provider.unbindAll()
                val selector = if (provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)) {
                    CameraSelector.DEFAULT_BACK_CAMERA
                } else {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                }
                val camera = provider.bindToLifecycle(lifecycleOwner, selector, preview, capture)
                imageCapture = capture
                boundCamera = camera
                cameraBindError = null
            } catch (e: Exception) {
                Log.e(CAMERA_TAG, "Failed to bind CameraX use cases", e)
                cameraBindError = e.localizedMessage ?: "Camera unavailable on this device."
            }
        }, mainExecutor)

        onDispose {
            runCatching { boundCamera?.cameraControl?.enableTorch(false) }
            runCatching { providerRef?.unbindAll() }
            captureExecutor.shutdown()
        }
    }

    val captureFailedText = stringResource(R.string.fuel_scan_capture_failed)
    val shutterCd = stringResource(R.string.fuel_scan_shutter_cd)

    val triggerShutter: () -> Unit = {
        val capture = imageCapture
        if (capture == null) {
            onCaptureError(cameraBindError ?: captureFailedText)
        } else {
            flashTrigger = true
            capture.takePicture(
                captureExecutor,
                object : ImageCapture.OnImageCapturedCallback() {
                    override fun onCaptureSuccess(image: ImageProxy) {
                        val processed = try {
                            val rotation = image.imageInfo.rotationDegrees
                            val rawBitmap = image.toBitmap()
                            prepareFrameBitmap(rawBitmap, rotation, MAX_FRAME_EDGE_PX)
                        } catch (e: Exception) {
                            Log.e(CAMERA_TAG, "Failed to decode captured frame", e)
                            null
                        } finally {
                            image.close()
                        }
                        mainExecutor.execute {
                            if (processed != null) {
                                onFrameCaptured(processed)
                            } else {
                                onCaptureError(captureFailedText)
                            }
                        }
                    }

                    override fun onError(exception: ImageCaptureException) {
                        Log.e(CAMERA_TAG, "ImageCapture failed", exception)
                        mainExecutor.execute {
                            onCaptureError(exception.localizedMessage ?: captureFailedText)
                        }
                    }
                }
            )
        }
    }

    BackHandler(onBack = onCancel)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
    ) {
        AndroidView(
            factory = { previewView },
            modifier = Modifier.fillMaxSize()
        )

        // Subtle white capture pulse when snapping each frame
        if (shutterFlashAlpha > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White.copy(alpha = shutterFlashAlpha))
            )
        }

        // Top HUD: Close, Mode label, active background scan counter, and live Odo/Fuel/Price pills
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.52f))
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onCancel,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("camera_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.fuel_scan_close_cd),
                            tint = Color.White
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = if (session.mode == FuelScanMode.QUICK_AUTO_SUBMIT) {
                                stringResource(R.string.shortcut_quick_fuel_long)
                            } else {
                                "Scan Fuel Details"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                        Text(
                            text = if (session.mode == FuelScanMode.QUICK_AUTO_SUBMIT) {
                                "Snap pump & odometer — auto-saves when complete"
                            } else {
                                "Snap pump & odometer — closes automatically when ready"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (session.inFlightCount > 0) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.testTag("camera_inflight_pill")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = "${session.inFlightCount}",
                                    style = TelemetryTextStyles.CompactBadge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.width(48.dp))
                    }
                }

                // Live detected field progress pills
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FieldCapturePill(
                        label = "Odo",
                        value = session.draft.odometerText.takeIf { it.isNotBlank() }?.let { "$it ${profile.distanceUnit.shortLabel}" },
                        detected = session.draft.parsedOdometer != null,
                        modifier = Modifier.weight(1f)
                    )
                    FieldCapturePill(
                        label = "Fuel",
                        value = session.draft.fuelText.takeIf { it.isNotBlank() }?.let { "$it ${profile.fuelUnit.shortLabel}" },
                        detected = session.draft.parsedFuel != null,
                        modifier = Modifier.weight(1f)
                    )
                    FieldCapturePill(
                        label = "Price",
                        value = session.draft.priceText.takeIf { it.isNotBlank() }?.let { "${profile.currencySymbol}$it" },
                        detected = session.draft.parsedPrice != null,
                        modifier = Modifier.weight(1f)
                    )
                }

                val bannerText = cameraBindError ?: session.errorMessage ?: session.statusMessage
                AnimatedVisibility(
                    visible = !bannerText.isNullOrBlank(),
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    val isError = cameraBindError != null || session.errorMessage != null
                    Surface(
                        color = if (isError) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            Color.Black.copy(alpha = 0.62f)
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = bannerText.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isError) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                Color.White
                            },
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // Bottom Control Bar: Flash toggle, Always-active Shutter, and Done button
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.62f))
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val hasFlash = boundCamera?.cameraInfo?.hasFlashUnit() == true
                    IconButton(
                        onClick = {
                            val next = !torchEnabled
                            torchEnabled = next
                            boundCamera?.cameraControl?.enableTorch(next)
                        },
                        enabled = hasFlash,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("camera_flash_button")
                    ) {
                        Icon(
                            imageVector = if (torchEnabled) Icons.Filled.FlashOn else Icons.Filled.FlashOff,
                            contentDescription = stringResource(R.string.fuel_scan_flash_cd),
                            tint = if (hasFlash) Color.White else Color.White.copy(alpha = 0.35f)
                        )
                    }

                    // Tactile Shutter Button — always enabled for rapid multi-shot capture
                    Surface(
                        shape = CircleShape,
                        color = Color.White,
                        border = BorderStroke(4.dp, Color.White.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .semantics(mergeDescendants = true) {
                                contentDescription = shutterCd
                            }
                            .clickable(
                                role = Role.Button,
                                onClick = triggerShutter
                            )
                            .testTag("camera_shutter_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.PhotoCamera,
                                contentDescription = null,
                                tint = Color.Black,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }

                    Button(
                        onClick = onDone,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .semantics(mergeDescendants = true) {}
                            .testTag("camera_done_button")
                    ) {
                        Text(stringResource(R.string.fuel_scan_done))
                    }
                }
            }
        }
}

@Composable
private fun FieldCapturePill(
    label: String,
    value: String?,
    detected: Boolean,
    modifier: Modifier = Modifier
) {
    val container = if (detected) {
        CarLogThemeExtras.colors.positiveContainer
    } else {
        Color.White.copy(alpha = 0.14f)
    }
    val contentColor = if (detected) {
        CarLogThemeExtras.colors.onPositiveContainer
    } else {
        Color.White.copy(alpha = 0.85f)
    }

    Surface(
        color = container,
        shape = RoundedCornerShape(999.dp),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (detected) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
            }
            Text(
                text = value ?: label,
                style = TelemetryTextStyles.CompactBadge,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun prepareFrameBitmap(
    source: Bitmap,
    rotationDegrees: Int,
    maxEdgePx: Int
): Bitmap {
    val longest = max(source.width, source.height)
    val scaled = if (longest > maxEdgePx) {
        val ratio = maxEdgePx.toFloat() / longest.toFloat()
        val w = (source.width * ratio).roundToInt().coerceAtLeast(1)
        val h = (source.height * ratio).roundToInt().coerceAtLeast(1)
        Bitmap.createScaledBitmap(source, w, h, true).also {
            if (it !== source) source.recycle()
        }
    } else {
        source
    }

    if (rotationDegrees == 0) return scaled
    val matrix = Matrix().apply { postRotate(rotationDegrees.toFloat()) }
    return Bitmap.createBitmap(scaled, 0, 0, scaled.width, scaled.height, matrix, true).also {
        if (it !== scaled) scaled.recycle()
    }
}
