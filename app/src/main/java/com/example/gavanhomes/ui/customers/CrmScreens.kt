package com.example.gavanhomes.ui.customers

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.gavanhomes.data.ApiClient
import com.example.gavanhomes.data.ApiException
import com.example.gavanhomes.data.FormPart
import com.example.gavanhomes.data.str
import com.example.gavanhomes.ui.common.AppToast
import com.example.gavanhomes.ui.common.Branding
import com.example.gavanhomes.ui.common.Downloads
import com.example.gavanhomes.ui.common.KitDanger
import com.example.gavanhomes.ui.common.KitGood
import com.example.gavanhomes.ui.common.KitInk
import com.example.gavanhomes.ui.common.KitMuted
import com.example.gavanhomes.ui.inventory.DatePick
import com.example.gavanhomes.ui.inventory.InvAmber
import com.example.gavanhomes.ui.inventory.InvBlue
import com.example.gavanhomes.ui.inventory.rupees
import com.example.gavanhomes.ui.leads.SmallAction
import com.example.gavanhomes.ui.procurement.ActionButton
import com.example.gavanhomes.ui.projects.form.Input
import com.example.gavanhomes.ui.projects.form.PickedFile
import com.example.gavanhomes.ui.projects.form.PickerField
import com.example.gavanhomes.ui.projects.form.readPicked
import com.example.gavanhomes.ui.tasks.Card
import com.example.gavanhomes.ui.tasks.Label
import com.example.gavanhomes.ui.tasks.Pick
import com.example.gavanhomes.ui.tasks.objs
import com.example.gavanhomes.ui.tasks.prettyDay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.time.LocalDate

private fun JSONObject.words(k: String): List<String> = optJSONArray(k)?.let { a -> (0 until a.length()).map { a.getString(it) } }.orEmpty()

/** Saves a server-made file to Downloads and says so. */
internal fun fetchFile(context: Context, scope: kotlinx.coroutines.CoroutineScope, api: ApiClient, path: String, label: String) {
    AppToast.show("Preparing $label…")
    scope.launch {
        try {
            val (served, bytes) = withContext(Dispatchers.IO) { api.download(path) }
            val name = if (served == "export") "$label.pdf" else served
            val mime = android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(name.substringAfterLast('.', "").lowercase()) ?: "application/octet-stream"
            val uri = withContext(Dispatchers.IO) { Downloads.save(context, name, mime, bytes) }
            Downloads.notifyReady(context, "$label ready", name, mime, uri)
            AppToast.show("$label saved to Downloads/GavanHomes")
        } catch (e: Exception) { AppToast.show(e.message ?: "Could not download") }
    }
}

