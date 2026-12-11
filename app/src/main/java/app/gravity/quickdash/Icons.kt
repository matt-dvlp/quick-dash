package app.gravity.quickdash

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.graphics.Rect
import android.util.LruCache
import java.io.File
import kotlin.math.min

/** Rendered tile images live in filesDir/icons/<tileId>.png (flush, full-bleed squares). */
object IconStore {
	private val cache = object : LruCache<String, Bitmap>(24 * 1024 * 1024) {
		override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
	}

	private fun dir(ctx: Context) = File(ctx.filesDir, "icons").also { it.mkdirs() }

	fun file(ctx: Context, id: String) = File(dir(ctx), "$id.png")

	fun save(ctx: Context, id: String, bmp: Bitmap) {
		file(ctx, id).outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
		cache.put(id, bmp)
	}

	fun delete(ctx: Context, id: String) {
		file(ctx, id).delete()
		cache.remove(id)
	}

	/** Cached bitmap only (no disk read), so a tile can draw its icon on the first frame. */
	fun peek(id: String): Bitmap? = cache.get(id)

	fun load(ctx: Context, id: String): Bitmap? =
		cache.get(id) ?: BitmapFactory.decodeFile(file(ctx, id).path)?.also { cache.put(id, it) }
}

class Rendered(val bitmap: Bitmap, val color: Int)

object IconRenderer {
	const val SIZE = 192

	private const val DARK_BG = 0xFF2A1015.toInt()
	private const val CREAM_BG = 0xFFF6EEDC.toInt()

	/** Turns a downloaded favicon / touch icon into a flush square tile image. */
	fun renderLogo(src: Bitmap): Rendered {
		val out = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
		val c = Canvas(out)
		val p = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
		val w = src.width
		val h = src.height
		val cornersOpaque = listOf(
			src.getPixel(0, 0), src.getPixel(w - 1, 0), src.getPixel(0, h - 1), src.getPixel(w - 1, h - 1),
		).all { (it ushr 24) >= 250 }

		if (cornersOpaque) {
			val bg = borderColor(src)
			if (w >= 100 && h >= 100) {
				// Touch icon: already a full-bleed square, centre-crop it into the cell.
				val s = min(w, h)
				val l = (w - s) / 2
				val t = (h - s) / 2
				c.drawBitmap(src, Rect(l, t, l + s, t + s), Rect(0, 0, SIZE, SIZE), p)
				return Rendered(out, bg)
			}
			c.drawColor(bg)
			drawCentred(c, src, p)
			return Rendered(out, bg)
		}
		// Transparent logo: pick a background that contrasts with the logo's own colour.
		val bg = if (visibleLuminance(src) > 0.6f) DARK_BG else CREAM_BG
		c.drawColor(bg)
		drawCentred(c, src, p)
		return Rendered(out, bg)
	}

	/**
	 * App launcher icon → flush tile. Adaptive icons: background layer full-bleed, foreground layer
	 * scaled so its visible zone is ~62% of the cell. Legacy icons go through the logo path.
	 */
	fun renderApp(src: Drawable): Rendered {
		val d = src.constantState?.newDrawable()?.mutate() ?: src
		if (Build.VERSION.SDK_INT >= 26 && d is AdaptiveIconDrawable) {
			val out = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
			val c = Canvas(out)
			val bg = d.background
			if (bg != null) { bg.setBounds(0, 0, SIZE, SIZE); bg.draw(c) } else c.drawColor(CREAM_BG)
			val fg = d.foreground
			if (fg != null) {
				val len = (SIZE * 0.93f).toInt()
				val off = (SIZE - len) / 2
				fg.setBounds(off, off, off + len, off + len)
				fg.draw(c)
			}
			return Rendered(out, averageColor(out))
		}
		val plain = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
		d.setBounds(0, 0, SIZE, SIZE)
		d.draw(Canvas(plain))
		return renderLogo(plain)
	}

	private fun averageColor(b: Bitmap): Int {
		val s = Bitmap.createScaledBitmap(b, 8, 8, true)
		var r = 0L; var g = 0L; var bl = 0L
		for (y in 0 until 8) for (x in 0 until 8) {
			val px = s.getPixel(x, y)
			r += (px shr 16) and 0xFF; g += (px shr 8) and 0xFF; bl += px and 0xFF
		}
		return (0xFF shl 24) or ((r / 64).toInt() shl 16) or ((g / 64).toInt() shl 8) or (bl / 64).toInt()
	}

	/** Draws the logo into the central ~62% of the cell, keeping its aspect ratio. */
	private fun drawCentred(c: Canvas, src: Bitmap, p: Paint) {
		val box = SIZE * 0.62f
		val scale = box / maxOf(src.width, src.height)
		val dw = src.width * scale
		val dh = src.height * scale
		val l = (SIZE - dw) / 2f
		val t = (SIZE - dh) / 2f
		c.drawBitmap(src, null, android.graphics.RectF(l, t, l + dw, t + dh), p)
	}

	private fun borderColor(b: Bitmap): Int {
		var r = 0L; var g = 0L; var bl = 0L; var n = 0
		fun add(px: Int) {
			if ((px ushr 24) < 200) return
			r += (px shr 16) and 0xFF; g += (px shr 8) and 0xFF; bl += px and 0xFF; n++
		}
		val stepX = maxOf(1, b.width / 16)
		val stepY = maxOf(1, b.height / 16)
		for (x in 0 until b.width step stepX) { add(b.getPixel(x, 0)); add(b.getPixel(x, b.height - 1)) }
		for (y in 0 until b.height step stepY) { add(b.getPixel(0, y)); add(b.getPixel(b.width - 1, y)) }
		if (n == 0) return CREAM_BG
		return (0xFF shl 24) or ((r / n).toInt() shl 16) or ((g / n).toInt() shl 8) or (bl / n).toInt()
	}

	private fun visibleLuminance(b: Bitmap): Float {
		val s = Bitmap.createScaledBitmap(b, 32, 32, true)
		var sum = 0.0
		var n = 0
		for (y in 0 until 32) for (x in 0 until 32) {
			val px = s.getPixel(x, y)
			if ((px ushr 24) < 128) continue
			val r = (px shr 16) and 0xFF
			val g = (px shr 8) and 0xFF
			val bl = px and 0xFF
			sum += (0.299 * r + 0.587 * g + 0.114 * bl) / 255.0
			n++
		}
		return if (n == 0) 0.5f else (sum / n).toFloat()
	}
}
