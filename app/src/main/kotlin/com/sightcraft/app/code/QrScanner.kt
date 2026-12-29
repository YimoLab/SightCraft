package com.sightcraft.app.code

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.ImageFormat
import android.hardware.Camera
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.util.AttributeSet
import android.util.Log
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.sightcraft.core.data.codec.QrCodeDecoder
import com.sightcraft.core.designsystem.component.ScIcon
import com.sightcraft.core.designsystem.component.ScIconButton
import com.sightcraft.core.designsystem.component.ScIconButtonVariant
import com.sightcraft.core.designsystem.icon.SightCraftIcons
import com.sightcraft.core.designsystem.theme.SightCraftTheme
import com.sightcraft.core.designsystem.theme.SightCraftType
import kotlin.math.abs

/**
 * 扫码预览 View（M3-05，D2）：平台 `android.hardware.Camera`（Camera1，API 26+ 仍可用，不引入 CameraX 等新 SDK）
 * + SurfaceView 预览 + 后台线程用 [QrCodeDecoder] 识别 NV21 预览帧的 Y 平面。
 *
 * - 只在用户点击「扫码」且已授予 CAMERA 后创建；随 Dialog 关闭而释放相机；
 * - 后置摄像头、NV21 预览、4:3 预览尺寸（约 1280×960，离屏二维码足够清晰且解码耗时可控）、连续对焦（支持时）；
 * - 每次识别失败后间隔 [FRAME_INTERVAL_MS] 再取下一帧，降低 CPU 占用；识别成功只回调一次 [onResult]。
 */
class QrScannerView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : SurfaceView(context, attrs), SurfaceHolder.Callback {

    var onResult: ((String) -> Unit)? = null
    var onError: ((String) -> Unit)? = null

    private val mainHandler = Handler(Looper.getMainLooper())
    private var camera: Camera? = null
    private var previewSize: Camera.Size? = null
    private var decodeThread: HandlerThread? = null
    private var decodeHandler: Handler? = null
    private var delivered = false
    private var released = false

