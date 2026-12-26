package com.example.gavanhomes.ui.hr

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
import com.example.gavanhomes.ui.common.HeroBar
import com.example.gavanhomes.ui.common.KitCard
import com.example.gavanhomes.ui.common.KitDanger
import com.example.gavanhomes.ui.common.KitGood
import com.example.gavanhomes.ui.common.KitInk
import com.example.gavanhomes.ui.common.KitMuted
import com.example.gavanhomes.ui.common.KitPage
import com.example.gavanhomes.ui.common.Pill
import com.example.gavanhomes.ui.common.SwalConfirm
import com.example.gavanhomes.ui.common.softShadow
import com.example.gavanhomes.ui.professionals.objects
import com.example.gavanhomes.ui.professionals.prettyDate
import com.example.gavanhomes.ui.projects.form.Choice
import com.example.gavanhomes.ui.projects.form.ChoiceSheet
import com.example.gavanhomes.ui.projects.form.Input
import com.example.gavanhomes.ui.projects.form.PickerField
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter

private val Month = DateTimeFormatter.ofPattern("MMMM yyyy")
private val Marks = listOf("present" to "Present", "absent" to "Absent", "half" to "Half day", "casual" to "Casual leave", "sick" to "Sick leave", "paid" to "Paid leave", "unpaid" to "Unpaid leave")
private val Card = RoundedCornerShape(20.dp)

private fun hours(minutes: Int) = "${minutes / 60}h ${minutes % 60}m"

@Composable
private fun CardBox(onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.padding(horizontal = 16.dp, vertical = 5.dp).fillMaxWidth().softShadow(5.dp, Card).clip(Card).background(KitCard)
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp), content = content,
    )
}

@Composable
private fun ActionButton(text: String, fill: Color, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Text(
        text, color = Color.White, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
        modifier = modifier.clip(RoundedCornerShape(14.dp)).background(if (enabled) fill else fill.copy(alpha = .5f)).clickable(enabled = enabled) { onClick() }.padding(vertical = 12.dp),
    )
}

@Composable
private fun Heading(text: String, action: String? = null, onAction: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, fontWeight = FontWeight.ExtraBold, color = KitInk, fontSize = 15.sp, modifier = Modifier.weight(1f))
        if (action != null) Text(action, color = KitGood, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.clickable { onAction() }.padding(6.dp))
    }
}

/** The website's clock button: clock in / out and breaks for the signed-in person (GET|POST /hr/attendance/clock). */
@Composable
fun ClockCard(api: ApiClient) {
    val scope = rememberCoroutineScope()
    var clock by remember { mutableStateOf<JSONObject?>(null) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { clock = runCatching { withContext(Dispatchers.IO) { api.get("/hr/attendance/clock") } }.getOrNull() }

    fun punch(what: String) {
        busy = true
        scope.launch {
            try { clock = withContext(Dispatchers.IO) { api.send("POST", "/hr/attendance/clock/$what", JSONObject()) } }
            catch (e: Exception) { AppToast.show(e.message ?: "Something went wrong") }
            busy = false
        }
    }

    val c = clock ?: return
    val state = c.optString("state")
    val onBreak = c.optBoolean("on_break")
    fun time(key: String) = c.str(key)?.let { it.substringAfter('T').take(5) }

    CardBox {
        Text("My attendance today", fontWeight = FontWeight.ExtraBold, color = KitInk, fontSize = 15.sp)
        Text(
            when {
                state == "clocked_out" -> "Clocked out · ${time("check_in_at")} – ${time("check_out_at")} · ${hours(c.optInt("working_minutes"))}"
                state == "clocked_in" && onBreak -> "On a break since ${time("break_start_at")}"
                state == "clocked_in" -> "Clocked in at ${time("check_in_at")}"
                else -> "Not clocked in yet"
            },
            color = KitMuted, fontSize = 13.sp,
        )
        if (state == "not_clocked_in") ActionButton("Clock in", KitGood, Modifier.fillMaxWidth(), !busy) { punch("in") }
        if (state == "clocked_in") Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ActionButton(if (onBreak) "End break" else "Start break", Color(0xFF0F172A), Modifier.weight(1f), !busy) { punch(if (onBreak) "break-end" else "break-start") }
            ActionButton("Clock out", KitDanger, Modifier.weight(1f), !busy) { punch("out") }
        }
    }
}