/**
 * Where a booking stands (the website's CRM rules): details still pending, approval and cancel-before-approval, the payment schedule with
 * its receipts, the document checklist (upload, check), the closing steps after full payment and their letters.
 * Data: GET /customer-center/bookings/{id}/status.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BookingCrmCards(api: ApiClient, b: Branding, id: Int, version: Int, onChanged: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var d by remember { mutableStateOf<JSONObject?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    var ask by remember { mutableStateOf<String?>(null) }          // approve · send_back · cancel
    var step by remember { mutableStateOf<String?>(null) }         // agreement · sale_deed · possession · handover
    var uploadFor by remember { mutableIntStateOf(0) }             // the document being uploaded
    LaunchedEffect(id, version, attempt) { d = runCatching { withContext(Dispatchers.IO) { api.detail("/customer-center/bookings/$id/status") } }.getOrNull() }
    val picker = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.GetContent()) { uri ->
        val doc = uploadFor
        uri?.let { readPicked(context, it, 10) }?.let { f ->
            scope.launch {
                AppToast.show("Uploading ${f.name}…")
                try {
                    val r = withContext(Dispatchers.IO) { api.sendForm("/customer-center/bookings/$id/documents/$doc", listOf(FormPart("file", fileName = f.name, mime = f.mime, bytes = f.bytes))) }
                    AppToast.show(r.str("message") ?: "Uploaded"); attempt++
                } catch (e: Exception) { AppToast.show(e.message ?: "Could not upload") }
            }
        }
    }
    val x = d ?: return
    val can = x.optJSONObject("can") ?: JSONObject()
    fun send(call: () -> JSONObject) {
        scope.launch {
            try { val r = withContext(Dispatchers.IO) { call() }; AppToast.show(r.str("message") ?: "Saved"); ask = null; step = null; attempt++; onChanged() }
            catch (e: Exception) { AppToast.show(e.message ?: "Could not save") }
        }
    }

    val missing = x.words("missing")
    if (missing.isNotEmpty()) Card("Pending details", if (x.optBoolean("locked")) "Approval, receipts and letters open when these are filled in" else "Please complete these") {
        missing.forEach { Text("• $it", color = KitDanger, fontSize = 14.sp) }
    }
    val waiting = x.str("waiting_for")
    val remark = x.str("remark")
    if (waiting != null || remark != null || can.optBoolean("cancel")) Card(if (waiting != null) "Waiting for approval" else "Approval") {
        waiting?.let { Text("By $it. Whoever made the booking cannot approve it.", color = KitMuted, fontSize = 13.sp) }
        remark?.let { Text("Remark: $it", color = KitInk, fontSize = 14.sp) }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (can.optBoolean("approve")) ActionButton("✓  Approve", KitGood) { ask = "approve" }
            if (can.optBoolean("send_back")) ActionButton("↩  Send back", InvAmber) { ask = "send_back" }
            if (can.optBoolean("cancel")) ActionButton("✕  Cancel booking", KitDanger) { ask = "cancel" }
        }
    }

    val schedule = x.objs("schedule")
    if (schedule.isNotEmpty()) Card("Payment schedule", if (x.optBoolean("fully_paid")) "Fully paid" else null) {
        schedule.forEach { l ->
            Column(Modifier.fillMaxWidth()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(l.optString("name"), color = KitInk, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    Text(rupees(l.optDouble("amount", 0.0)), color = KitInk, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                }
                val receipts = l.words("receipts")
                val state = when (l.optString("status")) { "paid" -> "Paid"; "overdue" -> "Overdue"; "due" -> "Due"; "part" -> "Part paid"; else -> "Not yet due" }
                Text(listOfNotNull(state, l.str("due_date")?.let { prettyDay(it) } ?: l.str("when"), if (l.optDouble("paid", 0.0) > 0) "received " + rupees(l.optDouble("paid", 0.0)) else null, receipts.joinToString(", ").ifBlank { null }).joinToString(" · "),
                    color = if (l.optString("status") == "overdue") KitDanger else KitMuted, fontSize = 12.sp)
            }
        }
    }

    val documents = x.objs("documents")
    if (documents.isNotEmpty()) Card("Document check", "${documents.count { it.str("checked_on") != null }} of ${documents.size} checked") {
        documents.forEach { doc ->
            val docId = doc.optInt("id")
            val uploaded = doc.optBoolean("uploaded")
            val checked = doc.str("checked_on")
            Column(Modifier.fillMaxWidth()) {
                Text(doc.optString("name") + if (doc.optBoolean("required")) "  *" else "", color = KitInk, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text(when {
                    checked != null -> "✓ Checked $checked" + (doc.str("checked_by")?.let { " by $it" } ?: "")
                    uploaded -> "Uploaded ${doc.str("uploaded_on").orEmpty()} · not checked yet"
                    else -> "Not uploaded"
                }, color = if (checked != null) KitGood else KitMuted, fontSize = 12.sp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (can.optBoolean("documents")) SmallAction(if (uploaded) "Replace" else "⤒  Upload", InvBlue) { uploadFor = docId; picker.launch("*/*") }
                    if (uploaded) SmallAction("⤓  Download", InvBlue) { fetchFile(context, scope, api, "/customer-center/bookings/$id/documents/$docId/download", doc.str("file") ?: doc.optString("name")) }
                    if (uploaded && can.optBoolean("documents")) {
                        if (checked == null) SmallAction("✓  Mark checked", KitGood) { send { api.send("POST", "/customer-center/bookings/$id/documents/$docId/verify", JSONObject()) } }
                        else SmallAction("Undo check", InvAmber) { send { api.send("POST", "/customer-center/bookings/$id/documents/$docId/verify", JSONObject().put("undo", true)) } }
                    }
                }
            }
        }
    }

    val steps = x.objs("steps")
    val letters = x.objs("letters")
    if (steps.isNotEmpty()) Card("Closing & possession", "From the registered agreement to the key handover") {
        steps.forEachIndexed { i, s ->
            val key = s.optString("key")
            val done = s.optBoolean("done")
            val blocked = s.str("blocked")
            Column(Modifier.fillMaxWidth()) {
                Text((if (done) "✓  " else "${i + 1}.  ") + s.optString("name") + (s.str("date")?.let { "  ·  $it" } ?: ""), color = if (done) KitGood else KitInk, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                (s.str("detail") ?: blocked)?.let { Text(it, color = KitMuted, fontSize = 12.sp) }
                if (can.optBoolean("closing") && blocked == null) when {
                    key == "noc" && !done -> SmallAction("Issue no-dues certificate", InvBlue) { send { api.send("POST", "/customer-center/bookings/$id/closing/no-dues", JSONObject()) } }
                    key == "agreement" && x.optString("status") == "confirmed" -> SmallAction(if (done) "Change" else "Record agreement", InvBlue) { step = key }
                    key == "sale_deed" -> SmallAction(if (done) "Change" else "Record sale deed", InvBlue) { step = key }
                    key == "possession" && x.optString("status") != "completed" -> SmallAction(if (done) "Change date" else "Issue possession letter", InvBlue) { step = key }
                    key == "handover" && !done -> SmallAction("Hand over keys", KitGood) { step = key }
                }
            }
        }
    }
    if (letters.isNotEmpty()) Card("Letters", "Saved to Downloads/GavanHomes") {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            letters.forEach { l -> SmallAction("⤓  " + l.optString("name"), InvBlue) { fetchFile(context, scope, api, "/customer-center/bookings/$id/letters/${l.optString("type")}", l.optString("name")) } }
        }
    }

    ask?.let { what ->
        val title = when (what) { "approve" -> "Approve this booking"; "send_back" -> "Send it back"; else -> "Cancel this booking" }
        ReasonSheet(title, if (what == "approve") "Remark (optional)" else "Reason", required = what != "approve", onClose = { ask = null }) { text ->
            send {
                if (what == "cancel") api.send("POST", "/customer-center/bookings/$id/cancel-pending", JSONObject().put("reason", text))
                else api.send("POST", "/customer-center/bookings/$id/decide", JSONObject().put("decision", if (what == "approve") "approve" else "reject").put("reason", text))
            }
        }
    }
    step?.let { key -> ClosingSheet(key, onClose = { step = null }) { path, fields, files ->
        send { api.sendForm("/customer-center/bookings/$id/closing/$path", fields.map { FormPart(it.first, value = it.second) } + files.map { FormPart(it.first, fileName = it.second.name, mime = it.second.mime, bytes = it.second.bytes) }) }
    } }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReasonSheet(title: String, label: String, required: Boolean, onClose: () -> Unit, onDone: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    ModalBottomSheet(onDismissRequest = onClose, containerColor = com.example.gavanhomes.ui.common.KitCard) {
        Column(Modifier.navigationBarsPadding().imePadding().padding(horizontal = 20.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, fontWeight = FontWeight.ExtraBold, fontSize = 19.sp, color = KitInk)
            Input(label, text, { text = it; error = null }, error, singleLine = false)
            ActionButton("Confirm", InvBlue) { if (required && text.isBlank()) error = "Please fill this in." else onDone(text.trim()) }
        }
    }
}

