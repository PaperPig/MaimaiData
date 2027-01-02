package com.paperpig.maimaidata.ui.songdetail

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.request.target.CustomTarget
import com.bumptech.glide.request.target.Target
import com.bumptech.glide.request.transition.Transition
import com.paperpig.maimaidata.R
import com.paperpig.maimaidata.glide.GlideApp
import com.paperpig.maimaidata.network.MaimaiDataClient
import com.paperpig.maimaidata.network.lxns.LxnsClient
import com.paperpig.maimaidata.shared.imageviewer.CoverImageResolver
import com.paperpig.maimaidata.shared.imageviewer.ImageViewerScreen
import com.paperpig.maimaidata.shared.ui.LocalMaimaiImageRenderer
import com.paperpig.maimaidata.ui.compose.AndroidMaimaiImageRenderer
import com.paperpig.maimaidata.utils.PermissionHelper
import com.paperpig.maimaidata.utils.PictureUtils
import com.paperpig.maimaidata.utils.enableAppEdgeToEdge
import kotlinx.coroutines.launch
import java.io.File

class PinchImageActivity : AppCompatActivity() {

    private lateinit var permissionHelper: PermissionHelper

    private var displayPainter by mutableStateOf<Painter?>(null)
    private var showActionButtons by mutableStateOf(false)
    private var loadedBitmap: Bitmap? = null
    private var highResLoaded = false
    private var lastActionClickTime = 0L

    private val activeTargets = mutableListOf<CustomTarget<Bitmap>>()

