package com.abdo.manhwa.ui.common

import android.graphics.Matrix
import android.graphics.RenderEffect
import android.graphics.Shader
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.abdo.manhwa.ui.theme.Appearance

@Composable
fun AppBackground(modifier: Modifier = Modifier) {
    val uri = Appearance.videoUri
    if (uri == null) {
        AnimatedBackdrop(modifier)
        return
    }
    val mode = Appearance.videoMode // 0 زجاج داكن، 1 زجاج فاتح، 2 كما هو
    val owner = LocalLifecycleOwner.current
    Box(modifier.background(Color.Black)) {
        key(uri) {
            var player by remember { mutableStateOf<MediaPlayer?>(null) }
            DisposableEffect(owner) {
                val observer = LifecycleEventObserver { _, e ->
                    if (e == Lifecycle.Event.ON_STOP) runCatching { player?.pause() }
                    if (e == Lifecycle.Event.ON_START) runCatching { player?.start() }
                }
                owner.lifecycle.addObserver(observer)
                onDispose { owner.lifecycle.removeObserver(observer) }
            }
            AndroidView(
                modifier = Modifier.matchParentSize(),
                factory = { context ->
                    TextureView(context).apply {
                        surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                            override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
                                val mp = MediaPlayer()
                                runCatching {
                                    mp.setDataSource(context, Uri.parse(uri))
                                    mp.setSurface(Surface(st))
                                    mp.isLooping = true
                                    mp.setVolume(0f, 0f)
                                    mp.setOnVideoSizeChangedListener { _, vw, vh ->
                                        if (vw > 0 && vh > 0 && width > 0 && height > 0) {
                                            // ملء الشاشة مع قص الزائد دون تمطيط
                                            val s = maxOf(width / vw.toFloat(), height / vh.toFloat())
                                            setTransform(Matrix().apply {
                                                setScale(vw * s / width, vh * s / height, width / 2f, height / 2f)
                                            })
                                        }
                                    }
                                    mp.setOnPreparedListener { it.start() }
                                    mp.prepareAsync()
                                    player = mp
                                }.onFailure { mp.release() }
                            }
                            override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) {}
                            override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}
                            override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                                player?.release()
                                player = null
                                return true
                            }
                        }
                    }
                },
                update = { view ->
                    if (Build.VERSION.SDK_INT >= 31) {
                        view.setRenderEffect(
                            if (mode == 2) null
                            else RenderEffect.createBlurEffect(30f, 30f, Shader.TileMode.CLAMP)
                        )
                    }
                }
            )
        }
        if (mode != 2) Box(
            Modifier.matchParentSize().background(
                if (mode == 0) Color.Black.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.22f)
            )
        )
    }
}