/** The fields of one closing step, with its upload. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ClosingSheet(step: String, onClose: () -> Unit, onSave: (String, List<Pair<String, String>>, List<Pair<String, PickedFile>>) -> Unit) {
    val context = LocalContext.current
    var date by remember { mutableStateOf(LocalDate.now().toString()) }
    var number by remember { mutableStateOf("") }
    var office by remember { mutableStateOf("") }
    var file by remember { mutableStateOf<PickedFile?>(null) }
    val photos = remember { androidx.compose.runtime.mutableStateListOf<PickedFile>() }
    var pickingPhoto by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val strokes = remember { mutableStateListOf<List<Offset>>() }       // the customer's signature on screen
    var padSize by remember { mutableStateOf(IntSize.Zero) }
    val picker = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.GetContent()) { uri ->
        uri?.let { readPicked(context, it, 10) }?.let { if (pickingPhoto) photos.add(it) else file = it }
    }
    ModalBottomSheet(onDismissRequest = onClose, containerColor = com.example.gavanhomes.ui.common.KitCard) {
        Column(Modifier.navigationBarsPadding().imePadding().padding(horizontal = 20.dp).padding(bottom = 16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(when (step) { "agreement" -> "Agreement registered"; "sale_deed" -> "Sale deed"; "possession" -> "Possession letter"; else -> "Key handover" }, fontWeight = FontWeight.ExtraBold, fontSize = 19.sp, color = KitInk)
            DatePick(when (step) { "possession" -> "Possession date"; "handover" -> "Handover date"; else -> "Registration date" }, date) { date = it }
            if (step == "agreement") Input("Registration no.", number, { number = it })
            if (step == "sale_deed") { Input("Deed no.", number, { number = it }); Input("Sub-registrar office", office, { office = it }) }
            if (step == "handover") Input("Handed over by", office, { office = it })
            if (step != "possession") PickerField(if (step == "handover") "Signed handover letter" else if (step == "sale_deed") "Registered sale deed" else "Scanned agreement (optional)", file?.name) { pickingPhoto = false; picker.launch("*/*") }
            if (step == "handover") {
                PickerField("Photos", if (photos.isEmpty()) null else "${photos.size} chosen — tap to add") { pickingPhoto = true; picker.launch("image/*") }
                Label("Or the customer signs here")
                SignaturePad(strokes) { padSize = it; }
                if (strokes.isNotEmpty()) Text("Clear signature", color = KitMuted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { strokes.clear() })
            }
            error?.let { Text(it, color = KitDanger, fontSize = 13.sp) }
            ActionButton("Save", KitGood) {
                error = when {
                    step == "agreement" && number.isBlank() -> "Enter the registration number."
                    step == "sale_deed" && (number.isBlank() || office.isBlank()) -> "Enter the deed number and the sub-registrar office."
                    step == "handover" && office.isBlank() -> "Who handed over the keys?"
                    step == "handover" && file == null && strokes.isEmpty() -> "Upload the letter signed by the customer, or let them sign on screen."
                    else -> null
                }
                if (error != null) return@ActionButton
                val files = mutableListOf<Pair<String, PickedFile>>()
                file?.let { files.add("file" to it) }
                photos.forEachIndexed { i, p -> files.add("photos[$i]" to p) }
                when (step) {
                    "agreement" -> onSave("agreement", listOf("agreement_date" to date, "agreement_no" to number.trim()), files)
                    "sale_deed" -> onSave("sale-deed", listOf("deed_date" to date, "deed_no" to number.trim(), "sub_registrar" to office.trim()), files)
                    "possession" -> onSave("possession", listOf("possession_date" to date), emptyList())
                    else -> onSave("handover", listOf("handover_date" to date, "handover_by" to office.trim()) + (if (strokes.isEmpty()) emptyList() else listOf("signature" to signaturePng(strokes, padSize))), files)
                }
            }
        }
    }
}

