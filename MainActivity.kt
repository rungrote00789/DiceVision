package com.example.dicevision

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.Rect
import android.graphics.YuvImage
import android.os.Bundle
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import org.opencv.android.OpenCVLoader
import org.opencv.android.Utils
import org.opencv.core.Core
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint
import org.opencv.core.Rect as CvRect
import org.opencv.core.Scalar
import org.opencv.imgproc.Imgproc
import java.io.ByteArrayOutputStream
import java.util.concurrent.Executors
import kotlin.math.max
import kotlin.math.min

class MainActivity : AppCompatActivity() {
    private lateinit var previewView: PreviewView
    private lateinit var status: TextView
    private lateinit var result: TextView
    private val cameraExecutor = Executors.newSingleThreadExecutor()
    private val requestCode = 41
    private var lastSignature = ""
    private var stableFrames = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildScreen()
        if (!OpenCVLoader.initLocal()) {
            status.text = "โหลดระบบประมวลผลภาพไม่สำเร็จ"
            return
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            startCamera()
        } else {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.CAMERA), requestCode)
        }
    }

    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 24, 20, 18)
            setBackgroundColor(android.graphics.Color.rgb(8, 13, 24))
        }
        val heading = TextView(this).apply {
            text = "DICE VISION 3D"
            textSize = 25f
            setTextColor(android.graphics.Color.WHITE)
            gravity = Gravity.CENTER
        }
        status = TextView(this).apply {
            text = "กำลังเตรียมกล้องและระบบอ่านแต้ม…"
            textSize = 14f
            setTextColor(android.graphics.Color.rgb(56, 189, 248))
            gravity = Gravity.CENTER
            setPadding(0, 10, 0, 10)
        }
        previewView = PreviewView(this).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
        result = TextView(this).apply {
            text = "ลูกที่ 1: —     ลูกที่ 2: —     ลูกที่ 3: —\nผลรวม: —"
            textSize = 20f
            setTextColor(android.graphics.Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(8, 18, 8, 18)
        }
        val note = TextView(this).apply {
            text = "วางลูกเต๋าสีแดง 1–3 ลูกในบริเวณกลางภาพ ให้เห็นหน้าลูกเต๋าชัดและมีแสงสว่าง\nระบบจะแสดงผลเมื่ออ่านแต้มได้ต่อเนื่องเท่านั้น"
            textSize = 12f
            setTextColor(android.graphics.Color.LTGRAY)
            gravity = Gravity.CENTER
        }
        root.addView(heading)
        root.addView(status)
        root.addView(previewView, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(result)
        root.addView(note)
        setContentView(root)
    }

    private fun startCamera() {
        val providerFuture = ProcessCameraProvider.getInstance(this)
        providerFuture.addListener({
            val provider = providerFuture.get()
            val preview = Preview.Builder().build().also {
                it.setSurfaceProvider(previewView.surfaceProvider)
            }
            val analysis = ImageAnalysis.Builder()
                .setTargetResolution(android.util.Size(640, 480))
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
            analysis.setAnalyzer(cameraExecutor) { image ->
                try {
                    val bitmap = image.toBitmap()
                    val rotated = rotate(bitmap, image.imageInfo.rotationDegrees)
                    val values = detectDice(rotated)
                    val signature = values.joinToString(",")
                    if (signature.isNotEmpty() && signature == lastSignature) stableFrames++ else stableFrames = 1
                    lastSignature = signature
                    runOnUiThread {
                        if (values.isNotEmpty() && stableFrames >= 3) {
                            val shown = values.take(3)
                            val padded = (shown + listOf(null, null, null)).take(3)
                            result.text = "ลูกที่ 1: ${padded[0] ?: "—"}    ลูกที่ 2: ${padded[1] ?: "—"}    ลูกที่ 3: ${padded[2] ?: "—"}\nผลรวม: ${shown.sum()}"
                            status.text = "อ่านแต้มได้ ${shown.size} ลูก"
                        } else {
                            result.text = "ลูกที่ 1: —     ลูกที่ 2: —     ลูกที่ 3: —\nผลรวม: —"
                            status.text = if (values.isEmpty()) "กำลังค้นหาลูกเต๋าสีแดงในภาพ…" else "กำลังยืนยันผลอ่านแต้ม…"
                        }
                    }
                    if (rotated !== bitmap) rotated.recycle()
                    if (!bitmap.isRecycled) bitmap.recycle()
                } catch (_: Exception) {
                    runOnUiThread { status.text = "อ่านภาพไม่สำเร็จ กำลังลองใหม่…" }
                } finally {
                    image.close()
                }
            }
            try {
                provider.unbindAll()
                provider.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
                status.text = "กล้องพร้อม — วางลูกเต๋าในบริเวณกลางภาพ"
            } catch (e: Exception) {
                status.text = "เปิดกล้องไม่สำเร็จ: ${e.localizedMessage}"
            }
        }, ContextCompat.getMainExecutor(this))
    }

    // Prototype heuristic: detects red regions and counts bright white pip blobs.
    // It is not a trained model; lighting, reflections, and occlusion can affect accuracy.
    private fun detectDice(bitmap: Bitmap): List<Int> {
        val src = Mat()
        Utils.bitmapToMat(bitmap, src)
        val rgb = Mat()
        val hsv = Mat()
        Imgproc.cvtColor(src, rgb, Imgproc.COLOR_RGBA2RGB)
        Imgproc.cvtColor(rgb, hsv, Imgproc.COLOR_RGB2HSV)

        val x0 = (src.cols() * 0.16).toInt()
        val y0 = (src.rows() * 0.22).toInt()
        val rw = max(1, (src.cols() * 0.68).toInt())
        val rh = max(1, (src.rows() * 0.72).toInt())
        val roi = hsv.submat(CvRect(x0, y0, min(rw, src.cols() - x0), min(rh, src.rows() - y0)))
        val lowRed1 = Mat()
        val lowRed2 = Mat()
        Core.inRange(roi, Scalar(0.0, 75.0, 35.0), Scalar(13.0, 255.0, 255.0), lowRed1)
        Core.inRange(roi, Scalar(165.0, 75.0, 35.0), Scalar(180.0, 255.0, 255.0), lowRed2)
        val red = Mat()
        Core.bitwise_or(lowRed1, lowRed2, red)
        val kernel = Imgproc.getStructuringElement(Imgproc.MORPH_ELLIPSE, org.opencv.core.Size(5.0, 5.0))
        Imgproc.morphologyEx(red, red, Imgproc.MORPH_CLOSE, kernel)
        Imgproc.morphologyEx(red, red, Imgproc.MORPH_OPEN, kernel)

        val contours = ArrayList<MatOfPoint>()
        val hierarchy = Mat()
        Imgproc.findContours(red, contours, hierarchy, Imgproc.RETR_EXTERNAL, Imgproc.CHAIN_APPROX_SIMPLE)
        val minArea = max(90.0, (roi.cols() * roi.rows()) * 0.00035)
        val candidates = contours.mapNotNull { contour ->
            val area = Imgproc.contourArea(contour)
            if (area < minArea) null else {
                val rect = Imgproc.boundingRect(contour)
                val aspect = rect.width.toDouble() / max(1, rect.height)
                if (aspect < 0.48 || aspect > 1.9) null else rect to area
            }
        }.sortedByDescending { it.second }.take(3).sortedBy { it.first.x }

        val found = ArrayList<Int>()
        for ((rect, _) in candidates) {
            val padX = max(2, (rect.width * 0.12).toInt())
            val padY = max(2, (rect.height * 0.12).toInt())
            val left = max(0, rect.x - padX)
            val top = max(0, rect.y - padY)
            val right = min(roi.cols(), rect.x + rect.width + padX)
            val bottom = min(roi.rows(), rect.y + rect.height + padY)
            val die = roi.submat(CvRect(left, top, right - left, bottom - top))
            val white = Mat()
            Core.inRange(die, Scalar(0.0, 0.0, 155.0), Scalar(180.0, 105.0, 255.0), white)
            val pipContours = ArrayList<MatOfPoint>()
            val pipHierarchy = Mat()
            Imgproc.findContours(white, pipContours, pipHierarchy, Imgproc.RETR_EXTERNAL, Imgproc.CHAIN_APPROX_SIMPLE)
            val dieArea = (right - left) * (bottom - top).toDouble()
            val pipCount = pipContours.count { contour ->
                val area = Imgproc.contourArea(contour)
                val bounds = Imgproc.boundingRect(contour)
                val ratio = bounds.width.toDouble() / max(1, bounds.height)
                area >= dieArea * 0.002 && area <= dieArea * 0.12 && ratio in 0.55..1.8
            }
            if (pipCount in 1..6) found.add(pipCount)
            pipContours.forEach { it.release() }
            pipHierarchy.release()
            die.release()
            white.release()
        }
        contours.forEach { it.release() }
        hierarchy.release()
        src.release(); rgb.release(); hsv.release(); roi.release()
        lowRed1.release(); lowRed2.release(); red.release(); kernel.release()
        return found.take(3)
    }

    private fun ImageProxy.toBitmap(): Bitmap {
        val y = planes[0]
        val u = planes[1]
        val v = planes[2]
        val w = width
        val h = height
        val nv21 = ByteArray(w * h + w * h / 2)
        var pos = 0
        for (row in 0 until h) {
            val rowStart = row * y.rowStride
            for (col in 0 until w) nv21[pos++] = y.buffer.get(rowStart + col * y.pixelStride)
        }
        for (row in 0 until h / 2) {
            for (col in 0 until w / 2) {
                nv21[pos++] = v.buffer.get(row * v.rowStride + col * v.pixelStride)
                nv21[pos++] = u.buffer.get(row * u.rowStride + col * u.pixelStride)
            }
        }
        val output = ByteArrayOutputStream()
        YuvImage(nv21, android.graphics.ImageFormat.NV21, w, h, null)
            .compressToJpeg(Rect(0, 0, w, h), 75, output)
        val bytes = output.toByteArray()
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            ?: throw IllegalStateException("แปลงภาพจากกล้องไม่สำเร็จ")
    }

    private fun rotate(bitmap: Bitmap, degrees: Int): Bitmap {
        if (degrees == 0) return bitmap
        val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == this.requestCode && grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            startCamera()
        } else {
            status.text = "ต้องอนุญาตใช้กล้องเพื่อเริ่มต้น"
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        cameraExecutor.shutdown()
    }
}
