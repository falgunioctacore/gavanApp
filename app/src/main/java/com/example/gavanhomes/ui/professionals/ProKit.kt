package com.example.gavanhomes.ui.professionals

import com.example.gavanhomes.ui.common.softShadow
import com.example.gavanhomes.ui.common.appear
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.gavanhomes.ui.common.Branding
import com.example.gavanhomes.ui.common.HeroBar
import com.example.gavanhomes.ui.common.KitDanger
import com.example.gavanhomes.ui.common.KitGood
import com.example.gavanhomes.ui.common.KitInk
import com.example.gavanhomes.ui.common.KitMuted
import org.json.JSONObject
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

internal val ProAmber = Color(0xFFF59E0B)
internal val ProBlue = Color(0xFF2F6FE4)
internal val ProBanners = listOf(
    Color(0xFF5B9BFF) to Color(0xFF2F6FE4), Color(0xFF1BAF7A) to Color(0xFF0E8A7E), Color(0xFFF59E0B) to Color(0xFFC2410C),
    Color(0xFF8B5CF6) to Color(0xFF4A3AA7), Color(0xFFEC4899) to Color(0xFF9D174D), Color(0xFF475569) to Color(0xFF1E293B),
)

internal fun JSONObject.strings(key: String): List<String> = optJSONArray(key)?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList()
internal fun JSONObject.objects(key: String): List<JSONObject> = optJSONArray(key)?.let { a -> (0 until a.length()).map { a.getJSONObject(it) } } ?: emptyList()

internal fun String.headline(): String = replace('_', ' ').replace('-', ' ').split(' ').joinToString(" ") { it.replaceFirstChar(Char::uppercase) }

private val Pretty get() = com.example.gavanhomes.data.AppDates.date()
internal fun proDate(s: String?): LocalDate? = runCatching { LocalDate.parse(s!!.take(10)) }.getOrNull()
internal fun prettyDate(s: String?): String? = proDate(s)?.format(Pretty)
internal fun daysFromToday(s: String?): Long? = proDate(s)?.let { ChronoUnit.DAYS.between(LocalDate.now(), it) }

/** Status colours: active / on hold / inactive / blacklisted, and the task-assignment statuses. */
internal fun statusColor(s: String?): Color = when (s) {
    "active", "approved" -> KitGood
    "onhold", "submitted", "pending", "rework" -> ProAmber
    "blacklisted" -> KitDanger
    "assigned", "in_progress" -> ProBlue
    else -> Color(0xFF9AA5B8)
}

internal fun statusLabel(s: String?): String = when (s) { "onhold" -> "On hold"; null -> "—"; else -> s.headline() }

/** A licence's state for the chips: red when expired, amber when it lapses within 60 days. */
internal fun licenceTone(expiry: String?): Pair<String, Color>? {
    val d = daysFromToday(expiry) ?: return null
    return when {
        d < 0 -> "Licence expired" to KitDanger
        d <= 60 -> "Licence in ${d}d" to ProAmber
        else -> null
    }
}

@Composable
internal fun ProCounter(value: String, label: String, modifier: Modifier, big: Boolean = false) {
    Column(
        modifier.clip(RoundedCornerShape(18.dp)).background(Color.White.copy(alpha = if (big) .26f else .18f)).padding(vertical = 12.dp, horizontal = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, color = Color.White, fontSize = if (big) 28.sp else 22.sp, fontWeight = FontWeight.ExtraBold)
        Text(label, color = Color.White.copy(alpha = .85f), fontSize = 11.sp, maxLines = 1)
    }
}

@Composable
internal fun ProFilterChip(label: String, count: Int?, dot: Color?, on: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.softShadow(2.dp, RoundedCornerShape(20.dp)).clip(RoundedCornerShape(20.dp)).background(if (on) Color(0xFF0F172A) else com.example.gavanhomes.ui.common.KitCard)
            .clickable { onClick() }.padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (dot != null) { Box(Modifier.size(8.dp).clip(CircleShape).background(dot)); Spacer(Modifier.size(7.dp)) }
        Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (on) Color.White else KitInk, maxLines = 1)
        if (count != null) Text(" $count", fontSize = 13.sp, color = if (on) Color.White.copy(alpha = .7f) else KitMuted)
    }
}

