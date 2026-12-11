package app.gravity.quickdash

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.text.Html
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL

class Fetched(val title: String?, val icon: Bitmap?, val finalUrl: String)

/**
 * Fetches a page title and icon for a URL. Icon order: apple-touch-icon, web manifest icons,
 * link rel=icon, /favicon.ico. All failures are swallowed: the caller falls back to a letter tile.
 */
object LinkFetch {
	private const val UA = "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36"
	private const val MAX_HTML = 400_000
	private const val MAX_IMAGE = 2_000_000

	/** Returns a usable URL (scheme added when missing) or null when the text is not a link. */
	fun normalise(raw: String): String? {
		var s = raw.trim()
		if (s.isEmpty() || s.contains(' ')) return null
		if (!s.contains("://")) s = "https://$s"
		return try {
			val u = URI(s)
			val ok = (u.scheme == "https" || u.scheme == "http") && !u.host.isNullOrBlank() && u.host.contains('.')
			if (ok) s else null
		} catch (e: Exception) {
			null
		}
	}

	fun hostOf(url: String): String =
		try { URI(url).host?.removePrefix("www.") ?: url } catch (e: Exception) { url }

	suspend fun fetch(url: String): Fetched = withContext(Dispatchers.IO) {
		var finalUrl = url
		var title: String? = null
		val apple = mutableListOf<String>()
		val manifest = mutableListOf<String>()
		val icons = mutableListOf<String>()
		try {
			val (html, base) = getText(url)
			finalUrl = base
			title = parseTitle(html)
			val tags = Regex("<link\\b[^>]*>", RegexOption.IGNORE_CASE).findAll(html).map { it.value }.toList()
			val found = tags.mapNotNull { tag ->
				val rel = attr(tag, "rel")?.lowercase() ?: return@mapNotNull null
				val href = attr(tag, "href") ?: return@mapNotNull null
				val abs = resolve(base, href) ?: return@mapNotNull null
				Triple(rel, abs, sizeOf(attr(tag, "sizes")))
			}
			found.filter { it.first.contains("apple-touch-icon") }.sortedByDescending { it.third }.mapTo(apple) { it.second }
			found.filter { it.first.contains("manifest") }.mapTo(manifest) { it.second }
			found.filter { it.first.split(' ').any { r -> r == "icon" } }
				.sortedByDescending { it.third }.mapTo(icons) { it.second }
		} catch (e: Exception) {
			// Page unreachable: still try /favicon.ico below.
		}
		val candidates = mutableListOf<String>()
		candidates += apple
		manifest.firstOrNull()?.let { candidates += manifestIcons(it) }
		candidates += icons
		candidates += originOf(finalUrl) + "/favicon.ico"

		var best: Bitmap? = null
		for (c in candidates.filter { !it.contains(".svg", ignoreCase = true) }.distinct().take(8)) {
			val b = getBitmap(c) ?: continue
			if (b.width >= 96 && b.height >= 96) { best = b; break }
			if (best == null || b.width > best.width) best = b
		}
		Fetched(title ?: hostOf(finalUrl), best, finalUrl)
	}

	private fun originOf(url: String): String =
		try { val u = URI(url); "${u.scheme}://${u.host}" + (if (u.port > 0) ":${u.port}" else "") } catch (e: Exception) { url }

	private fun resolve(base: String, href: String): String? =
		try { if (href.startsWith("data:")) null else URL(URL(base), href).toString() } catch (e: Exception) { null }

	private fun attr(tag: String, name: String): String? {
		val m = Regex("""\b$name\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s>]+))""", RegexOption.IGNORE_CASE).find(tag) ?: return null
		return (m.groupValues[1].ifEmpty { m.groupValues[2] }.ifEmpty { m.groupValues[3] }).trim().ifEmpty { null }
	}

	private fun sizeOf(sizes: String?): Int =
		sizes?.let { Regex("(\\d+)x\\d+").find(it)?.groupValues?.get(1)?.toIntOrNull() } ?: 0

	private fun parseTitle(html: String): String? {
		val site = Regex("<meta\\b[^>]*>", RegexOption.IGNORE_CASE).findAll(html)
			.map { it.value }
			.firstOrNull { (attr(it, "property") ?: attr(it, "name"))?.equals("og:site_name", true) == true }
			?.let { attr(it, "content") }
		val raw = site ?: Regex("<title[^>]*>(.*?)</title>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
			.find(html)?.groupValues?.get(1)
		val text = raw?.let { Html.fromHtml(it, Html.FROM_HTML_MODE_LEGACY).toString() }?.trim()?.replace(Regex("\\s+"), " ")
		if (text.isNullOrEmpty()) return null
		if (site != null || text.length <= 24) return text
		// Long page titles: keep the part before a separator ("Name | tagline").
		return text.split(" | ", " - ", " – ", " — ", " · ", ": ").first().trim().ifEmpty { text }.take(40)
	}

	private fun manifestIcons(manifestUrl: String): List<String> = try {
		val (text, base) = getText(manifestUrl)
		val arr = Json.parseToJsonElement(text).jsonObject["icons"] as? JsonArray ?: JsonArray(emptyList())
		arr.mapNotNull { el ->
			val o = el as? JsonObject ?: return@mapNotNull null
			val src = o["src"]?.jsonPrimitive?.content ?: return@mapNotNull null
			val sz = sizeOf(o["sizes"]?.jsonPrimitive?.content)
			(sz to resolve(base, src))
		}.sortedByDescending { it.first }.mapNotNull { it.second }
	} catch (e: Exception) {
		emptyList()
	}

	/** GET with manual redirects (also across http/https). Returns body text and the final URL. */
	private fun getText(url: String): Pair<String, String> {
		val (conn, finalUrl) = request(url)
		try {
			val bytes = conn.inputStream.use { readLimited(it, MAX_HTML) }
			return String(bytes, Charsets.UTF_8) to finalUrl
		} finally {
			conn.disconnect()
		}
	}

	private fun getBitmap(url: String): Bitmap? = try {
		val (conn, _) = request(url)
		try {
			val bytes = conn.inputStream.use { readLimited(it, MAX_IMAGE) }
			val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
			BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
			if (bounds.outWidth <= 0) null else {
				val opts = BitmapFactory.Options().apply { inSampleSize = maxOf(1, bounds.outWidth / 512) }
				BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
			}
		} finally {
			conn.disconnect()
		}
	} catch (e: Exception) {
		null
	}

	private fun request(start: String): Pair<HttpURLConnection, String> {
		var u = start
		repeat(5) {
			val c = URL(u).openConnection() as HttpURLConnection
			c.connectTimeout = 7000
			c.readTimeout = 8000
			c.instanceFollowRedirects = false
			c.setRequestProperty("User-Agent", UA)
			c.setRequestProperty("Accept-Language", "en")
			val code = c.responseCode
			if (code in 300..399) {
				val loc = c.getHeaderField("Location")
				c.disconnect()
				u = resolve(u, loc ?: throw IllegalStateException("redirect without location")) ?: throw IllegalStateException("bad redirect")
			} else if (code == 200) {
				return c to u
			} else {
				c.disconnect()
				throw IllegalStateException("http $code")
			}
		}
		throw IllegalStateException("too many redirects")
	}

	private fun readLimited(input: java.io.InputStream, max: Int): ByteArray {
		val out = java.io.ByteArrayOutputStream()
		val buf = ByteArray(8192)
		while (out.size() < max) {
			val n = input.read(buf)
			if (n < 0) break
			out.write(buf, 0, n)
		}
		return out.toByteArray()
	}
}
