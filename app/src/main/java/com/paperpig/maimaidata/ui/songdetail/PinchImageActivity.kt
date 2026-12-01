package com.paperpig.maimaidata.ui.songdetail

import android.content.Context
import android.content.Intent
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.load.DataSource
import com.bumptech.glide.load.engine.GlideException
import com.bumptech.glide.request.RequestListener
import com.bumptech.glide.request.target.Target
import com.paperpig.maimaidata.R
import com.paperpig.maimaidata.databinding.ActivityPinchImageBinding
import com.paperpig.maimaidata.glide.GlideApp
import com.paperpig.maimaidata.network.MaimaiDataClient
import com.paperpig.maimaidata.network.lxns.LxnsClient
import com.paperpig.maimaidata.ui.BaseActivity
import com.paperpig.maimaidata.utils.PermissionHelper
import com.paperpig.maimaidata.utils.PictureUtils
import com.paperpig.maimaidata.utils.applyBottomSystemBarsMargin
import com.paperpig.maimaidata.utils.setDebouncedClickListener
import kotlinx.coroutines.launch
import java.io.File

class PinchImageActivity : BaseActivity<ActivityPinchImageBinding>() {

    override val lightNavigationBar: Boolean = false
    override val lightStatusBar: Boolean = false

    private lateinit var permissionHelper: PermissionHelper

    private var imageDrawable: Drawable? = null

    val requestPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
            permissionHelper.onRequestPermissionsResult(result)
        }

    companion object {
        const val IMAGE_URL = "url"
        const val COVER_ID = "id"
        private const val PREVIEW_NAME = "preview_name"

        fun actionStart(context: Context, url: String, id: String, bundle: Bundle) {
            val intent = Intent(context, PinchImageActivity::class.java).apply {
                putExtra(IMAGE_URL, url)
                putExtra(COVER_ID, id)
            }
            context.startActivity(intent, bundle)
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

    override fun inflateBinding() = ActivityPinchImageBinding.inflate(layoutInflater)

    override fun onApplyCustomEdgeToEdgeInsets() {
        binding.saveCoverBtn.applyBottomSystemBarsMargin()
        binding.shareCoverBtn.applyBottomSystemBarsMargin(includeHorizontal = false)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        permissionHelper = PermissionHelper.with(this)

        val previewUri = intent.data
        val largeImageId = intent.getStringExtra(COVER_ID)?.padStart(5, '0')
        val fileName = intent.getStringExtra(PREVIEW_NAME) ?: largeImageId

        // B50 使用原图尺寸和软件位图，便于缩放查看和保存原始分辨率。
        if (previewUri != null) {
            GlideApp.with(this)
                .load(previewUri)
                .override(Target.SIZE_ORIGINAL)
                .disallowHardwareConfig()
                .addListener(imageLoadListener(R.string.best50_preview_load_error))
                .into(binding.pinchImageView)
        } else {
            loadCover(largeImageId, intent.getStringExtra(IMAGE_URL))
        }

        //图片保存
        binding.saveCoverBtn.setDebouncedClickListener {
            val drawable = imageDrawable ?: return@setDebouncedClickListener
            val name = fileName ?: return@setDebouncedClickListener
            permissionHelper.registerLauncher(requestPermissionLauncher)
                .checkStoragePermission(object : PermissionHelper.PermissionCallback {
                    override fun onAllGranted() {
                        lifecycleScope.launch {
                            // B50 保留原图，曲绘继续按原有尺寸及目录保存。
                            val bitmap = if (previewUri != null) {
                                (drawable as? BitmapDrawable)?.bitmap ?: drawable.toBitmap()
                            } else {
                                drawable.toBitmap(400, 400)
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
        //图片分享
        binding.shareCoverBtn.setDebouncedClickListener {
            val drawable = imageDrawable ?: return@setDebouncedClickListener
            lifecycleScope.launch {
                // B50 可直接分享缓存中的原图，曲绘需要先生成分享文件。
                val uri = previewUri ?: PictureUtils.saveCacheBitmap(
                    this@PinchImageActivity, drawable.toBitmap(400, 400)
                )?.let { file ->
                    FileProvider.getUriForFile(this@PinchImageActivity, "${packageName}.fileprovider", file)
                } ?: return@launch
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "image/*"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                startActivity(Intent.createChooser(shareIntent, getString(R.string.share_cover)))
            }
        }

        binding.pinchImageView.setOnClickListener {
            finishAfterTransition()
        }
    }

    /** 加载歌曲曲绘，保留缩略图和备用图源。 */
    private fun loadCover(largeImageId: String?, thumbnailUrl: String?) {
        val largeCoverUrl = "${MaimaiDataClient.DIVING_FISH_COVER_URL}$largeImageId.png"
        // 落雪曲绘按基础曲目 ID 查找，标准、DX 和宴会场共用曲绘编号。
        val lxnsCoverId = largeImageId?.toIntOrNull()?.rem(10000)
        val lxnsCoverUrl = lxnsCoverId?.let { "${LxnsClient.COVER_URL}$it.png" }

        // 水鱼大图加载失败后再请求落雪，避免备用请求和失败提示提前触发。
        val glide = GlideApp.with(this)
        val thumbnail = glide.load(thumbnailUrl)
        glide
            .load(largeCoverUrl)
            .thumbnail(thumbnail)
            .addListener(imageLoadListener())
            .error(
                glide.load(lxnsCoverUrl)
                    // 回退时继续用缩略图预览，避免切换图源时清空画面。
                    .thumbnail(thumbnail)
                    .addListener(imageLoadListener(R.string.download_cover_error))
            )
            .into(binding.pinchImageView)
    }

    /**
     * 记录已加载的大图以供保存和分享，并按需提示最终加载失败。
     */
    private fun imageLoadListener(errorMessage: Int? = null): RequestListener<Drawable> {
        return object : RequestListener<Drawable> {
            override fun onLoadFailed(
                e: GlideException?,
                model: Any?,
                target: Target<Drawable?>?,
                isFirstResource: Boolean
            ): Boolean {
                if (errorMessage != null) {
                    Toast.makeText(
                        this@PinchImageActivity,
                        errorMessage,
                        Toast.LENGTH_SHORT
                    ).show()
                }
                return false
            }

            override fun onResourceReady(
                resource: Drawable?,
                model: Any?,
                target: Target<Drawable?>?,
                dataSource: DataSource?,
                isFirstResource: Boolean
            ): Boolean {
                //加载完成显示按钮
                binding.coverButtonGroup.visibility = View.VISIBLE
                imageDrawable = resource
                return false
            }
        }
    }


    override fun finishAfterTransition() {
        binding.pinchImageView.reset()
        super.finishAfterTransition()
    }

}