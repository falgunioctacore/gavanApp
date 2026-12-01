package com.example.gavanhomes.ui.leads

import com.example.gavanhomes.ui.common.AppToast

import com.example.gavanhomes.ui.common.bounceClick
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.gavanhomes.data.ApiClient
import com.example.gavanhomes.data.ApiException
import com.example.gavanhomes.data.str
import com.example.gavanhomes.ui.common.Branding
import com.example.gavanhomes.ui.common.DeleteButton
import com.example.gavanhomes.ui.common.HeroBar
import com.example.gavanhomes.ui.common.HeroButton
import com.example.gavanhomes.ui.common.HeroChips
import com.example.gavanhomes.ui.common.KitDanger
import com.example.gavanhomes.ui.common.KitGood
import com.example.gavanhomes.ui.common.KitInk
import com.example.gavanhomes.ui.common.KitMuted
import com.example.gavanhomes.ui.common.KitPage
import com.example.gavanhomes.ui.common.PillTab
import com.example.gavanhomes.ui.common.PillTabs
import com.example.gavanhomes.ui.common.ScrollTopButton
import com.example.gavanhomes.ui.common.SwalConfirm
import com.example.gavanhomes.ui.common.leaveGuard
import com.example.gavanhomes.ui.projects.form.Input
import com.example.gavanhomes.ui.projects.form.PickerField
import com.example.gavanhomes.ui.tasks.Card
import com.example.gavanhomes.ui.tasks.Fact
import com.example.gavanhomes.ui.tasks.Label
import com.example.gavanhomes.ui.tasks.Pick
import com.example.gavanhomes.ui.tasks.PhoneActions
import com.example.gavanhomes.ui.tasks.SendButton
import com.example.gavanhomes.ui.tasks.objs
import com.example.gavanhomes.ui.tasks.prettyDay
import com.example.gavanhomes.ui.tasks.statusTint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.time.LocalDate

private val Blue = Color(0xFF1E5FAE)

// ───────────────────────────── lead details ─────────────────────────────