    init {
        holder.addCallback(this)
        keepScreenOn = true
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        openCamera(holder)
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) = Unit

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        releaseCamera()
    }

    override fun onDetachedFromWindow() {
        releaseCamera()
        super.onDetachedFromWindow()
    }

    @SuppressLint("MissingPermission")
    private fun openCamera(holder: SurfaceHolder) {
        if (camera != null || released) return
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            onError?.invoke("未获得相机权限")
            return
        }
        val cam = try {
            Camera.open()
        } catch (e: Exception) {
            Log.w(TAG, "camera open failed", e)
            onError?.invoke("无法打开相机，请检查是否被其他应用占用后重试")
            return
        }
        try {
            val params = cam.parameters
            val size = choosePreviewSize(params.supportedPreviewSizes)
            params.setPreviewSize(size.width, size.height)
            params.previewFormat = ImageFormat.NV21
            val focusModes = params.supportedFocusModes
            if (focusModes?.contains(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE) == true) {
                params.focusMode = Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE
            }
            cam.parameters = params
            cam.setDisplayOrientation(displayOrientation())
            cam.setPreviewDisplay(holder)
            val thread = HandlerThread("SightCraftQrDecode").apply { start() }
            decodeThread = thread
            decodeHandler = Handler(thread.looper)
            previewSize = size
            camera = cam
            cam.setOneShotPreviewCallback { data, _ -> onPreviewFrame(data) }
            cam.startPreview()
            Log.i(TAG, "camera opened preview=${size.width}x${size.height} orientation=${displayOrientation()}")
        } catch (e: Exception) {
            Log.w(TAG, "camera setup failed", e)
            runCatching { cam.release() }
            camera = null
            onError?.invoke("相机预览启动失败，请稍后重试")
        }
    }

    private fun onPreviewFrame(data: ByteArray?) {
        if (delivered || released) return
        val size = previewSize ?: return
        val handler = decodeHandler ?: return
        if (data == null || data.size < size.width * size.height) return
        // NV21：前 width×height 字节是 Y（亮度）平面；QR 定位不受画面旋转影响，无需转正
        val luminance = data.copyOfRange(0, size.width * size.height)
        handler.post {
            if (delivered || released) return@post
            val text = QrCodeDecoder.decodeLuminance(luminance, size.width, size.height, size.width)
            mainHandler.post {
                if (released) return@post
                if (text != null) {
                    if (!delivered) {
                        delivered = true
                        Log.i(TAG, "qr decoded length=${text.length}")
                        onResult?.invoke(text)
                    }
                } else {
                    mainHandler.postDelayed({
                        if (!delivered && !released) {
                            runCatching { camera?.setOneShotPreviewCallback { d, _ -> onPreviewFrame(d) } }
                        }
                    }, FRAME_INTERVAL_MS)
                }
            }
        }
    }

    private fun releaseCamera() {
        if (released && camera == null && decodeThread == null) return
        released = true
        mainHandler.removeCallbacksAndMessages(null)
        decodeHandler?.removeCallbacksAndMessages(null)
        decodeThread?.let { runCatching { it.quitSafely() } }
        decodeHandler = null
        decodeThread = null
        val cam = camera ?: return
        camera = null
        runCatching { cam.setPreviewCallback(null) }
        runCatching { cam.stopPreview() }
        runCatching { cam.release() }
        Log.i(TAG, "camera released")
    }

    private fun choosePreviewSize(sizes: List<Camera.Size>): Camera.Size {
        val landscape = sizes.filter { it.width >= it.height && it.width in 640..1920 }
        val candidates = landscape.ifEmpty { sizes }
        val targetRatio = 4f / 3f
        return candidates.minByOrNull { size ->
            val ratio = size.width.toFloat() / size.height.coerceAtLeast(1)
            abs(ratio - targetRatio) * 10f + abs(size.width - TARGET_PREVIEW_WIDTH) / 2560f
        } ?: sizes.first()
    }

    private fun displayOrientation(): Int {
        @Suppress("DEPRECATION")
        val rotation = (context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager)?.defaultDisplay?.rotation
            ?: Surface.ROTATION_0
        val degrees = when (rotation) {
            Surface.ROTATION_90 -> 90
            Surface.ROTATION_180 -> 180
            Surface.ROTATION_270 -> 270
            else -> 0
        }
        val info = Camera.CameraInfo()
        val cameraId = 0
        runCatching { Camera.getCameraInfo(cameraId, info) }
        return if (info.facing == Camera.CameraInfo.CAMERA_FACING_FRONT) {
            (360 - (info.orientation + degrees) % 360) % 360
        } else {
            (info.orientation - degrees + 360) % 360
        }
    }

    companion object {
        private const val TAG = "SightCraftQrScan"
        private const val TARGET_PREVIEW_WIDTH = 1280
        private const val FRAME_INTERVAL_MS = 120L
    }
}

/**
 * 扫码导入弹层（M3-05）：全屏相机预览 + 取景框 + 说明；识别成功回调 [onScanned]，相机错误回调 [onError]。
 * 关闭 / 返回即释放相机（[QrScannerView] 随 Dialog 一起销毁）。
 */
@Composable
fun QrScannerDialog(
    onDismiss: () -> Unit,
    onScanned: (String) -> Unit,
    onScanError: (String) -> Unit,
) {
    val colors = SightCraftTheme.colors
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnClickOutside = false,
        ),
    ) {
        Box(modifier = Modifier.fillMaxSize().background(ComposeColor.Black)) {
            AndroidView(
                factory = { ctx ->
                    QrScannerView(ctx).apply {
                        onResult = { text -> onScanned(text) }
                        onError = { message -> onScanError(message) }
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
            // 取景框（居中正方形，仅装饰；二维码不在框内也能识别）
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(248.dp)
                    .border(2.dp, colors.accent, RoundedCornerShape(22.dp)),
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ScIconButton(
                        icon = SightCraftIcons.X,
                        contentDescription = "关闭扫码",
                        onClick = onDismiss,
                        variant = ScIconButtonVariant.Glass,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(text = "扫码导入", style = SightCraftType.topBarTitle, color = ComposeColor.White)
                }
                Spacer(Modifier.weight(1f))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .padding(bottom = 36.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(ComposeColor(0xCC0A101A))
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = "对准好友的准星码，识别后自动填入并预览",
                            style = SightCraftType.caption.copy(fontSize = 13.sp),
                            color = ComposeColor.White,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}
