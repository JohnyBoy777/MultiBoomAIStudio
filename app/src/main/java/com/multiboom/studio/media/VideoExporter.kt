package com.multiboom.studio.media

import android.content.ContentValues
import android.content.Context
import android.graphics.*
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.multiboom.studio.data.SceneEntity
import java.io.File
import java.nio.ByteBuffer
import kotlin.math.*

/**
 * Offline MVP: creates a silent H.264 MP4 storyboard from local scene art.
 * Zoom/pan are REAL rendered motion, not AI-synthesized character animation.
 * Encoding requires a hardware/software AVC encoder supporting flexible YUV420 input images.
 * Work must run off the UI thread.
 */
object VideoExporter {
    private const val FPS = 12
    private const val MAX_SECONDS = 90
    private const val MIME = "video/avc"

    fun export(context: Context, title: String, scenes: List<SceneEntity>, hd: Boolean,
               onProgress: (Int) -> Unit): Uri {
        require(scenes.isNotEmpty()) { "Нет сцен для экспорта" }
        val width = if (hd) 1280 else 640
        val height = if (hd) 720 else 360
        val ordered = scenes.sortedWith(compareBy<SceneEntity> { it.position }.thenBy { it.id })
        val duration = ordered.sumOf { it.durationSec.coerceIn(1,30) }
        require(duration <= MAX_SECONDS) { "Для локального экспорта ограничение $MAX_SECONDS секунд. Сократи сцены." }
        val scratch = File.createTempFile("multiboom_", ".mp4", context.cacheDir)
        try {
            encode(context, scratch, ordered, width, height, onProgress)
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, "MultiBoom_${System.currentTimeMillis()}.mp4")
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/MultiBoom")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("Не удалось создать видео в медиатеке")
            try {
                resolver.openOutputStream(uri)?.use { out -> scratch.inputStream().use { it.copyTo(out) } }
                    ?: error("Нет доступа к файлу экспорта")
                resolver.update(uri, ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }, null, null)
            } catch (e: Exception) { resolver.delete(uri, null, null); throw e }
            onProgress(100)
            return uri
        } finally { scratch.delete() }
    }

    private fun encode(context: Context, file: File, scenes: List<SceneEntity>, width: Int, height: Int,
                       progress: (Int) -> Unit) {
        val format = MediaFormat.createVideoFormat(MIME, width, height).apply {
            setInteger(MediaFormat.KEY_BIT_RATE, if (width > 640) 3_800_000 else 1_300_000)
            setInteger(MediaFormat.KEY_FRAME_RATE, FPS)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 2)
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
        }
        val codec = MediaCodec.createEncoderByType(MIME)
        var muxer: MediaMuxer? = null
        var muxerStarted = false
        var videoTrack = -1
        try {
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            codec.start()
            muxer = MediaMuxer(file.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val info = MediaCodec.BufferInfo()
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val totalFrames = scenes.sumOf { it.durationSec.coerceIn(1,30) * FPS }
            var frame = 0
            var eosQueued = false
            var endOfStream = false
            var idle = 0
            var sceneIndex = 0
            var frameInScene = 0
            var art: Bitmap? = readSceneArt(context, scenes.first(), width, height)
            try {
                while (!endOfStream) {
                    if (!eosQueued) {
                        val inputIndex = codec.dequeueInputBuffer(10_000)
                        if (inputIndex >= 0) {
                            if (frame < totalFrames) {
                                while (sceneIndex < scenes.lastIndex &&
                                    frameInScene >= scenes[sceneIndex].durationSec.coerceIn(1,30) * FPS) {
                                    frameInScene = 0
                                    sceneIndex++
                                    art?.recycle(); art = readSceneArt(context, scenes[sceneIndex], width, height)
                                }
                                val scene = scenes[sceneIndex]
                                val t = frameInScene.toFloat() / (scene.durationSec.coerceIn(1,30) * FPS)
                                drawFrame(bitmap, scene, art, t)
                                val inputImage = codec.getInputImage(inputIndex)
                                    ?: error("Кодек не поддерживает YUV420 InputImage на этом устройстве")
                                try { toYuv420(bitmap, inputImage) } finally { inputImage.close() }
                                val pts = frame.toLong() * 1_000_000L / FPS
                                codec.queueInputBuffer(inputIndex, 0, width * height * 3 / 2, pts, 0)
                                frame++; frameInScene++
                                if (frame % 6 == 0) progress((frame * 90 / totalFrames).coerceIn(0,90))
                            } else {
                                codec.queueInputBuffer(inputIndex, 0, 0, frame.toLong() * 1_000_000L / FPS,
                                    MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                eosQueued = true
                            }
                        }
                    }
                    when (val outputIndex = codec.dequeueOutputBuffer(info, 10_000)) {
                        MediaCodec.INFO_TRY_AGAIN_LATER -> {
                            idle++
                            if (idle > 1200) error("Видеокодек не отвечает")
                        }
                        MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            check(!muxerStarted) { "Повторная смена формата видео" }
                            videoTrack = muxer.addTrack(codec.outputFormat)
                            muxer.start(); muxerStarted = true
                        }
                        else -> if (outputIndex >= 0) {
                            idle = 0
                            val out = codec.getOutputBuffer(outputIndex)
                            if (info.size > 0 && info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0) {
                                check(muxerStarted && videoTrack >= 0) { "Нет MP4-дорожки" }
                                out?.position(info.offset); out?.limit(info.offset + info.size)
                                muxer.writeSampleData(videoTrack, out ?: error("Пустой буфер кодека"), info)
                            }
                            endOfStream = (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                            codec.releaseOutputBuffer(outputIndex, false)
                        }
                    }
                }
            } finally { art?.recycle(); bitmap.recycle() }
            if (!muxerStarted) error("Кодек не создал видеопоток")
            progress(95)
        } finally {
            try { codec.stop() } catch (_: Exception) {}
            codec.release()
            try { if (muxerStarted) muxer?.stop() } catch (_: Exception) {}
            try { muxer?.release() } catch (_: Exception) {}
        }
    }

    private fun readSceneArt(context: Context, scene: SceneEntity, width: Int, height: Int): Bitmap? {
        val uri = scene.imageUri ?: return null
        return try {
            val opt = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(Uri.parse(uri))?.use { BitmapFactory.decodeStream(it, null, opt) }
            var sample = 1
            while (opt.outWidth / sample > width * 2 || opt.outHeight / sample > height * 2) sample *= 2
            val resized = BitmapFactory.Options().apply { inSampleSize = sample }
            context.contentResolver.openInputStream(Uri.parse(uri))?.use { BitmapFactory.decodeStream(it, null, resized) }
        } catch (_: Exception) { null }
    }

    private fun drawFrame(bitmap: Bitmap, scene: SceneEntity, image: Bitmap?, phase: Float) {
        val w = bitmap.width.toFloat(); val h = bitmap.height.toFloat()
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawColor(Color.rgb(25, 20, 45))
        paint.shader = LinearGradient(0f,0f,w,h,0xff30266a.toInt(),0xff0e122c.toInt(), Shader.TileMode.CLAMP)
        canvas.drawRect(0f,0f,w,h,paint); paint.shader=null
        if (image != null) {
            val fit = max(w / image.width, h / image.height)
            val zoom = 1.08f + phase * .10f
            val scaledW = image.width * fit * zoom
            val scaledH = image.height * fit * zoom
            val dx = (w-scaledW)/2 + (phase-.5f)*w*.04f
            val dy = (h-scaledH)/2
            paint.alpha=235
            canvas.drawBitmap(image, null, RectF(dx,dy,dx+scaledW,dy+scaledH),paint)
        } else {
            paint.color = 0xffe6b96d.toInt();paint.textAlign=Paint.Align.CENTER
            paint.textSize=w*.10f
            canvas.drawText("✦", w*.50f, h*.48f, paint)
        }
        paint.shader=LinearGradient(0f,h*.45f,0f,h,
            0x0015152e,0xee101029.toInt(),Shader.TileMode.CLAMP)
        canvas.drawRect(0f,h*.45f,w,h,paint);paint.shader=null
        paint.color=Color.WHITE;paint.textAlign=Paint.Align.CENTER
        paint.typeface=Typeface.create("sans-serif-medium",Typeface.BOLD)
        paint.textSize=(w*.047f).coerceAtLeast(18f)
        canvas.drawText(scene.title.take(32),w/2,h*.75f,paint)
        paint.textSize=(w*.026f).coerceAtLeast(12f)
        paint.typeface=Typeface.create("sans-serif",Typeface.NORMAL)
        val subtitle=scene.dialogue.ifBlank { scene.action }
        wrapText(subtitle, canvas, paint, w/2, h*.81f, w*.85f, 3)
        paint.color=0xffffc566.toInt();paint.textSize=w*.022f
        canvas.drawText("MULTI BOOM",w/2,h*.95f,paint)
    }

    private fun wrapText(text: String, canvas: Canvas, paint: Paint, x: Float, y: Float, width: Float, maxLines: Int) {
        var current = "";var lines=0
        for (word in text.replace('\n',' ').split(' ')) {
            val next=if(current.isEmpty()) word else "$current $word"
            if (paint.measureText(next) > width && current.isNotEmpty()) {
                canvas.drawText(current,x,y+lines*paint.textSize*1.25f,paint)
                lines++;if(lines>=maxLines)return
                current=word
            } else current=next
        }
        if(current.isNotBlank()&&lines<maxLines)canvas.drawText(current,x,y+lines*paint.textSize*1.25f,paint)
    }

    private fun toYuv420(bitmap: Bitmap, image: android.media.Image) {
        val width=bitmap.width;val height=bitmap.height
        require(width%2==0&&height%2==0)
        val pixels=IntArray(width*height);bitmap.getPixels(pixels,0,width,0,0,width,height)
        val planes=image.planes
        require(planes.size>=3) { "Неподдерживаемый формат YUV" }
        val yBuf=planes[0].buffer;val uBuf=planes[1].buffer;val vBuf=planes[2].buffer
        for(y in 0 until height){
            for(x in 0 until width){
                val rgb=pixels[y*width+x]
                val r=(rgb shr 16) and 255; val g=(rgb shr 8) and 255;val b=rgb and 255
                val yy=((66*r+129*g+25*b+128 shr 8)+16).coerceIn(16,235)
                yBuf.put(y*planes[0].rowStride + x*planes[0].pixelStride,yy.toByte())
                if(y%2==0&&x%2==0){
                    val uu=((-38*r-74*g+112*b+128 shr 8)+128).coerceIn(16,240)
                    val vv=((112*r-94*g-18*b+128 shr 8)+128).coerceIn(16,240)
                    uBuf.put((y/2)*planes[1].rowStride+(x/2)*planes[1].pixelStride,uu.toByte())
                    vBuf.put((y/2)*planes[2].rowStride+(x/2)*planes[2].pixelStride,vv.toByte())
                }
            }
        }
    }
}