/**
 * One lead, like the website's lead page: **Details** (call / WhatsApp, status, label, who has it, notes), **Follow-ups** (add, edit, change status, delete),
 * **Tasks** (the reminders made from follow-ups) and **Activity** (calls and meetings you log, and every change).
 * Data: GET /lead-center/{id} · POST …/quick · …/followups · …/activities · DELETE /lead-center/{id}.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun LeadDetailScreen(api: ApiClient, b: Branding, id: Int, version: Int, onBack: () -> Unit, onEdit: (Int) -> Unit, onOpenTask: (Int) -> Unit, onChanged: () -> Unit, initialTab: Int = 0, onBook: ((Int) -> Unit)? = null) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var d by remember { mutableStateOf<JSONObject?>(null) }
    var options by remember { mutableStateOf<JSONObject?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    var tab by remember { mutableIntStateOf(initialTab) }
    var busy by remember { mutableStateOf(false) }
    var askDelete by remember { mutableStateOf(false) }
    var sheet by remember { mutableStateOf<String?>(null) }                  // "assign"
    var stage by remember { mutableStateOf<Pair<String, String>?>(null) }    // a status / label picked, waiting for its remark
    var followupSheet by remember { mutableStateOf<JSONObject?>(null) }      // the follow-up being edited, or an empty object to add
    var statusFor by remember { mutableStateOf<JSONObject?>(null) }
    var deleteFollowup by remember { mutableStateOf<JSONObject?>(null) }
    var activitySheet by remember { mutableStateOf(false) }
    var activityVersion by remember { mutableIntStateOf(0) }
    var notes by remember { mutableStateOf("") }

    LaunchedEffect(id, version, attempt) {
        error = null
        try {
            val x = withContext(Dispatchers.IO) { api.detail("/lead-center/$id") }
            d = x; notes = x.optString("notes").takeIf { it != "null" }.orEmpty()
            if (options == null) options = runCatching { withContext(Dispatchers.IO) { api.detail("/projects/${x.optString("project_uuid")}/lead-center/options") } }.getOrNull()
        } catch (e: Exception) { error = e.message ?: "Could not load the lead" }
    }
    BackHandler(enabled = true) { onBack() }

    fun act(success: String?, call: () -> Unit, after: () -> Unit = {}) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                withContext(Dispatchers.IO) { call() }
                if (success != null) AppToast.show(success)
                after(); onChanged(); attempt++; activityVersion++
            } catch (e: Exception) { AppToast.show(e.message ?: "Could not save") }
            busy = false
        }
    }
    fun quick(msg: String, vararg pairs: Pair<String, Any?>) = act(msg, { api.send("POST", "/lead-center/$id/quick", JSONObject().apply { pairs.forEach { (k, v) -> put(k, v ?: JSONObject.NULL) } }) })

    Column(Modifier.fillMaxSize().background(KitPage)) {
        val x = d
        if (x == null) {
            HeroBar(b, "Lead", onBack)
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (error == null) com.example.gavanhomes.ui.common.EstateLoader(b.base)
                else com.example.gavanhomes.ui.common.EstateError(error, modifier = Modifier.padding(24.dp), onRetry = { attempt++ })
            }
            return@Column
        }
        val canEdit = x.optJSONObject("can")?.optBoolean("edit") == true
        val canDelete = x.optJSONObject("can")?.optBoolean("delete") == true
        val followups = x.objs("followups"); val tasks = x.objs("tasks")
        val pageScroll = rememberScrollState()

        Box(Modifier.weight(1f).fillMaxWidth()) {
            Column(Modifier.widthIn(max = 720.dp).align(Alignment.TopCenter).fillMaxSize().verticalScroll(pageScroll).imePadding()) {
                HeroBar(
                    b, "Lead", onBack,
                    actions = {
                        if (canEdit) { HeroButton("✎") { onEdit(id) }; Spacer(Modifier.size(8.dp)) }
                        if (canDelete) DeleteButton { askDelete = true }
                    },
                ) {
                    Column {
                        Text(x.optString("name"), color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                        Text(listOfNotNull(x.str("project"), x.str("list")).joinToString(" · "), color = Color.White.copy(alpha = .8f), fontSize = 13.sp)
                        Spacer(Modifier.height(12.dp))
                        HeroChips(*listOfNotNull(x.str("status") ?: "New", x.str("label"), x.str("source"), if (x.optBoolean("converted")) "Converted" else null).toTypedArray())
                    }
                }

                PillTabs(listOf(PillTab("Details"), PillTab("Follow-ups", followups.size), PillTab("Tasks", tasks.size), PillTab("Activity")), tab, b.base) { tab = it }

                when (tab) {
                    0 -> {
                        x.str("staff_number")?.let { who ->
                            Text("⚠ This mobile belongs to $who (staff). Check the number.", color = KitDanger, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(KitDanger.copy(alpha = .1f)).padding(12.dp))
                        }
                        Card("Contact") {
                            x.str("phone")?.let { PhoneActions(it) }
                            x.str("alt_phone")?.let { Label("Alternate number"); PhoneActions(it) }
                            Fact("Email", x.str("email"))
                            Fact("Company", x.str("company"))
                        }
                        Card("Status & label", "Where this lead stands") {
                            PickerField("Status", x.str("status") ?: "New") { if (canEdit) sheet = "status" }
                            PickerField("Label", x.str("label")) { if (canEdit) sheet = "label" }
                        }
                        Card("Assigned to") { PickerField("Owner", x.str("assignee")) { if (canEdit) sheet = "assign" } }
                        if (onBook != null && x.optJSONObject("can")?.optBoolean("book") == true) Card("Convert to Booking", "The lead's name, mobile and email are filled in. You choose the unit, amount and payment schedule.") {
                            Text("▤  Convert to Booking", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(KitGood).clickable { onBook(id) }.padding(vertical = 15.dp))
                        }
                        x.optJSONObject("booking")?.let { bk -> Card("Booking", "This lead has been converted") {
                            Fact("Booking", bk.str("ref") ?: "#" + bk.optInt("id")); Fact("Status", bk.str("status")?.replaceFirstChar { it.uppercase() }); Fact("Booked on", bk.str("date"))
                        } }
                        Card("Notes", "Anything worth remembering") {
                            Input("Notes", notes, { notes = it }, singleLine = false, readOnly = !canEdit)
                            if (canEdit && notes != x.optString("notes").takeIf { it != "null" }.orEmpty()) SendButton("Save notes", true) { quick("Notes saved", "notes" to notes.trim()) }
                        }
                        Card("About this lead") {
                            Fact("Lead list", x.str("list"))
                            Fact("Source", x.str("source"))
                            Fact("Interested in", x.str("interested_in"))
                            Fact("Preferred plot", x.str("preferred_plot"))
                            Fact("Plot size", x.str("plot_size"))
                            Fact("Budget", x.str("budget")?.toDoubleOrNull()?.let { "₹" + java.text.NumberFormat.getIntegerInstance(java.util.Locale("en", "IN")).format(it) })
                            Fact("Site visit", prettyDay(x.str("visit_date")))
                            Fact("Lost because", x.str("lost_reason"))
                            x.optJSONObject("cp")?.let { c -> Fact("Channel partner", c.optString("code") + " · " + c.optString("name") + (x.str("cp_at")?.let { t -> " · tagged $t" } ?: "")) } ?: x.str("cp_name")?.let { Fact("Channel partner", "$it (not registered)") }
                            Fact("Customer", x.str("customer"))
                            Fact("Created", listOfNotNull(prettyDay(x.str("created_at")), x.str("created_by")?.let { "by $it" }).joinToString(" "))
                        }
                    }

                    1 -> {
                        if (canEdit) Text(
                            "+  Add follow-up", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(com.example.gavanhomes.ui.common.KitInkFill).clickable { followupSheet = JSONObject() }.padding(vertical = 14.dp),
                        )
                        if (followups.isEmpty()) Text("No follow-ups yet.", color = KitMuted, fontSize = 14.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(24.dp))
                        followups.forEach { f ->
                            FollowupCard(f, options, onStatus = if (f.optBoolean("can_status")) ({ statusFor = f }) else null, onEdit = if (f.optBoolean("can_edit")) ({ followupSheet = f }) else null, onDelete = if (f.optBoolean("can_edit")) ({ deleteFollowup = f }) else null)
                        }
                    }

                    2 -> {
                        if (tasks.isEmpty()) Text("No tasks yet — a follow-up creates one.", color = KitMuted, fontSize = 14.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(24.dp))
                        tasks.forEach { t ->
                            val tc = statusTint(t.optString("status"))
                            Row(
                                Modifier.padding(horizontal = 16.dp, vertical = 5.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(com.example.gavanhomes.ui.common.KitCard).bounceClick { onOpenTask(t.optInt("id")) }.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(t.optString("name"), color = KitInk, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    Text(listOfNotNull(t.str("priority"), prettyDay(t.str("due_date"))?.let { "Due $it" }, t.objs("assignees").takeIf { false }?.let { "" }).joinToString(" · "), color = KitMuted, fontSize = 12.sp)
                                }
                                Chip(t.optString("status"), tc)
                            }
                        }
                    }

                    else -> LeadActivity(api, b, id, activityVersion, canEdit, onLog = { activitySheet = true })
                }
                Spacer(Modifier.height(28.dp))
            }
            ScrollTopButton(pageScroll)
        }

        if (sheet == "status") ChoiceSheet("Status", options?.objs("statuses").orEmpty().map { Choice(it.optString("name"), it.optString("name"), tint(it.str("color"))) }, x.str("status"), b, onClose = { sheet = null }) { sheet = null; if (it != x.optString("status")) stage = "status" to it }
        if (sheet == "label") ChoiceSheet("Label", options?.objs("labels").orEmpty().map { Choice(it.optString("name"), it.optString("name"), labelTintOf(options, it.optString("name"))) }, x.str("label"), b, allowNone = true, onClose = { sheet = null }) { sheet = null; if (it != x.optString("label")) { if (it.isBlank()) quick("Label removed", "label" to null) else stage = "label" to it } }
        stage?.let { (field, value) -> RemarkSheet((if (field == "status") "Status" else "Label") + " → " + value, onClose = { stage = null }) { remark ->
            stage = null
            quick(if (field == "status") "Status changed" else "Label changed", field to value, "remark" to remark)
        } }
        if (sheet == "assign") PersonChoiceSheet("Assign to", options?.objs("users").orEmpty().map { Choice(it.optInt("id").toString(), it.optString("name")) }, x.optInt("assigned_to").takeIf { it > 0 }?.toString(), b, onClose = { sheet = null }) {
            sheet = null; quick("Assigned", "assigned_to" to it.toIntOrNull())
        }
        followupSheet?.let { f -> FollowupSheet(b, options, f, onClose = { followupSheet = null }) { body ->
            followupSheet = null
            if (f.has("id")) act("Follow-up saved", { api.send("PUT", "/lead-center/$id/followups/${f.optInt("id")}", body) })
            else act("Follow-up added", { api.send("POST", "/lead-center/$id/followups", body) })
        } }
        statusFor?.let { f -> StatusSheet(b, options, f, onClose = { statusFor = null }) { status, note ->
            statusFor = null
            act("Follow-up marked ${status}", { api.send("POST", "/lead-center/$id/followups/${f.optInt("id")}/status", JSONObject().put("status", status).put("notes", note)) })
        } }
        if (activitySheet) ActivitySheet(onClose = { activitySheet = false }) { body ->
            activitySheet = false
            act("Activity logged", { api.send("POST", "/lead-center/$id/activities", body) })
        }
        deleteFollowup?.let { f -> SwalConfirm(
            title = "Delete this follow-up?", text = "Its reminder task goes too, unless it was already completed.", confirmText = "Yes, delete it",
            onConfirm = { deleteFollowup = null; act("Follow-up deleted", { api.delete("/lead-center/$id/followups/${f.optInt("id")}") }) }, onCancel = { deleteFollowup = null },
        ) }
        if (askDelete) SwalConfirm(
            title = "Delete this lead?", text = "It will be removed from the project.", confirmText = "Yes, delete it",
            onConfirm = { askDelete = false; act("Lead deleted", { api.delete("/lead-center/$id") }) { onBack() } }, onCancel = { askDelete = false },
        )
    }
}

@Composable
internal fun SmallAction(label: String, c: Color, onClick: () -> Unit) {
    Text(label, color = c, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(c.copy(alpha = .1f)).clickable { onClick() }.padding(horizontal = 12.dp, vertical = 7.dp))
}

private fun pickDateTime(context: android.content.Context, current: String, set: (String) -> Unit) {
    val date = runCatching { LocalDate.parse(current.take(10)) }.getOrDefault(LocalDate.now())
    DatePickerDialog(context, { _, y, m, day ->
        val picked = LocalDate.of(y, m + 1, day).toString()
        val h = current.drop(11).take(2).toIntOrNull() ?: 10; val mi = current.drop(14).take(2).toIntOrNull() ?: 0
        TimePickerDialog(context, { _, hh, mm -> set("$picked %02d:%02d".format(hh, mm)) }, h, mi, true).show()
    }, date.year, date.monthValue - 1, date.dayOfMonth).show()
}

/** Add / edit a follow-up: type, when, who, what to say. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun FollowupSheet(b: Branding, options: JSONObject?, f: JSONObject, onClose: () -> Unit, onSave: (JSONObject) -> Unit) {
    val context = LocalContext.current
    var type by remember { mutableStateOf(f.optString("type").takeIf { it.isNotBlank() && it != "null" } ?: options?.objs("followup_types")?.firstOrNull()?.optString("name").orEmpty()) }
    var at by remember { mutableStateOf(f.optString("at").takeIf { it != "null" }.orEmpty()) }
    var remarks by remember { mutableStateOf(f.optString("remarks").takeIf { it != "null" }.orEmpty()) }
    var assignee by remember { mutableIntStateOf(f.optInt("assigned_to")) }
    var pickAssignee by remember { mutableStateOf(false) }
    // a type the list doesn't have is a custom one ("Other…"), typed in
    val knownTypes = options?.objs("followup_types").orEmpty().map { it.optString("name") }
    var other by remember { mutableStateOf(type.isNotBlank() && type !in knownTypes) }
    var custom by remember { mutableStateOf(if (type !in knownTypes) type else "") }
    var fstatus by remember { mutableStateOf("pending") }                  // a new follow-up can start as pending / completed / missed / rescheduled, like the website's
    val finalType = if (other) custom.trim() else type
    ModalBottomSheet(onDismissRequest = onClose, containerColor = com.example.gavanhomes.ui.common.KitCard, sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.navigationBarsPadding().imePadding().padding(horizontal = 20.dp).padding(bottom = 16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(if (f.has("id")) "Edit follow-up" else "Add follow-up", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = KitInk)
            Label("Type")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                options?.objs("followup_types").orEmpty().forEach { t -> Pick(t.optString("name"), !other && type == t.optString("name"), Blue) { other = false; type = t.optString("name") } }
                Pick("Other…", other, Blue) { other = true }
            }
            if (other) Input("Custom type", custom, { custom = it })
            if (!f.has("id")) {
                Label("Status")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("pending" to "Pending", "completed" to "Completed", "missed" to "Missed", "rescheduled" to "Rescheduled").forEach { (key, label) -> Pick(label, fstatus == key, if (key == "completed") KitGood else if (key == "missed") KitDanger else Blue) { fstatus = key } }
                }
            }
            PickerField("When", whenLabel(at)) { pickDateTime(context, at) { at = it } }
            PickerField("Assign to", options?.objs("users")?.firstOrNull { it.optInt("id") == assignee }?.optString("name")) { pickAssignee = true }
            Input("Remarks", remarks, { remarks = it }, singleLine = false)
            SendButton(if (f.has("id")) "Save follow-up" else "Add follow-up", finalType.isNotBlank()) {
                onSave(JSONObject().put("followup_type", finalType).put("remarks", remarks.trim().ifBlank { JSONObject.NULL }).put("next_followup_at", at.ifBlank { JSONObject.NULL })
                    .put("assigned_to", if (assignee > 0) assignee else JSONObject.NULL).apply { if (f.has("status")) put("status", f.optString("status")) else put("status", fstatus) })
            }
        }
    }
    if (pickAssignee) PersonChoiceSheet("Assign to", options?.objs("users").orEmpty().map { Choice(it.optInt("id").toString(), it.optString("name")) }, assignee.takeIf { it > 0 }?.toString(), b, allowNone = true, onClose = { pickAssignee = false }) {
        pickAssignee = false; assignee = it.toIntOrNull() ?: 0
    }
}

/** Change a follow-up's status; the website requires a note with it. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun StatusSheet(b: Branding, options: JSONObject?, f: JSONObject, onClose: () -> Unit, onSave: (String, String) -> Unit) {
    var status by remember { mutableStateOf(f.optString("status", "pending")) }
    var note by remember { mutableStateOf("") }
    ModalBottomSheet(onDismissRequest = onClose, containerColor = com.example.gavanhomes.ui.common.KitCard, sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.navigationBarsPadding().imePadding().padding(horizontal = 20.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Change status", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = KitInk)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("pending", "completed", "missed", "rescheduled").forEach { s ->
                    val c = tint(options?.objs("followup_statuses")?.firstOrNull { it.optString("slug") == s }?.str("color"), when (s) { "completed" -> KitGood; "missed" -> KitDanger; else -> Blue })
                    Pick(s.replaceFirstChar { it.uppercase() }, status == s, c) { status = s }
                }
            }
            Input("Note (required)", note, { note = it }, singleLine = false)
            SendButton("Update status", note.isNotBlank()) { onSave(status, note.trim()) }
        }
    }
}

private val ActivityTypes = listOf("Call", "Meeting", "Email", "WhatsApp", "Site Visit", "Note")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ActivitySheet(onClose: () -> Unit, onSave: (JSONObject) -> Unit) {
    val context = LocalContext.current
    var type by remember { mutableStateOf("Call") }
    var at by remember { mutableStateOf(LocalDate.now().toString() + " 00:00") }
    var note by remember { mutableStateOf("") }
    var tag by remember { mutableStateOf("") }
    ModalBottomSheet(onDismissRequest = onClose, containerColor = com.example.gavanhomes.ui.common.KitCard, sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.navigationBarsPadding().imePadding().padding(horizontal = 20.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Log an activity", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = KitInk)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { ActivityTypes.forEach { t -> Pick(t, type == t, Blue) { type = t } } }
            PickerField("When", whenLabel(at) ?: at.take(10)) { pickDateTime(context, at) { at = it } }
            Input("Note", note, { note = it }, singleLine = false)
            Input("Tag (optional)", tag, { tag = it })
            SendButton("Log activity", true) {
                onSave(JSONObject().put("activity_type", type).put("activity_date", at.take(10)).put("activity_time", at.drop(11).take(5)).put("note", note.trim().ifBlank { JSONObject.NULL }).put("tag", tag.trim().ifBlank { JSONObject.NULL }))
            }
        }
    }
}

/** The lead's activity feed — logged calls / meetings and every change — 15 at a time. */
@Composable
private fun LeadActivity(api: ApiClient, b: Branding, id: Int, version: Int, canEdit: Boolean, onLog: () -> Unit) {
    val rows = remember { mutableStateListOf<JSONObject>() }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var page by remember { mutableIntStateOf(1) }
    var lastPage by remember { mutableIntStateOf(1) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    suspend fun load(p: Int) {
        loading = true; error = null
        try {
            val r = withContext(Dispatchers.IO) { api.get("/lead-center/$id/activities?page=$p") }
            if (p == 1) rows.clear()
            rows.addAll(r.objs("data")); page = r.optInt("current_page", p); lastPage = r.optInt("last_page", 1)
        } catch (e: Exception) { error = e.message ?: "Could not load the activity" }
        loading = false
    }
    LaunchedEffect(id, version) { load(1) }

    if (canEdit) Text(
        "+  Log activity", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, textAlign = TextAlign.Center,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(com.example.gavanhomes.ui.common.KitInkFill).clickable { onLog() }.padding(vertical = 14.dp),
    )
    Card("Activity", "Who did what, and when") {
        if (loading && rows.isEmpty()) Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) { com.example.gavanhomes.ui.common.EstateLoader(b.base) }
        error?.let { Text(it, color = KitDanger, fontSize = 13.sp) }
        if (!loading && rows.isEmpty() && error == null) Text("No activity yet.", color = KitMuted, fontSize = 14.sp)
        rows.forEach { a ->
            val manual = a.optString("kind") == "activity"
            val tintC = if (manual) Blue else when (a.optString("event")) { "created", "followup_created" -> KitGood; "deleted", "followup_deleted" -> KitDanger; else -> Color(0xFFC47A1A) }
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(com.example.gavanhomes.ui.common.KitSoft).padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Chip(if (manual) a.optString("activity_type") else a.optString("event").replace('_', ' ').replaceFirstChar { it.uppercase() }, tintC)
                    a.str("tag")?.let { Spacer(Modifier.size(6.dp)); Chip(it, KitMuted) }
                }
                Text("${a.optString("user")} · ${a.optString("when")}", color = KitMuted, fontSize = 12.sp)
                if (manual) a.str("note")?.let { Text(it, color = KitInk, fontSize = 13.sp, lineHeight = 18.sp) }
                else {
                    val new = a.optJSONObject("new_values"); val old = a.optJSONObject("old_values")
                    new?.keys()?.asSequence()?.filter { it !in setOf("updated_at", "created_at", "site_id", "followup_id") }?.take(6)?.forEach { k ->
                        val nv = new.opt(k)?.toString()?.takeIf { it != "null" }; val ov = old?.opt(k)?.toString()?.takeIf { it != "null" }
                        Text(k.replace('_', ' ').replaceFirstChar { it.uppercase() } + ": " + (if (ov != null) "$ov → " else "") + (nv ?: "—"), color = KitInk, fontSize = 12.sp, lineHeight = 17.sp)
                    }
                }
            }
        }
        if (rows.isNotEmpty() && page < lastPage && !loading) {
            // started from the screen's own scope: the button leaves the screen while the page loads, which would cancel a coroutine started inside it
            com.example.gavanhomes.ui.common.LoadMoreOnScroll(page) { scope.launch { load(page + 1) } }
        }
    }
}