/** One person's month: days, holidays, correction requests and salary changes (GET /hr/attendance/{id}). */
@Composable
fun EmployeeAttendanceScreen(api: ApiClient, b: Branding, userId: Int, name: String, startMonth: String, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var month by remember { mutableStateOf(startMonth) }
    var data by remember { mutableStateOf<JSONObject?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var dayForm by remember { mutableStateOf<JSONObject?>(null) }          // empty object = a new day
    var holidayForm by remember { mutableStateOf(false) }
    var correctionForm by remember { mutableStateOf(false) }
    var salaryForm by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf<Triple<String, String, () -> Unit>?>(null) }   // title, button, action

    BackHandler { onBack() }

    LaunchedEffect(month, reload) {
        error = null
        try { data = withContext(Dispatchers.IO) { api.get("/hr/attendance/$userId?month=$month") } }
        catch (e: Exception) { error = e.message ?: "Could not load" }
    }

    fun run(method: String, path: String, body: JSONObject = JSONObject()) {
        scope.launch {
            try {
                val r = withContext(Dispatchers.IO) { if (method == "DELETE") api.delete(path) else api.send(method, path, body) }
                AppToast.show((r as? JSONObject)?.optString("message").orEmpty().ifEmpty { "Done" })
                dayForm = null; holidayForm = false; correctionForm = false; salaryForm = false
                reload++
            } catch (e: Exception) { AppToast.show(e.message ?: "Something went wrong") }
        }
    }

    fun shift(by: Long) { data = null; month = YearMonth.parse(month).plusMonths(by).toString() }

    Column(Modifier.fillMaxSize().background(KitPage)) {
        HeroBar(b, name, onBack)
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("‹", fontSize = 26.sp, color = KitInk, modifier = Modifier.clickable { shift(-1) }.padding(horizontal = 16.dp))
            Text(YearMonth.parse(month).format(Month), fontWeight = FontWeight.ExtraBold, color = KitInk, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            Text("›", fontSize = 26.sp, color = KitInk, modifier = Modifier.clickable { shift(1) }.padding(horizontal = 16.dp))
        }

        val d = data
        if (d == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (error == null) com.example.gavanhomes.ui.common.EstateLoader(b.base)
                else com.example.gavanhomes.ui.common.EstateError(error, modifier = Modifier.padding(24.dp), onRetry = { reload++ })
            }
            return@Column
        }

        val can = d.optJSONObject("can") ?: JSONObject()
        val edit = can.optBoolean("edit")
        val days = d.objects("days")
        val holidays = d.objects("holidays")
        val corrections = d.objects("corrections")
        val increments = d.objects("increments")

        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 40.dp)) {
            item {
                CardBox {
                    Text(
                        "${days.count { it.str("check_in") != null }} present · ${days.count { it.optBoolean("late") }} late · ${days.count { it.optString("status") == "absent" }} absent",
                        fontWeight = FontWeight.Bold, color = KitInk,
                    )
                    Text("Worked ${hours(days.sumOf { it.optInt("working_minutes") })} · overtime ${hours(days.sumOf { it.optInt("overtime_minutes") })}", color = KitMuted, fontSize = 13.sp)
                }
            }

            item { Heading("Days", if (edit) "+ Mark a day" else null) { dayForm = JSONObject() } }
            if (days.isEmpty()) item { CardBox { Text("Nothing recorded this month.", color = KitMuted, fontSize = 13.sp) } }
            items(days, key = { "day-" + it.optString("date") }) { day ->
                CardBox(onClick = if (edit) ({ dayForm = day }) else null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(prettyDate(day.str("date")) ?: "—", fontWeight = FontWeight.Bold, color = KitInk, modifier = Modifier.weight(1f))
                        val s = day.str("status")
                        if (s != null) Pill(day.str("label") ?: s, hrStatusColor(s).copy(alpha = .14f), hrStatusColor(s))
                    }
                    Text(
                        listOfNotNull(
                            day.str("check_in")?.let { "$it – ${day.str("check_out") ?: "…"}" },
                            day.optInt("working_minutes").takeIf { it > 0 }?.let { hours(it) },
                            day.optInt("late_minutes").takeIf { it > 0 }?.let { "late by ${it}m" },
                            "WFH".takeIf { day.optBoolean("wfh") },
                        ).joinToString(" · ").ifEmpty { "No times" },
                        color = KitMuted, fontSize = 13.sp,
                    )
                }
            }

            item { Heading("Holidays", if (edit) "+ Add" else null) { holidayForm = true } }
            if (holidays.isEmpty()) item { CardBox { Text("No holidays this month.", color = KitMuted, fontSize = 13.sp) } }
            items(holidays, key = { "hol-" + it.optInt("id") }) { h ->
                CardBox {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(h.str("name") ?: "Holiday", fontWeight = FontWeight.Bold, color = KitInk)
                            Text(prettyDate(h.str("date")) ?: "", color = KitMuted, fontSize = 13.sp)
                        }
                        if (edit) Text("✕", color = KitDanger, fontWeight = FontWeight.Bold, modifier = Modifier.clickable {
                            confirm = Triple("Remove ${h.str("name")}?", "Yes, remove") { run("DELETE", "/hr/attendance/holidays/${h.optInt("id")}") }
                        }.padding(10.dp))
                    }
                }
            }

            item { Heading("Correction requests", if (can.optBoolean("request")) "+ Request" else null) { correctionForm = true } }
            if (corrections.isEmpty()) item { CardBox { Text("No requests.", color = KitMuted, fontSize = 13.sp) } }
            items(corrections, key = { "cor-" + it.optInt("id") }) { c ->
                val status = c.optString("status")
                CardBox {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(prettyDate(c.str("date")) ?: "—", fontWeight = FontWeight.Bold, color = KitInk, modifier = Modifier.weight(1f))
                        Pill(hrStatusLabel(status), hrStatusColor(status).copy(alpha = .14f), hrStatusColor(status))
                    }
                    Text("In ${c.str("check_in") ?: "—"} · Out ${c.str("check_out") ?: "—"}", color = KitInk, fontSize = 13.sp)
                    c.str("reason")?.let { Text(it, color = KitMuted, fontSize = 13.sp) }
                    c.str("remarks")?.let { Text("Remarks: $it", color = KitMuted, fontSize = 12.sp) }
                    if (status == "pending" && can.optBoolean("review")) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        val id = c.optInt("id")
                        ActionButton("Reject", KitDanger, Modifier.weight(1f)) { confirm = Triple("Reject this correction?", "Yes, reject") { run("POST", "/hr/attendance/corrections/$id/reject") } }
                        ActionButton("Approve", KitGood, Modifier.weight(1f)) { confirm = Triple("Apply these times to the day?", "Yes, approve") { run("POST", "/hr/attendance/corrections/$id/approve") } }
                    }
                }
            }

            if (edit || increments.isNotEmpty()) {
                item { Heading("Salary changes", if (edit) "+ Add" else null) { salaryForm = true } }
                if (increments.isEmpty()) item { CardBox { Text("No salary changes recorded.", color = KitMuted, fontSize = 13.sp) } }
                items(increments, key = { "inc-" + it.optInt("id") }) { i ->
                    CardBox {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("₹${com.example.gavanhomes.ui.common.indian(i.optDouble("salary"))}" + if (i.optBoolean("applied")) "" else " (scheduled)", fontWeight = FontWeight.Bold, color = KitInk)
                                Text(listOfNotNull("from " + (prettyDate(i.str("from")) ?: ""), i.str("reason")).joinToString(" · "), color = KitMuted, fontSize = 13.sp)
                            }
                            if (edit) Text("✕", color = KitDanger, fontWeight = FontWeight.Bold, modifier = Modifier.clickable {
                                confirm = Triple("Delete this salary change?", "Yes, delete") { run("DELETE", "/hr/attendance/$userId/increments/${i.optInt("id")}") }
                            }.padding(10.dp))
                        }
                    }
                }
            }
        }
    }

    dayForm?.let { day -> DaySheet(day, month, onDismiss = { dayForm = null }) { run("POST", "/hr/attendance/$userId/day", it) } }
    if (holidayForm) FormSheet("Add holiday", "Holiday name", month, onDismiss = { holidayForm = false }) { date, text, _, _ ->
        run("POST", "/hr/attendance/holidays", JSONObject().put("holiday_date", date).put("name", text))
    }
    if (correctionForm) FormSheet("Request a correction", "Reason", month, times = true, onDismiss = { correctionForm = false }) { date, text, inAt, outAt ->
        run("POST", "/hr/attendance/corrections", JSONObject().put("attendance_date", date).put("correction_reason", text)
            .put("requested_check_in", inAt ?: "").put("requested_check_out", outAt ?: ""))
    }
    if (salaryForm) SalarySheet(month, onDismiss = { salaryForm = false }) { run("POST", "/hr/attendance/$userId/increments", it) }
    confirm?.let { (title, button, action) ->
        SwalConfirm(title = title, text = "This changes the attendance records.", confirmText = button, onCancel = { confirm = null }, onConfirm = { confirm = null; action() })
    }
}

