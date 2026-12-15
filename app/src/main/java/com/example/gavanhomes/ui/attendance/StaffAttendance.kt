package com.example.gavanhomes.ui.attendance

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.gavanhomes.data.ApiClient
import com.example.gavanhomes.data.str
import com.example.gavanhomes.ui.common.AppToast
import com.example.gavanhomes.ui.common.Branding
import com.example.gavanhomes.ui.common.KitCard
import com.example.gavanhomes.ui.common.KitGood
import com.example.gavanhomes.ui.common.KitInk
import com.example.gavanhomes.ui.common.KitMuted
import com.example.gavanhomes.ui.inventory.RowCard
import com.example.gavanhomes.ui.leads.Chip
import com.example.gavanhomes.ui.projects.form.Choice
import com.example.gavanhomes.ui.projects.form.ChoiceSheet
import com.example.gavanhomes.ui.projects.form.PickerField
import com.example.gavanhomes.ui.tasks.objs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

private val Shown get() = DateTimeFormatter.ofPattern("EEE, " + com.example.gavanhomes.data.AppDates.datePattern, java.util.Locale.ENGLISH)

/** half_day / on_leave and the rest, as a label and colour (markStyle only knows present, half day, absent). */
private fun staffStyle(s: String?): Pair<String, Color> = when (s) {
    null, "" -> "Not marked" to KitMuted
    "late", "late_deduction" -> "Late" to com.example.gavanhomes.ui.inventory.InvAmber
    "on_leave" -> "On leave" to com.example.gavanhomes.ui.inventory.InvBlue
    else -> markStyle(s)
}

/**
 * The project's site staff (its team and leader from the Site Management, Projects and Quality Control departments) with
 * their record for a day, and a way to mark each one: GET /attendance-center/staff, POST /attendance-center/staff-mark.
 */
@Composable
internal fun StaffSheet(api: ApiClient, b: Branding, uuid: String, version: Int) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var date by remember { mutableStateOf(LocalDate.now()) }
    var data by remember { mutableStateOf<JSONObject?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var marking by remember { mutableStateOf<JSONObject?>(null) }
    val today = LocalDate.now()

    LaunchedEffect(version, date, reload) {
        error = null
        try { data = withContext(Dispatchers.IO) { api.get("/projects/$uuid/attendance-center/staff?date=$date") } }
        catch (e: Exception) { error = e.message ?: "Could not load" }
    }

    Row(Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(KitCard).padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("‹", color = KitInk, fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clip(CircleShape).clickable { date = date.minusDays(1) }.padding(horizontal = 16.dp, vertical = 4.dp))
        Column(Modifier.weight(1f).clickable { DatePickerDialog(context, { _, y, m, d -> LocalDate.of(y, m + 1, d).let { if (!it.isAfter(today)) date = it } }, date.year, date.monthValue - 1, date.dayOfMonth).apply { datePicker.maxDate = System.currentTimeMillis() }.show() }, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(date.format(Shown), color = KitInk, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
            Text(if (date == today) "Today" else "Tap to change", color = KitMuted, fontSize = 11.sp)
        }
        Text("›", color = if (date < today) KitInk else KitMuted.copy(alpha = .4f), fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clip(CircleShape).clickable(enabled = date < today) { date = date.plusDays(1) }.padding(horizontal = 16.dp, vertical = 4.dp))
    }

    val d = data
    if (d == null) {
        Box(Modifier.fillMaxWidth().padding(top = 40.dp), contentAlignment = Alignment.Center) {
            if (error == null) com.example.gavanhomes.ui.common.EstateLoader(b.base)
            else com.example.gavanhomes.ui.common.EstateError(error, color = b.base, modifier = Modifier.padding(24.dp), onRetry = { reload++ })
        }
        return
    }
    val canMark = d.optJSONObject("can")?.optBoolean("mark") == true
    val staff = d.objs("data")
    if (staff.isEmpty()) Text("No site staff on this project yet. Add people from the Site Management, Projects or Quality Control departments to the team.", color = KitMuted, fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(32.dp))
    staff.forEach { p ->
        val (label, tint) = staffStyle(p.str("status"))
        RowCard(if (canMark) ({ marking = p }) else null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                com.example.gavanhomes.ui.common.Initials(p.optString("name"), size = 42.dp, dot = tint)
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(p.optString("name"), color = KitInk, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                    Text(
                        listOfNotNull(p.str("role"), p.str("check_in")?.let { "$it – ${p.str("check_out") ?: "…"}" }, "WFH".takeIf { p.optBoolean("wfh") }).joinToString(" · "),
                        color = KitMuted, fontSize = 12.sp,
                    )
                }
                Chip(label, tint)
            }
        }
    }

    marking?.let { person ->
        MarkStaffSheet(person, date, d.objs("marks"), onDismiss = { marking = null }) { body ->
            scope.launch {
                try {
                    val r = withContext(Dispatchers.IO) { api.send("POST", "/projects/$uuid/attendance-center/staff-mark", body.put("user_id", person.optInt("id"))) }
                    AppToast.show(r.str("message") ?: "Attendance saved"); marking = null; reload++
                } catch (e: Exception) { AppToast.show(e.message ?: "Could not save") }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MarkStaffSheet(person: JSONObject, date: LocalDate, marks: List<JSONObject>, onDismiss: () -> Unit, onSave: (JSONObject) -> Unit) {
    val context = LocalContext.current
    var mark by remember { mutableStateOf(when (person.str("status")) { "absent" -> "absent"; "half_day" -> "half"; else -> "present" }) }
    var inAt by remember { mutableStateOf(person.str("check_in")) }
    var outAt by remember { mutableStateOf(person.str("check_out")) }
    var wfh by remember { mutableStateOf(person.optBoolean("wfh")) }
    var picking by remember { mutableStateOf(false) }

    fun time(label: String, value: String?, set: (String) -> Unit) = @Composable {
        PickerField(label, value) {
            val t = value?.let { runCatching { LocalTime.parse(it) }.getOrNull() } ?: LocalTime.of(9, 30)
            TimePickerDialog(context, { _, h, m -> set("%02d:%02d".format(h, m)) }, t.hour, t.minute, false).show()
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = KitCard) {
        Column(Modifier.imePadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(person.optString("name"), fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = KitInk)
            Text(date.format(Shown), color = KitMuted, fontSize = 13.sp)
            PickerField("Mark as", marks.firstOrNull { it.optString("key") == mark }?.str("label") ?: mark) { picking = true }
            if (mark == "present" || mark == "half") {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.weight(1f)) { time("Check in", inAt) { inAt = it }() }
                    Box(Modifier.weight(1f)) { time("Check out", outAt) { outAt = it }() }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Worked from home", color = KitInk, modifier = Modifier.weight(1f))
                    Switch(checked = wfh, onCheckedChange = { wfh = it })
                }
            }
            Text(
                "Save", color = Color.White, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(KitGood).clickable {
                    val body = JSONObject().put("attendance_date", date.toString()).put("mark", mark)
                    if (mark == "present" || mark == "half") { inAt?.let { body.put("check_in", it) }; outAt?.let { body.put("check_out", it) }; body.put("is_wfh", if (wfh) 1 else 0) }
                    onSave(body)
                }.padding(vertical = 12.dp),
            )
        }
    }
    if (picking) ChoiceSheet("Mark as", marks.mapIndexed { i, m -> Choice(i, m.optString("label")) }, setOf(marks.indexOfFirst { it.optString("key") == mark }), multi = false, onDismiss = { picking = false }) { ids ->
        ids.firstOrNull()?.let { mark = marks[it].optString("key") }
    }
}