@Composable
internal fun ProRoundAction(glyph: String, tint: Color, onClick: () -> Unit) {
    Box(Modifier.size(38.dp).clip(CircleShape).background(tint.copy(alpha = .15f)).clickable { onClick() }, contentAlignment = Alignment.Center) {
        Text(glyph, color = tint, fontSize = 17.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
internal fun ProSheetAction(glyph: String, label: String, danger: Boolean = false, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { onClick() }.padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(38.dp).clip(CircleShape).background(if (danger) KitDanger.copy(alpha = .12f) else com.example.gavanhomes.ui.common.KitPage), contentAlignment = Alignment.Center) {
            Text(glyph, fontSize = 17.sp, color = if (danger) KitDanger else KitInk)
        }
        Text(label, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = if (danger) KitDanger else KitInk, modifier = Modifier.padding(start = 14.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** A dashboard section: a white card with a small accent mark beside the title, the title and an optional line under it. */
@Composable
internal fun ProCard(title: String, sub: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.appear().padding(horizontal = 16.dp, vertical = 7.dp).fillMaxWidth().softShadow(5.dp, RoundedCornerShape(22.dp))
            .clip(RoundedCornerShape(22.dp)).background(com.example.gavanhomes.ui.common.KitCard).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.padding(end = 10.dp).size(width = 4.dp, height = 30.dp).clip(RoundedCornerShape(2.dp)).background(ProBlue))
            Column {
                Text(title, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = KitInk)
                if (sub != null) Text(sub, color = KitMuted, fontSize = 12.sp)
            }
        }
        content()
    }
}

/** A big number that shrinks until it fits on one line ("₹6.36 L" used to break in two on narrow phones). */
@Composable
internal fun FitValue(value: String, tint: Color) {
    var size by androidx.compose.runtime.remember(value.length) { androidx.compose.runtime.mutableFloatStateOf(26f) }
    Text(value, fontWeight = FontWeight.ExtraBold, fontSize = size.sp, lineHeight = 32.sp, color = tint, maxLines = 1, softWrap = false,
        onTextLayout = { if (it.hasVisualOverflow && size > 13f) size -= 1.5f })
}

/** A key number: a coloured edge on top, the small caption, then the number big in that colour. */
@Composable
internal fun ProTile(value: String, label: String, modifier: Modifier, tint: Color = KitInk, sub: String? = null) {
    Column(modifier.softShadow(5.dp, RoundedCornerShape(18.dp)).clip(RoundedCornerShape(18.dp)).background(com.example.gavanhomes.ui.common.KitCard)) {
        Box(Modifier.fillMaxWidth().height(4.dp).background(if (tint == KitInk) Color(0xFFCBD5E1) else tint))
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text(label.uppercase(), fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = KitMuted, letterSpacing = 0.4.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            FitValue(value, tint)
            if (sub != null) Text(sub, fontSize = 11.sp, color = KitMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** A key number with an optional small line under it ("7 in progress"). */
internal class ProKpi(val value: String, val label: String, val tint: Color = KitInk, val sub: String? = null)

/** Key numbers with their small lines, [columns] to a row. */
@Composable
internal fun ProKpiTiles(kpis: List<ProKpi>, columns: Int = 2) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 7.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        kpis.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { ProTile(it.value, it.label, Modifier.weight(1f), it.tint, it.sub) }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** Key numbers in a grid, [columns] to a row (value, caption, colour). */
@Composable
internal fun ProKpiGrid(tiles: List<Triple<String, String, Color>>, columns: Int = 2) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 7.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        tiles.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { (v, l, c) -> ProTile(v, l, Modifier.weight(1f), c) }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/**
 * A "how it splits" card: a donut with the total in the middle and, beside it, one line per slice (colour, label, count, share).
 * [slices] are (label, count, colour); zero slices are left out. Tapping the card calls [onClick].
 */
@Composable
internal fun ProDonutCard(title: String, sub: String? = null, slices: List<Triple<String, Int, Color>>, empty: String = "Nothing yet.", onClick: (() -> Unit)? = null) {
    val shown = slices.filter { it.second > 0 }
    val total = shown.sumOf { it.second }
    ProCard(title, sub) {
        if (total == 0) { Text(empty, color = KitMuted, fontSize = 14.sp); return@ProCard }
        Row(
            Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clip(RoundedCornerShape(14.dp)).clickable { onClick() } else Modifier),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(Modifier.size(118.dp), contentAlignment = Alignment.Center) {
                androidx.compose.foundation.Canvas(Modifier.size(118.dp)) {
                    val stroke = 20.dp.toPx()
                    val box = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke)
                    var start = -90f
                    shown.forEach { (_, n, c) ->
                        val sweep = 360f * n / total
                        drawArc(c, start, (sweep - if (shown.size > 1) 2f else 0f).coerceAtLeast(0.5f), false, androidx.compose.ui.geometry.Offset(stroke / 2, stroke / 2), box, style = androidx.compose.ui.graphics.drawscope.Stroke(stroke))
                        start += sweep
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(total.toString(), fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = KitInk)
                    Text("total", fontSize = 11.sp, color = KitMuted)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                shown.forEach { (label, n, c) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(c))
                        Text(label, color = KitInk, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(start = 8.dp))
                        Text("$n · ${Math.round(n * 100f / total)}%", color = KitMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

/** A label / value line; left out when there is no value, tappable when [onClick] is given. */
@Composable
internal fun ProFact(label: String, value: String?, onClick: (() -> Unit)? = null) {
    if (value.isNullOrBlank()) return
    Row(
        Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clip(RoundedCornerShape(10.dp)).clickable { onClick() } else Modifier),
        verticalAlignment = Alignment.Top,
    ) {
        Text(label, color = KitMuted, fontSize = 13.sp, modifier = Modifier.weight(.8f))
        Text(value, color = KitInk, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, textAlign = TextAlign.End, modifier = Modifier.weight(1.2f))
    }
}

@Composable
internal fun ProDoc(label: String, path: String?, view: (String) -> Unit) {
    if (path.isNullOrBlank()) return
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = KitInk, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Text(
            "View", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = KitInk,
            modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(com.example.gavanhomes.ui.common.KitSoft).clickable { view(path) }.padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
}

@Composable
internal fun ProBar(fraction: Float, color: Color) {
    Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(com.example.gavanhomes.ui.common.KitSoft)) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).fillMaxSize().background(color))
    }
}

/** The hero + a spinner or an error with Retry, for a screen whose data hasn't arrived. */
@Composable
internal fun ProLoading(b: Branding, title: String, error: String?, onBack: () -> Unit, onRetry: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        HeroBar(b, title, onBack)
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (error == null) com.example.gavanhomes.ui.common.EstateLoader(b.base)
            else com.example.gavanhomes.ui.common.EstateError(error, color = b.base, modifier = Modifier.padding(24.dp), onRetry = onRetry)
        }
    }
}
