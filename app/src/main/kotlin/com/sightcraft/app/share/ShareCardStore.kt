package com.sightcraft.app.share

import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

/**
 * 分享卡片的保存与系统分享（M3-07，FR-08-01）。
 *
 * 权限红线（AC-10「无存储 / 媒体权限」）：
 * - Android 10+（API 29+）：通过 `MediaStore` 写入本应用自己创建的图片（`Pictures/SightCraft`），
 *   系统不要求任何存储 / 媒体权限，也不需要 `requestLegacyExternalStorage`；
 * - Android 8–9（API 26–28）：不申请 `WRITE_EXTERNAL_STORAGE`，改存到应用专属外部目录
 *   `Android/data/<包名>/files/Pictures/SightCraft`（卸载随应用清理，其它应用可经系统文件管理器访问）；
 * - 系统分享：写入 `cacheDir/share/`，经 `FileProvider`（`${applicationId}.fileprovider`，仅暴露该子目录）授权只读 URI，
 *   全程不落公共存储、不申请权限。
 */
object ShareCardStore {

    const val MIME_PNG = "image/png"

    /** 相册内的子目录（Pictures 下）。 */
    const val GALLERY_SUBDIR = "SightCraft"

    /** 保存结果。 */
    sealed interface SaveResult {
        /** @property location 面向用户的保存位置描述 */
        data class Saved(val location: String, val inGallery: Boolean) : SaveResult
        data class Failed(val message: String) : SaveResult
    }

    /** 生成安全的 PNG 文件名（去除路径分隔符等非法字符，限制长度）。 */
    fun fileName(presetName: String, timestampMs: Long = System.currentTimeMillis()): String {
        val safe = presetName
            .replace(Regex("[\\\\/:*?\"<>|\\s]+"), "_")
            .trim('_')
            .ifEmpty { "reticle" }
            .take(24)
        return "SightCraft_${safe}_$timestampMs.png"
    }

    /**
     * 保存 PNG 到相册（API 29+ 走 MediaStore；API 26–28 存到应用专属图片目录）。
     * 需在后台线程调用（磁盘 IO）。
     */
    fun saveToGallery(context: Context, bitmap: Bitmap, fileName: String): SaveResult {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                saveViaMediaStore(context, bitmap, fileName)
            } else {
                saveToAppPictures(context, bitmap, fileName)
            }
        } catch (e: Exception) {
            SaveResult.Failed("保存失败：${e.message ?: "未知错误"}")
        }
    }

    private fun saveViaMediaStore(context: Context, bitmap: Bitmap, fileName: String): SaveResult {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, MIME_PNG)
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/$GALLERY_SUBDIR")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val uri = resolver.insert(collection, values)
            ?: return SaveResult.Failed("保存失败：系统相册不可写")
        val written = try {
            resolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            } ?: false
        } catch (e: Exception) {
            false
        }
        if (!written) {
            runCatching { resolver.delete(uri, null, null) }
            return SaveResult.Failed("保存失败：写入图片时出错")
        }
        val done = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
        resolver.update(uri, done, null, null)
        return SaveResult.Saved("相册 / Pictures/$GALLERY_SUBDIR/$fileName", inGallery = true)
    }

    private fun saveToAppPictures(context: Context, bitmap: Bitmap, fileName: String): SaveResult {
        val base = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: context.filesDir
        val dir = File(base, GALLERY_SUBDIR).apply { if (!exists()) mkdirs() }
        val file = File(dir, fileName)
        FileOutputStream(file).use { out ->
            if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                return SaveResult.Failed("保存失败：写入图片时出错")
            }
        }
        return SaveResult.Saved("应用相册目录 / ${file.absolutePath}", inGallery = false)
    }

    /**
     * 写入系统分享用的缓存文件（`cacheDir/share/<fileName>`），并清理旧图避免缓存膨胀。
     * 需在后台线程调用（磁盘 IO）。
     */
    fun writeShareFile(context: Context, bitmap: Bitmap, fileName: String): File {
        val dir = File(context.cacheDir, "share").apply { if (!exists()) mkdirs() }
        dir.listFiles()?.forEach { old -> if (old.name != fileName) old.delete() }
        val file = File(dir, fileName)
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        return file
    }

    /** 构造带只读 URI 授权的系统分享选择器（`ACTION_SEND` + `FileProvider`）。 */
    fun shareIntent(context: Context, file: File): Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = MIME_PNG
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, "准星工坊 SightCraft 准星分享")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            clipData = ClipData.newRawUri("SightCraft", uri)
        }
        return Intent.createChooser(send, "分享准星卡片").apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