// ───────────────────────────── create / edit ─────────────────────────────

/** New lead / edit lead — the website's lead form. Data: GET …/lead-center/options · GET /lead-center/{id} · POST …/lead-center · PUT /lead-center/{id}. */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun LeadFormScreen(api: ApiClient, b: Branding, uuid: String, id: Int?, onBack: () -> Unit, onSaved: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val editing = id != null

    var options by remember { mutableStateOf<JSONObject?>(null) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var alt by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var company by remember { mutableStateOf("") }
    var source by remember { mutableStateOf("") }
    var interested by remember { mutableStateOf("") }
    var listId by remember { mutableIntStateOf(0) }
    var status by remember { mutableStateOf("") }
    var label by remember { mutableStateOf("") }
    var assignee by remember { mutableIntStateOf(0) }
    var notes by remember { mutableStateOf("") }
    var errors by com.example.gavanhomes.ui.common.rememberErrorsState()
    var banner by com.example.gavanhomes.ui.common.rememberBannerState()
    var saving by remember { mutableStateOf(false) }
    var sheet by remember { mutableStateOf<String?>(null) }           // list · assignee · source · interest
    var customSource by remember { mutableStateOf(false) }            // "Other": the source is typed
    var customCp by remember { mutableStateOf(false) }                 // the partner is not in the list: their name is typed
    var cpId by remember { mutableIntStateOf(0) }                      // the Channel Partner who gave the lead (registered, approved)
    var cpName by remember { mutableStateOf("") }                      // … or a partner who is not registered with us yet
    var dup by remember { mutableStateOf<JSONObject?>(null) }         // this mobile is already a lead: a warning, before a commission dispute starts
    var customInterest by remember { mutableStateOf(false) }          // "Other": what the lead is interested in is typed
    var plotSize by remember { mutableStateOf("") }
    var plotUnit by remember { mutableStateOf("sq.ft") }
    var oldPlotSize by remember { mutableStateOf("") }                 // a size typed before there was a number and a unit
    var unitId by remember { mutableIntStateOf(0) }                    // the preferred plot, picked from inventory
    var preferred by remember { mutableStateOf("") }                   // … or described
    var forceStaff by remember { mutableStateOf(false) }               // the number is a staff member's: add it anyway
    var initial by remember { mutableStateOf<List<Any>?>(null) }
    fun snapshot(): List<Any> = listOf(name, phone, alt, email, company, source, interested, listId, status, label, assignee, notes, cpId, cpName, plotSize, plotUnit, unitId, preferred)
    fun s(v: String?) = v?.takeIf { it != "null" }.orEmpty()

    LaunchedEffect(attempt) {
        loadError = null
        try {
            val x0 = if (id != null) withContext(Dispatchers.IO) { api.detail("/lead-center/$id") } else null
            val o = withContext(Dispatchers.IO) { api.detail("/projects/$uuid/lead-center/options" + (x0?.optInt("preferred_inventory_id")?.takeIf { it > 0 }?.let { "?keep_unit=$it" } ?: "")) }
            if (x0 != null) {
                val x = x0
                unitId = x.optInt("preferred_inventory_id"); preferred = if (unitId > 0) "" else s(x.optString("preferred_plot"))
                plotSize = s(x.optString("plot_size_value")).removeSuffix(".0"); plotUnit = s(x.optString("plot_size_unit")).ifBlank { "sq.ft" }
                oldPlotSize = if (plotSize.isBlank()) s(x.optString("plot_size")) else ""
                name = s(x.optString("name")); phone = s(x.optString("phone")); alt = s(x.optString("alt_phone")); email = s(x.optString("email")); company = s(x.optString("company"))
                source = s(x.optString("source")); interested = s(x.optString("interested_in")); listId = x.optInt("list_id"); status = s(x.optString("status")); label = s(x.optString("label"))
                assignee = x.optInt("assigned_to"); notes = s(x.optString("notes")); cpId = x.optInt("cp_id"); cpName = s(x.optString("cp_name"))
            } else listId = o.optInt("default_list_id")
            options = o
        } catch (e: Exception) { loadError = e.message ?: "Could not load the form" }
        initial = snapshot()
    }

    LaunchedEffect(phone) {
        dup = null
        if (phone.length != 10) return@LaunchedEffect
        kotlinx.coroutines.delay(350)
        dup = runCatching { withContext(Dispatchers.IO) { api.get("/projects/$uuid/lead-center/duplicate?phone=$phone" + (if (id != null) "&except=$id" else "")) } }.getOrNull()?.optJSONObject("data")
    }

    fun save() {
        val problems = mutableMapOf<String, String>()
        val isCp = source.contains("channel partner", true)
        if (isCp && cpId <= 0 && cpName.isBlank()) problems["cp_id"] = "Pick the channel partner, or type the name if they are not registered"
        if (name.isBlank()) problems["client_name"] = "Enter the client's name"
        if (!Regex("^\\d{10}$").matches(phone)) problems["phone_number"] = "Enter a 10-digit mobile number."
        if (alt.isNotBlank() && !Regex("^\\d{10}$").matches(alt)) problems["alternate_phone_number"] = "Enter a 10-digit mobile number."
        if (source.isBlank()) problems["lead_source"] = "Enter where the lead came from"
        if (plotSize.isNotBlank() && plotSize.toDoubleOrNull() == null) problems["plot_size_value"] = "Enter the plot size as a number."
        if (problems.isNotEmpty()) { errors = problems; banner = problems.values.first(); return }
        val nul = JSONObject.NULL
        val body = JSONObject().put("client_name", name.trim()).put("phone_number", phone).put("alternate_phone_number", alt.ifBlank { nul }).put("email", email.trim().ifBlank { nul })
            .put("company_name", company.trim().ifBlank { nul }).put("lead_source", source.trim()).put("interested_in", interested.trim().ifBlank { nul }).put("list_id", if (listId > 0) listId else nul)
            .put("plot_size_value", plotSize.toDoubleOrNull() ?: nul).put("plot_size_unit", plotUnit)
            .put("preferred_inventory_id", if (unitId > 0) unitId else nul).apply { if (unitId <= 0) put("preferred_plot", preferred.trim().ifBlank { nul }); if (forceStaff) put("force_duplicate", true) }
            .put("cp_id", if (isCp && cpId > 0) cpId else nul).put("cp_name", if (isCp && cpId <= 0) cpName.trim().ifBlank { nul } else nul)
            .put("status", status.ifBlank { nul }).put("label", label.ifBlank { nul }).put("assigned_to", if (assignee > 0) assignee else nul).put("notes", notes.trim().ifBlank { nul })
        errors = emptyMap(); banner = null; saving = true
        scope.launch {
            try {
                withContext(Dispatchers.IO) { if (id != null) api.send("PUT", "/lead-center/$id", body) else api.send("POST", "/projects/$uuid/lead-center", body) }
                AppToast.show(if (editing) "Lead saved" else "Lead created")
                onSaved()
            } catch (e: ApiException) {
                errors = e.errors; banner = e.errors.values.firstOrNull { it.isNotBlank() } ?: e.message
            } catch (e: Exception) { banner = e.message ?: "Could not save" }
            saving = false
        }
    }

    val back = leaveGuard(initial != null && snapshot() != initial, onBack)
    Column(Modifier.fillMaxSize().background(KitPage)) {
        HeroBar(b, if (editing) "Edit lead" else "New lead", back, compact = true)
        val o = options
        when {
            loadError != null -> com.example.gavanhomes.ui.common.EstateError(loadError, modifier = Modifier.weight(1f).fillMaxWidth().padding(24.dp), onRetry = { attempt++ })
            o == null -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { com.example.gavanhomes.ui.common.EstateLoader(b.base) }
            else -> {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                    Column(Modifier.widthIn(max = 720.dp).fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(vertical = 8.dp)) {
                        banner?.let { Text("• $it", color = KitDanger, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(KitDanger.copy(alpha = .1f)).padding(12.dp)) }

                        Card("Who is the lead?", "Name and how to reach them") {
                            Input("Client name", name, { name = it }, errors["client_name"])
                            Input("Mobile number", phone, { phone = it.filter(Char::isDigit).take(10); forceStaff = false }, errors["phone_number"], keyboard = KeyboardType.Phone)
                            if (!editing && (forceStaff || errors["phone_number"]?.contains("(staff)") == true)) Pick(if (forceStaff) "✓ Add anyway" else "Add anyway", forceStaff, KitDanger) { forceStaff = !forceStaff }
                            dup?.let { d -> Text("⚠ " + d.optString("message"), color = com.example.gavanhomes.ui.common.KitDanger, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(com.example.gavanhomes.ui.common.KitDanger.copy(alpha = .1f)).padding(12.dp)) }
                            Input("Alternate number", alt, { alt = it.filter(Char::isDigit).take(10) }, errors["alternate_phone_number"], keyboard = KeyboardType.Phone)
                            Input("Email", email, { email = it }, errors["email"], keyboard = KeyboardType.Email)
                            Input("Company", company, { company = it })
                        }
                        Card("Where from?", "Source, list and interest") {
                            val sources = o.optJSONArray("sources")?.let { a -> (0 until a.length()).map { a.getString(it) } }.orEmpty().filter { it != "Import" }
                            PickerField("Lead source", source.ifBlank { null }, errors["lead_source"]) { sheet = "source" }
                            if (customSource || (source.isNotBlank() && source !in sources)) Input("Type the source", source.takeIf { it != "Other" }.orEmpty(), { source = it }, errors["lead_source"])
                            if (source.contains("channel partner", true)) {
                                val picked = o.objs("cps").firstOrNull { it.optInt("id") == cpId }
                                PickerField("Channel partner (CP)", when {
                                    picked != null -> picked.optString("code") + " · " + picked.optString("name") + "  ✓ Registered"
                                    cpName.isNotBlank() -> cpName + "  (not registered)"
                                    else -> null
                                }, errors["cp_id"]) { sheet = "cp" }
                                if (cpId <= 0 && (cpName.isNotBlank() || customCp)) Input("Partner name (not registered with us)", cpName, { cpName = it })
                            }
                            PickerField("Lead list", o.objs("lists").firstOrNull { it.optInt("id") == listId }?.optString("name") ?: "General", errors["list_id"]) { sheet = "list" }
                            val units = o.optJSONArray("units")?.let { a -> (0 until a.length()).map { a.getString(it) } }.orEmpty()
                            if (units.isNotEmpty()) PickerField("Interested in (plot / unit)", interested.ifBlank { null }) { sheet = "interest" }
                            if (units.isEmpty() || customInterest || (interested.isNotBlank() && interested !in units)) Input("Interested in", interested, { interested = it }, singleLine = false)
                        }
                        Card("Plot wanted", "Pick from the available inventory, or describe it") {
                            Input("Plot size", plotSize, { plotSize = it.filter { c -> c.isDigit() || c == '.' }.take(10) }, errors["plot_size_value"], keyboard = KeyboardType.Decimal)
                            if (oldPlotSize.isNotBlank()) Text("Typed earlier: $oldPlotSize — it stays until you enter a number.", color = KitMuted, fontSize = 12.sp)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                o.optJSONArray("plot_units")?.let { a -> (0 until a.length()).map { a.getString(it) } }.orEmpty().forEach { u -> Pick(u, plotUnit == u, b.base) { plotUnit = u } }
                            }
                            PickerField("Preferred plot / unit", o.objs("inventory").firstOrNull { it.optInt("id") == unitId }?.optString("label") ?: "Not picked from inventory", errors["preferred_inventory_id"]) { sheet = "unit" }
                            if (unitId <= 0) Input("Or describe it", preferred, { preferred = it.take(120) })
                        }
                        Card("Status & owner") {
                            Label("Status")
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Pick("None", status.isEmpty(), KitMuted) { status = "" }
                                o.objs("statuses").forEach { st -> Pick(st.optString("name"), status == st.optString("name"), tint(st.str("color"))) { status = st.optString("name") } }
                            }
                            Label("Label")
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Pick("None", label.isEmpty(), KitMuted) { label = "" }
                                o.objs("labels").forEach { l -> Pick(l.optString("name"), label == l.optString("name"), labelTintOf(o, l.optString("name"))) { label = l.optString("name") } }
                            }
                            PickerField("Assigned to", o.objs("users").firstOrNull { it.optInt("id") == assignee }?.optString("name")
                                ?: if (editing) "Keep the current owner" else if (o.optBoolean("me_is_sales")) "Me" else "Automatic — next sales person") { sheet = "assignee" }
                        }
                        Card("Notes") { Input("Notes", notes, { notes = it }, singleLine = false) }
                        Spacer(Modifier.height(12.dp))
                    }
                }
                Box(Modifier.fillMaxWidth().background(com.example.gavanhomes.ui.common.KitCard).navigationBarsPadding().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 6.dp)) {
                    Text(
                        if (saving) "Saving…" else if (editing) "Save lead" else "Create lead", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(if (saving) KitMuted else b.base).clickable(enabled = !saving) { save() }.padding(vertical = 15.dp),
                    )
                }
                if (sheet == "source") ChoiceSheet("Lead source", (o.optJSONArray("sources")?.let { a -> (0 until a.length()).map { a.getString(it) } }.orEmpty().filter { it != "Import" }).map { Choice(it, it) }, source.takeIf { it.isNotBlank() }, b, onClose = { sheet = null }) { sheet = null; if (it == "Other") { customSource = true; source = "" } else { customSource = false; source = it } }
                if (sheet == "cp") ChoiceSheet("Channel partner (CP)", o.objs("cps").map { Choice(it.optInt("id").toString(), it.optString("code") + " · " + it.optString("name") + (it.str("firm")?.let { f -> " · $f" } ?: "") + "  ✓ Registered") } + Choice("none", "Not registered with us — type the name"), cpId.takeIf { it > 0 }?.toString(), b, onClose = { sheet = null }) { sheet = null; if (it == "none") { cpId = 0; customCp = true } else { cpId = it.toIntOrNull() ?: 0; cpName = ""; customCp = false } }
                if (sheet == "interest") ChoiceSheet("Interested in", (listOf("Not decided yet") + (o.optJSONArray("units")?.let { a -> (0 until a.length()).map { a.getString(it) } }.orEmpty()) + "Other…").map { Choice(it, it) }, interested.takeIf { it.isNotBlank() }, b, onClose = { sheet = null }) { sheet = null; when (it) { "Not decided yet" -> { customInterest = false; interested = "" }; "Other…" -> { customInterest = true; interested = "" }; else -> { customInterest = false; interested = it } } }
                if (sheet == "list") ChoiceSheet("Lead list", o.objs("lists").map { Choice(it.optInt("id").toString(), it.optString("name")) }, listId.takeIf { it > 0 }?.toString(), b, onClose = { sheet = null }) { sheet = null; listId = it.toIntOrNull() ?: 0 }
                if (sheet == "unit") ChoiceSheet("Preferred plot / unit", listOf(Choice("0", "Not picked from inventory")) + o.objs("inventory").map { Choice(it.optInt("id").toString(), it.optString("label")) }, unitId.toString(), b, onClose = { sheet = null }) { sheet = null; unitId = it.toIntOrNull() ?: 0 }
                if (sheet == "assignee") PersonChoiceSheet("Assigned to", o.objs("users").map { Choice(it.optInt("id").toString(), it.optString("name")) }, assignee.takeIf { it > 0 }?.toString(), b, allowNone = true, onClose = { sheet = null }) { sheet = null; assignee = it.toIntOrNull() ?: 0 }
            }
        }
    }
}