/** Today when the shown month is the current one, else its first day. */
private fun defaultDate(month: String): LocalDate = if (month == YearMonth.now().toString()) LocalDate.now() else YearMonth.parse(month).atDay(1)

@Composable
private fun DatePick(label: String, date: LocalDate, onPick: (LocalDate) -> Unit) {
    val context = LocalContext.current
    PickerField(label, prettyDate(date.toString())) { DatePickerDialog(context, { _, y, m, d -> onPick(LocalDate.of(y, m + 1, d)) }, date.year, date.monthValue - 1, date.dayOfMonth).show() }
}

@Composable
private fun TimePick(label: String, value: String?, onPick: (String) -> Unit) {
    val context = LocalContext.current
    PickerField(label, value) {
        val t = value?.let { runCatching { LocalTime.parse(it) }.getOrNull() } ?: LocalTime.of(9, 30)
        TimePickerDialog(context, { _, h, m -> onPick("%02d:%02d".format(h, m)) }, t.hour, t.minute, false).show()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SheetBox(title: String, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = KitCard) {
        Column(Modifier.imePadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = KitInk)
            content()
        }
    }
}

@Composable
private fun DaySheet(day: JSONObject, month: String, onDismiss: () -> Unit, onSave: (JSONObject) -> Unit) {
    var date by remember { mutableStateOf(day.str("date")?.let { LocalDate.parse(it) } ?: defaultDate(month)) }
    var mark by remember { mutableStateOf(when (day.optString("status")) { "absent" -> "absent"; "half_day" -> "half"; else -> "present" }) }
    var inAt by remember { mutableStateOf(day.str("check_in")) }
    var outAt by remember { mutableStateOf(day.str("check_out")) }
    var wfh by remember { mutableStateOf(day.optBoolean("wfh")) }
    var picking by remember { mutableStateOf(false) }

    SheetBox("Mark attendance", onDismiss) {
        DatePick("Date", date) { date = it }
        PickerField("Mark as", Marks.first { it.first == mark }.second) { picking = true }
        if (mark == "present" || mark == "half") {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.weight(1f)) { TimePick("Check in", inAt) { inAt = it } }
                Box(Modifier.weight(1f)) { TimePick("Check out", outAt) { outAt = it } }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Worked from home", color = KitInk, modifier = Modifier.weight(1f))
                Switch(checked = wfh, onCheckedChange = { wfh = it })
            }
        }
        ActionButton("Save", KitGood, Modifier.fillMaxWidth()) {
            val body = JSONObject().put("attendance_date", date.toString()).put("mark", mark).put("is_wfh", if ((mark == "present" || mark == "half") && wfh) 1 else 0)
            if (mark == "present" || mark == "half") { inAt?.let { body.put("check_in", it) }; outAt?.let { body.put("check_out", it) } }
            onSave(body)
        }
    }
    if (picking) ChoiceSheet("Mark as", Marks.mapIndexed { i, m -> Choice(i, m.second) }, setOf(Marks.indexOfFirst { it.first == mark }), multi = false, onDismiss = { picking = false }) { ids ->
        ids.firstOrNull()?.let { mark = Marks[it].first }
    }
}