    val requestPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
            permissionHelper.onRequestPermissionsResult(result)
        }

    companion object {
        const val IMAGE_URL = "url"
        const val COVER_ID = "id"
        private const val PREVIEW_NAME = "preview_name"
        private const val DEBOUNCE_MS = 500L

        fun actionStart(context: Context, url: String, id: String, bundle: Bundle? = null) {
            val intent = Intent(context, PinchImageActivity::class.java).apply {
                putExtra(IMAGE_URL, url)
                putExtra(COVER_ID, id)
            }
            if (bundle != null) {
                context.startActivity(intent, bundle)
            } else {
                context.startActivity(intent)
            }
        }

        /** 通过缓存图片的 URI 打开 B50 大图，让页面重建后也能重新加载。 */
        fun openPreview(context: Context, file: File, fileName: String) {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(context, PinchImageActivity::class.java).apply {
                data = uri
                putExtra(PREVIEW_NAME, fileName)
            }
            context.startActivity(intent)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableAppEdgeToEdge(
            lightNavigationBar = false,
            lightStatusBar = false
        )

        permissionHelper = PermissionHelper.with(this)

        val previewUri = intent.data
        val coverSpec = CoverImageResolver.resolveCoverSpec(
            rawId = intent.getStringExtra(COVER_ID),
            thumbnailUrl = intent.getStringExtra(IMAGE_URL),
            divingFishCoverBaseUrl = MaimaiDataClient.DIVING_FISH_COVER_URL,
            lxnsCoverBaseUrl = LxnsClient.COVER_URL
        )
        val fileName = intent.getStringExtra(PREVIEW_NAME) ?: coverSpec.fileName

        setContent {
            CompositionLocalProvider(LocalMaimaiImageRenderer provides AndroidMaimaiImageRenderer) {
                ImageViewerScreen(
                    imagePainter = displayPainter,
                    showActionButtons = showActionButtons,
                    onSaveClick = { handleSaveClick(previewUri, fileName) },
                    onShareClick = { handleShareClick(previewUri) },
                    onTapClose = { finish() }
                )
            }
        }

        if (previewUri != null) {
            loadPreview(previewUri)
        } else {
            loadCover(coverSpec.thumbnailUrl, coverSpec.largeCoverUrl, coverSpec.fallbackCoverUrl)
        }
    }

    override fun onDestroy() {
        displayPainter = null
        loadedBitmap = null
        val glide = GlideApp.with(applicationContext)
        activeTargets.forEach { glide.clear(it) }
        activeTargets.clear()
        super.onDestroy()
    }

    private fun isDebounced(): Boolean {
        val now = SystemClock.elapsedRealtime()
        if (now - lastActionClickTime < DEBOUNCE_MS) return true
        lastActionClickTime = now
        return false
    }

    private fun handleSaveClick(previewUri: Uri?, fileName: String?) {
        if (isDebounced()) return
        val sourceBitmap = loadedBitmap ?: return
        val name = fileName ?: return
        permissionHelper.registerLauncher(requestPermissionLauncher)
            .checkStoragePermission(object : PermissionHelper.PermissionCallback {
                override fun onAllGranted() {
                    lifecycleScope.launch {
                        // B50 保留原图，曲绘继续按原有尺寸及目录保存。
                        val bitmap = if (previewUri != null) {
                            sourceBitmap
                        } else {
                            Bitmap.createScaledBitmap(sourceBitmap, 400, 400, true)
                        }
                        val path = if (previewUri != null) PictureUtils.imagePath else PictureUtils.coverPath
                        PictureUtils.savePicture(this@PinchImageActivity, bitmap, path, name)
                    }
                }

                override fun onDenied(deniedPermissions: List<String>) {
                    Toast.makeText(
                        this@PinchImageActivity,
                        getString(R.string.storage_permission_denied),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            })
    }

    private fun handleShareClick(previewUri: Uri?) {
        if (isDebounced()) return
        val sourceBitmap = loadedBitmap ?: return
        lifecycleScope.launch {
            // B50 可直接分享缓存中的原图，曲绘需要先生成分享文件。
            val uri = previewUri ?: PictureUtils.saveCacheBitmap(
                this@PinchImageActivity,
                Bitmap.createScaledBitmap(sourceBitmap, 400, 400, true)
            )?.let { file ->
                FileProvider.getUriForFile(this@PinchImageActivity, "${packageName}.fileprovider", file)
            } ?: return@launch
            PictureUtils.shareImage(this@PinchImageActivity, uri)
        }
    }

    private fun loadPreview(previewUri: Uri) {
        val target = object : CustomTarget<Bitmap>() {
            override fun onResourceReady(resource: Bitmap, transition: Transition<in Bitmap>?) {
                highResLoaded = true
                loadedBitmap = resource
                displayPainter = BitmapPainter(resource.asImageBitmap())
                showActionButtons = true
            }

            override fun onLoadFailed(errorDrawable: Drawable?) {
                if (!isFinishing && !isDestroyed) {
                    Toast.makeText(
                        this@PinchImageActivity,
                        R.string.best50_preview_load_error,
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }

            override fun onLoadCleared(placeholder: Drawable?) {
                displayPainter = null
                loadedBitmap = null
            }
        }
        activeTargets.add(target)
        GlideApp.with(applicationContext)
            .asBitmap()
            .load(previewUri)
            .override(Target.SIZE_ORIGINAL)
            .disallowHardwareConfig()
            .into(target)
    }

    private fun loadCover(thumbnailUrl: String?, largeCoverUrl: String, fallbackCoverUrl: String?) {
        val glide = GlideApp.with(applicationContext)

        if (thumbnailUrl != null) {
            val thumbnailTarget = object : CustomTarget<Bitmap>() {
                override fun onResourceReady(resource: Bitmap, transition: Transition<in Bitmap>?) {
                    if (!highResLoaded) {
                        displayPainter = BitmapPainter(resource.asImageBitmap())
                    }
                }

                override fun onLoadCleared(placeholder: Drawable?) {
                    if (!highResLoaded) {
                        displayPainter = null
                    }
                }
            }
            activeTargets.add(thumbnailTarget)
            glide.asBitmap().load(thumbnailUrl).into(thumbnailTarget)
        }

        val largeTarget = object : CustomTarget<Bitmap>() {
            override fun onResourceReady(resource: Bitmap, transition: Transition<in Bitmap>?) {
                highResLoaded = true
                loadedBitmap = resource
                displayPainter = BitmapPainter(resource.asImageBitmap())
                showActionButtons = true
            }

            override fun onLoadFailed(errorDrawable: Drawable?) {
                if (fallbackCoverUrl != null) {
                    loadFallbackCover(fallbackCoverUrl)
                } else {
                    showCoverError()
                }
            }

            override fun onLoadCleared(placeholder: Drawable?) {
                displayPainter = null
                loadedBitmap = null
            }
        }
        activeTargets.add(largeTarget)
        glide.asBitmap().load(largeCoverUrl).into(largeTarget)
    }

    private fun loadFallbackCover(fallbackCoverUrl: String) {
        val fallbackTarget = object : CustomTarget<Bitmap>() {
            override fun onResourceReady(resource: Bitmap, transition: Transition<in Bitmap>?) {
                highResLoaded = true
                loadedBitmap = resource
                displayPainter = BitmapPainter(resource.asImageBitmap())
                showActionButtons = true
            }

            override fun onLoadFailed(errorDrawable: Drawable?) {
                showCoverError()
            }

            override fun onLoadCleared(placeholder: Drawable?) {
                displayPainter = null
                loadedBitmap = null
            }
        }
        activeTargets.add(fallbackTarget)
        GlideApp.with(applicationContext).asBitmap().load(fallbackCoverUrl).into(fallbackTarget)
    }

    private fun showCoverError() {
        if (!isFinishing && !isDestroyed) {
            Toast.makeText(
                this@PinchImageActivity,
                R.string.download_cover_error,
                Toast.LENGTH_SHORT
            ).show()
        }
    }
}
