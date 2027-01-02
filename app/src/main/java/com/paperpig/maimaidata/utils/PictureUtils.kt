package com.paperpig.maimaidata.utils

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.core.content.FileProvider
import com.paperpig.maimaidata.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

object PictureUtils {
    private const val IMAGE_ROOT_DIR = "maimaidata_image"
    private const val COVER_SUB_DIR = "cover"

    private const val SHARED_IMAGE_FILENAME = "shared_images.png"

    val imagePath = "${Environment.DIRECTORY_PICTURES}/$IMAGE_ROOT_DIR/"
    val coverPath = "$imagePath$COVER_SUB_DIR/"


    suspend fun savePicture(context: Context, bitmap: Bitmap, filePath: String, fileName: String) {
        withContext(Dispatchers.IO) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val imageCollection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI

                //检查是否已存在相同路径和文件名的图片
                val selection =
                    "${MediaStore.MediaColumns.RELATIVE_PATH}=? AND ${MediaStore.MediaColumns.DISPLAY_NAME}=?"
                val selectionArgs = arrayOf(filePath, "${fileName}.png")

                val cursor = context.contentResolver.query(
                    imageCollection,
                    arrayOf(MediaStore.MediaColumns._ID),
                    selection,
                    selectionArgs,
                    null
                )

                val fileExists = cursor?.use { it.moveToFirst() } == true

                if (fileExists) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(
                            context,
                            context.getString(R.string.file_saved_to_path, filePath),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                    return@withContext
                }

                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.RELATIVE_PATH, filePath)
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, "image/png")
                }
                val uri = context.contentResolver.insert(imageCollection, values)
                if (uri == null) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(
                            context, R.string.image_generation_error, Toast.LENGTH_SHORT
                        ).show()
                    }
                    return@withContext
                }

                try {
                    val outputStream = context.contentResolver.openOutputStream(uri)
                        ?: throw IOException("Could not open MediaStore output stream")
                    outputStream.use { out ->
                        if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                            throw IOException("Could not encode PNG")
                        }
                        out.flush()
                    }
                    withContext(Dispatchers.Main) {
                        Toast.makeText(
                            context,
                            context.getString(R.string.file_saved_to_path, filePath),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                    runCatching { context.contentResolver.delete(uri, null, null) }
                    withContext(Dispatchers.Main) {
                        Toast.makeText(
                            context, R.string.image_generation_error, Toast.LENGTH_SHORT
                        ).show()
                    }
                }


            } else {
                val outputDir = Environment.getExternalStoragePublicDirectory(filePath)
                val imageFile = File(
                    outputDir, "${fileName}.png"
                )
                if (!outputDir.exists()) outputDir.mkdirs()
                try {
                    FileOutputStream(imageFile).use { out ->
                        if (!bitmap.compress(Bitmap.CompressFormat.PNG, 90, out)) {
                            throw IOException("Could not encode PNG")
                        }
                        out.flush()
                    }
                    MediaScannerConnection.scanFile(
                        context, arrayOf(imageFile.path), null, null
                    )
                    withContext(Dispatchers.Main) {
                        Toast.makeText(
                            context,
                            context.getString(R.string.file_saved_to_path, filePath),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                    withContext(Dispatchers.Main) {
                        Toast.makeText(
                            context, R.string.image_generation_error, Toast.LENGTH_SHORT
                        ).show()
                    }
                }

            }
        }
    }

    fun shareImage(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        shareImage(context, uri)
    }

    fun shareImage(context: Context, uri: Uri) {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri(null, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            context.startActivity(Intent.createChooser(shareIntent, context.getString(R.string.share_cover)))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, R.string.image_generation_error, Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * 生成用于分享或预览的临时图片。传入前缀时使用独立缓存文件，避免覆盖已有图片。
     */
    suspend fun saveCacheBitmap(context: Context, bitmap: Bitmap, previewPrefix: String? = null): File? {
        return withContext(Dispatchers.IO) {
            var previewFile: File? = null
            try {
                val cachePath = if (previewPrefix != null) {
                    val previewDir = File(context.cacheDir, "image_previews")
                    previewDir.mkdirs()
                    File.createTempFile(previewPrefix, ".png", previewDir).also { previewFile = it }
                } else {
                    File(context.externalCacheDir, SHARED_IMAGE_FILENAME)
                }
                FileOutputStream(cachePath).use { out ->
                    if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                        throw IOException("Could not encode PNG")
                    }
                }
                cachePath
            } catch (e: IOException) {
                previewFile?.delete()
                e.printStackTrace()
                null
            }
        }
    }
}