/** A date, one line of text and (for corrections) the two times. */
@Composable
private fun FormSheet(title: String, textLabel: String, month: String, times: Boolean = false, onDismiss: () -> Unit, onSave: (String, String, String?, String?) -> Unit) {
    var date by remember { mutableStateOf(defaultDate(month)) }
    var text by remember { mutableStateOf("") }
    var inAt by remember { mutableStateOf<String?>(null) }
    var outAt by remember { mutableStateOf<String?>(null) }

    SheetBox(title, onDismiss) {
        DatePick("Date", date) { date = it }
        if (times) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.weight(1f)) { TimePick("Check in", inAt) { inAt = it } }
            Box(Modifier.weight(1f)) { TimePick("Check out", outAt) { outAt = it } }
        }
        Input(textLabel, text, { text = it })
        ActionButton("Save", KitGood, Modifier.fillMaxWidth(), text.isNotBlank()) { onSave(date.toString(), text.trim(), inAt, outAt) }
    }
}

@Composable
private fun SalarySheet(month: String, onDismiss: () -> Unit, onSave: (JSONObject) -> Unit) {
    var date by remember { mutableStateOf(defaultDate(month)) }
    var salary by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }

    SheetBox("Change salary", onDismiss) {
        Input("New monthly salary", salary, { salary = it }, keyboard = androidx.compose.ui.text.input.KeyboardType.Decimal)
        DatePick("Effective from", date) { date = it }
        Input("Reason", reason, { reason = it })
        ActionButton("Save", KitGood, Modifier.fillMaxWidth(), salary.toDoubleOrNull() != null) {
            onSave(JSONObject().put("new_salary", salary.toDouble()).put("effective_from", date.toString()).put("reason", reason.trim()))
        }
    }
}
