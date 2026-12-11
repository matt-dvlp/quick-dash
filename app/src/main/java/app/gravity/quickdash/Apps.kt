package app.gravity.quickdash

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.LruCache

class AppEntry(val label: String, val pkg: String, val component: ComponentName, val web: Boolean)

/** Launchable apps (including Chrome-installed web apps, which are `org.chromium.webapk.*`). */
fun scanApps(ctx: Context): List<AppEntry> {
	val pm = ctx.packageManager
	val q = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
	@Suppress("DEPRECATION")
	val found = pm.queryIntentActivities(q, 0)
	return found.mapNotNull { ri ->
		val ai = ri.activityInfo ?: return@mapNotNull null
		if (ai.packageName == ctx.packageName) return@mapNotNull null
		AppEntry(
			label = ri.loadLabel(pm).toString(),
			pkg = ai.packageName,
			component = ComponentName(ai.packageName, ai.name),
			web = ai.packageName.startsWith("org.chromium.webapk"),
		)
	}.distinctBy { it.pkg }.sortedBy { it.label.lowercase() }
}

/** Rendered tile images for the picker (and for saving), rendered once per package. */
object PickerIcons {
	private val cache = LruCache<String, Rendered>(120)

	fun get(ctx: Context, e: AppEntry): Rendered {
		cache.get(e.pkg)?.let { return it }
		val pm = ctx.packageManager
		val icon = try { pm.getActivityIcon(e.component) } catch (ex: Exception) { pm.defaultActivityIcon }
		return IconRenderer.renderApp(icon).also { cache.put(e.pkg, it) }
	}
}

/** Fresh render of an installed app's current icon (for "refresh icon"); null if not installed. */
fun renderPackage(ctx: Context, pkg: String): Rendered? = try {
	val pm = ctx.packageManager
	IconRenderer.renderApp(pm.getApplicationIcon(pkg))
} catch (e: Exception) {
	null
}