/** A box the customer signs with a finger; touches stay in the box, so the sheet does not scroll or close while signing. */
@Composable
private fun SignaturePad(strokes: SnapshotStateList<List<Offset>>, onSize: (IntSize) -> Unit) {
    var current by remember { mutableStateOf<List<Offset>>(emptyList()) }
    Canvas(
        Modifier.fillMaxWidth().height(170.dp).clip(RoundedCornerShape(12.dp)).background(Color.White).border(1.dp, KitMuted.copy(alpha = .5f), RoundedCornerShape(12.dp))
            .onSizeChanged(onSize)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    current = listOf(down.position)
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        change.consume()
                        if (!change.pressed) break
                        current = current + change.position
                    }
                    strokes.add(current)
                    current = emptyList()
                }
            },
    ) {
        (strokes.toList() + listOf(current)).forEach { s ->
            if (s.size == 1) drawCircle(Color.Black, radius = 2.dp.toPx(), center = s[0])
            else if (s.size > 1) drawPath(Path().apply { moveTo(s[0].x, s[0].y); s.drop(1).forEach { lineTo(it.x, it.y) } }, Color.Black, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

/** The signature as the PNG data address the website's handover form sends. */
private fun signaturePng(strokes: List<List<Offset>>, size: IntSize): String {
    val width = size.width.coerceAtLeast(1)
    val scale = minOf(1f, 600f / width)
    val bitmap = android.graphics.Bitmap.createBitmap((width * scale).toInt().coerceAtLeast(1), (size.height * scale).toInt().coerceAtLeast(1), android.graphics.Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bitmap)
    canvas.drawColor(android.graphics.Color.WHITE)
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.BLACK; style = android.graphics.Paint.Style.STROKE; strokeWidth = 4f
        strokeCap = android.graphics.Paint.Cap.ROUND; strokeJoin = android.graphics.Paint.Join.ROUND
    }
    strokes.filter { it.isNotEmpty() }.forEach { s ->
        val path = android.graphics.Path()
        path.moveTo(s[0].x * scale, s[0].y * scale)
        if (s.size == 1) path.lineTo(s[0].x * scale + 0.5f, s[0].y * scale) else s.drop(1).forEach { path.lineTo(it.x * scale, it.y * scale) }
        canvas.drawPath(path, paint)
    }
    val out = java.io.ByteArrayOutputStream()
    bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out)
    return "data:image/png;base64," + android.util.Base64.encodeToString(out.toByteArray(), android.util.Base64.NO_WRAP)
}

// ───────────────────────────── collections follow-up ─────────────────────────────

/** Instalments due and who to call: last contact, next date, promise to pay, WhatsApp reminder. Data: GET /projects/{uuid}/collections. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CollectionsPage(api: ApiClient, b: Branding, uuid: String, version: Int, onOpenBooking: (Int) -> Unit) {
    val context = LocalContext.current
    var d by remember { mutableStateOf<JSONObject?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var today by remember { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }
    var follow by remember { mutableStateOf<JSONObject?>(null) }
    LaunchedEffect(uuid, version, today, attempt) {
        error = null
        try { d = withContext(Dispatchers.IO) { api.detail("/projects/$uuid/collections" + if (today) "?show=today" else "") } }
        catch (e: Exception) { error = e.message ?: "Could not load collections" }
    }
    val x = d
    if (x == null) { Text(error ?: "Loading…", color = KitMuted, fontSize = 13.sp, modifier = Modifier.padding(24.dp)); return }
    val t = x.optJSONObject("totals") ?: JSONObject()
    Card("Collections follow-up", "${t.optInt("today")} to follow up today · ${rupees(t.optDouble("amount", 0.0))} due") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Pick("All due", !today, InvBlue) { today = false }; Pick("Today", today, InvBlue) { today = true } }
        Text("${t.optInt("bookings")} bookings · ${t.optInt("broken")} promises missed · ${t.optInt("escalated")} escalated", color = KitMuted, fontSize = 12.sp)
    }
    val rows = x.objs("rows")
    if (rows.isEmpty()) Text(if (today) "Nothing to follow up today." else "No instalment is due.", color = KitMuted, fontSize = 13.sp, modifier = Modifier.padding(24.dp))
    rows.forEach { r ->
        Card(r.optString("name") + if (r.optBoolean("escalated")) "  ·  Escalated" else "", listOfNotNull(r.str("ref"), r.str("unit"), r.str("mobile")).joinToString(" · ")) {
            Text(rupees(r.optDouble("amount", 0.0)) + " · " + r.optString("instalments"), color = KitInk, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            val late = r.optInt("days_late")
            Text("Due " + (r.str("due_date")?.let { prettyDay(it) } ?: "") + if (late > 0) " · $late days late" else " · today", color = if (late > 0) KitDanger else KitMuted, fontSize = 12.sp)
            r.str("last_on")?.let { Text("Last: ${prettyDay(it)} · ${r.str("last_outcome").orEmpty()}" + (r.str("last_note")?.let { n -> " — $n" } ?: ""), color = KitMuted, fontSize = 12.sp) }
            r.str("promise_date")?.let { Text("Promised " + (if (r.isNull("promise_amount")) "" else rupees(r.optDouble("promise_amount", 0.0)) + " ") + "by ${prettyDay(it)}" + if (r.optBoolean("promise_broken")) " (missed)" else "", color = if (r.optBoolean("promise_broken")) KitDanger else KitInk, fontSize = 12.sp) }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SmallAction("Follow up", KitGood) { follow = r }
                r.str("mobile")?.let { m -> SmallAction("Call", InvBlue) { runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$m"))) } } }
                r.str("whatsapp")?.let { w -> SmallAction("WhatsApp", KitGood) { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(w))) }.onFailure { AppToast.show("WhatsApp is not available") } } }
                SmallAction("Booking", InvBlue) { onOpenBooking(r.optInt("booking_id")) }
            }
        }
    }
    follow?.let { r -> FollowUpSheet(api, uuid, r, x, onClose = { follow = null }) { follow = null; attempt++ } }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun FollowUpSheet(api: ApiClient, uuid: String, row: JSONObject, d: JSONObject, onClose: () -> Unit, onSaved: () -> Unit) {
    val scope = rememberCoroutineScope()
    var mode by remember { mutableStateOf("call") }
    var outcome by remember { mutableStateOf("") }
    var promiseDate by remember { mutableStateOf("") }
    var promiseAmount by remember { mutableStateOf("") }
    var next by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var escalate by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    ModalBottomSheet(onDismissRequest = onClose, containerColor = com.example.gavanhomes.ui.common.KitCard) {
        Column(Modifier.navigationBarsPadding().imePadding().padding(horizontal = 20.dp).padding(bottom = 16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Follow up — " + row.optString("name"), fontWeight = FontWeight.ExtraBold, fontSize = 19.sp, color = KitInk)
            Label("By")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { d.objs("modes").forEach { m -> Pick(m.optString("label"), mode == m.optString("key"), InvBlue) { mode = m.optString("key") } } }
            Label("Outcome")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { d.objs("outcomes").forEach { m -> Pick(m.optString("label"), outcome == m.optString("key"), InvBlue) { outcome = m.optString("key"); error = null } } }
            if (outcome == "promised") {
                DatePick("Promise date", promiseDate) { promiseDate = it }
                Input("Promise amount (₹)", promiseAmount, { promiseAmount = it.filter { c -> c.isDigit() || c == '.' } }, keyboard = KeyboardType.Decimal)
            }
            DatePick("Next follow-up", next) { next = it }
            Input("What was said", note, { note = it }, singleLine = false)
            Text((if (escalate) "☑  " else "☐  ") + "Escalate to the CRM Head", color = KitInk, fontSize = 14.sp, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { escalate = !escalate }.padding(vertical = 6.dp))
            error?.let { Text(it, color = KitDanger, fontSize = 13.sp) }
            ActionButton(if (saving) "Saving…" else "Save follow-up", KitGood) {
                if (saving) return@ActionButton
                if (outcome.isBlank()) { error = "Choose the outcome."; return@ActionButton }
                val body = JSONObject().put("contacted_on", LocalDate.now().toString()).put("mode", mode).put("outcome", outcome).put("note", note.trim().ifBlank { JSONObject.NULL })
                    .put("next_followup_on", next.ifBlank { JSONObject.NULL }).put("promise_date", promiseDate.ifBlank { JSONObject.NULL }).put("promise_amount", promiseAmount.toDoubleOrNull() ?: JSONObject.NULL).put("escalated", if (escalate) 1 else 0)
                saving = true
                scope.launch {
                    try { withContext(Dispatchers.IO) { api.send("POST", "/projects/$uuid/collections/${row.optInt("booking_id")}", body) }; AppToast.show("Follow-up saved"); onSaved() }
                    catch (e: ApiException) { error = e.errors.values.firstOrNull { it.isNotBlank() } ?: e.message }
                    catch (e: Exception) { error = e.message ?: "Could not save" }
                    saving = false
                }
            }
        }
    }
}
