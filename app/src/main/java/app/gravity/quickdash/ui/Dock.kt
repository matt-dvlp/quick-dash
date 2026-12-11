package app.gravity.quickdash.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Bottom dock M1: SEARCH / GROUPS / EDIT / ADD (ADD is the accent block). */
@Composable
fun Dock(editing: Boolean, onSearch: () -> Unit, onGroups: () -> Unit, onEdit: () -> Unit, onAdd: () -> Unit) {
	Column(
		Modifier
			.fillMaxWidth()
			.background(QdColors.Surface)
			.navigationBarsPadding(),
	) {
		Box(Modifier.fillMaxWidth().height(1.dp).background(QdColors.Line))
		Row(Modifier.fillMaxWidth().height(66.dp)) {
			DockCell("SEARCH", 1f, QdColors.Surface, QdColors.Text, onSearch, ::iconSearch)
			DockCell("GROUPS", 1f, QdColors.Surface, QdColors.Text, onGroups, ::iconGroups)
			DockCell(if (editing) "DONE" else "EDIT", 1f, QdColors.Surface, if (editing) QdColors.Accent else QdColors.Text, onEdit, ::iconEdit)
			DockCell("ADD", 1.3f, QdColors.Accent, QdColors.OnAccent, onAdd, ::iconPlus, divider = false)
		}
	}
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.DockCell(
	label: String,
	weight: Float,
	bg: Color,
	fg: Color,
	onClick: () -> Unit,
	icon: DrawScope.(Color) -> Unit,
	divider: Boolean = true,
) {
	Row(Modifier.weight(weight).height(66.dp).background(bg).clickable(onClick = onClick)) {
		Column(
			Modifier.weight(1f).height(66.dp),
			horizontalAlignment = Alignment.CenterHorizontally,
			verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
		) {
			Canvas(Modifier.size(20.dp)) { icon(fg) }
			BasicText(
				label,
				style = TextStyle(
					fontFamily = QdFonts.Mono,
					fontWeight = FontWeight.SemiBold,
					fontSize = 9.5.sp,
					letterSpacing = 0.8.sp,
					color = fg,
				),
			)
		}
		if (divider) Box(Modifier.size(1.dp, 66.dp).background(QdColors.Line))
	}
}

private fun DrawScope.stroke(w: Float = 2f) = Stroke(width = w.dp.toPx(), cap = StrokeCap.Square)

private fun iconSearch(s: DrawScope, c: Color) = with(s) {
	val r = size.width * 0.34f
	drawCircle(c, radius = r, center = Offset(size.width * 0.42f, size.height * 0.42f), style = stroke())
	drawLine(c, Offset(size.width * 0.66f, size.height * 0.66f), Offset(size.width * 0.92f, size.height * 0.92f), 2.dp.toPx(), StrokeCap.Square)
}

private fun iconGroups(s: DrawScope, c: Color) = with(s) {
	val q = size.width * 0.42f
	val g = size.width * 0.16f
	for (x in 0..1) for (y in 0..1)
		drawRect(c, Offset(x * (q + g), y * (q + g)), Size(q, q))
}

private fun iconEdit(s: DrawScope, c: Color) = with(s) {
	drawLine(c, Offset(size.width * 0.18f, size.height * 0.82f), Offset(size.width * 0.78f, size.height * 0.22f), 3.dp.toPx(), StrokeCap.Square)
	drawLine(c, Offset(size.width * 0.12f, size.height * 0.96f), Offset(size.width * 0.52f, size.height * 0.96f), 2.dp.toPx(), StrokeCap.Square)
}

private fun iconPlus(s: DrawScope, c: Color) = with(s) {
	drawLine(c, Offset(size.width / 2, 1.dp.toPx()), Offset(size.width / 2, size.height - 1.dp.toPx()), 3.dp.toPx(), StrokeCap.Square)
	drawLine(c, Offset(1.dp.toPx(), size.height / 2), Offset(size.width - 1.dp.toPx(), size.height / 2), 3.dp.toPx(), StrokeCap.Square)
}
