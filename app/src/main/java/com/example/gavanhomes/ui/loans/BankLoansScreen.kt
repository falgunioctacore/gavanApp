package com.example.gavanhomes.ui.loans

import android.app.DatePickerDialog
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.gavanhomes.data.ApiClient
import com.example.gavanhomes.data.FormPart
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
import com.example.gavanhomes.ui.projects.form.readPicked
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.time.LocalDate

private val Card = RoundedCornerShape(20.dp)
private fun rupees(v: Double) = "₹" + com.example.gavanhomes.ui.common.indian(v)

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
private fun Fact(label: String, value: String?) {
    if (value.isNullOrBlank()) return
    Row(Modifier.fillMaxWidth()) {
        Text(label, color = KitMuted, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Text(value, color = KitInk, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun Status(loan: JSONObject) {
    val closed = loan.optBoolean("closed")
    val tint = if (closed) KitMuted else KitGood
    Pill(if (closed) "Closed" else "Running", tint.copy(alpha = .14f), tint)
}

/** Customers' bank loans — the website's loan tracker (GET /bank-loans). */
@Composable
fun BankLoansScreen(api: ApiClient, b: Branding, onBack: () -> Unit) {
    var data by remember { mutableStateOf<JSONObject?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var open by remember { mutableStateOf<Int?>(null) }
    var query by remember { mutableStateOf("") }
    var adding by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(reload) {
        error = null
        try { data = withContext(Dispatchers.IO) { api.get("/bank-loans") } }
        catch (e: Exception) { error = e.message ?: "Could not load" }
    }

    open?.let { id ->
        LoanDetail(api, b, id, data?.objects("customers").orEmpty()) { open = null; reload++ }
        return
    }

    Column(Modifier.fillMaxSize().background(KitPage)) {
        HeroBar(b, "Bank loans", onBack)
        val d = data
        if (d == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (error == null) com.example.gavanhomes.ui.common.EstateLoader(b.base)
                else com.example.gavanhomes.ui.common.EstateError(error, modifier = Modifier.padding(24.dp), onRetry = { reload++ })
            }
            return@Column
        }
        val q = query.trim().lowercase()
        val rows = d.objects("data").filter { l -> q.isEmpty() || listOfNotNull(l.str("customer"), l.str("bank"), l.str("branch")).any { it.lowercase().contains(q) } }

        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 40.dp)) {
            item {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Input("Search customer or bank", query, { query = it })
                    if (d.optJSONObject("can")?.optBoolean("create") == true) ActionButton("+ New loan", KitGood, Modifier.fillMaxWidth()) { adding = true }
                }
            }
            if (rows.isEmpty()) item { CardBox { Text(if (q.isEmpty()) "No bank loans yet." else "No loans match.", color = KitMuted) } }
            items(rows, key = { it.optInt("id") }) { l ->
                CardBox(onClick = { open = l.optInt("id") }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(l.str("customer") ?: "No customer", fontWeight = FontWeight.ExtraBold, color = KitInk, modifier = Modifier.weight(1f))
                        Status(l)
                    }
                    Text(listOfNotNull(l.str("bank"), l.str("branch"), l.str("project")).joinToString(" · ").ifEmpty { "Bank not set" }, color = KitMuted, fontSize = 13.sp)
                    Text("${rupees(l.optDouble("loan_amount"))} · EMIs ${l.optInt("emis_paid")}/${l.optInt("emis_total")}" + if (l.optBoolean("noc")) " · NOC issued" else "", color = KitInk, fontSize = 13.sp)
                }
            }
        }
    }

    if (adding) LoanSheet(null, data?.objects("customers").orEmpty(), onDismiss = { adding = false }) { body ->
        scope.launch {
            try {
                val r = withContext(Dispatchers.IO) { api.send("POST", "/bank-loans", body) }
                AppToast.show(r.optString("message", "Loan created")); adding = false; reload++; open = r.optInt("id")
            } catch (e: Exception) { AppToast.show(e.message ?: "Could not save") }
        }
    }
}

@Composable
private fun LoanDetail(api: ApiClient, b: Branding, id: Int, customers: List<JSONObject>, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var data by remember { mutableStateOf<JSONObject?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf(false) }
    var emiForm by remember { mutableStateOf<JSONObject?>(null) }          // empty object = a new EMI
    var disbForm by remember { mutableStateOf<JSONObject?>(null) }         // empty object = a new disbursement
    var askDocType by remember { mutableStateOf(false) }
    var docType by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf<Triple<String, String, () -> Unit>?>(null) }   // title, button, action

    BackHandler { onBack() }

    LaunchedEffect(reload) {
        error = null
        try { data = withContext(Dispatchers.IO) { api.get("/bank-loans/$id") } }
        catch (e: Exception) { error = e.message ?: "Could not load" }
    }

    fun run(then: () -> Unit = { reload++ }, call: () -> JSONObject) {
        scope.launch {
            try {
                val r = withContext(Dispatchers.IO) { call() }
                AppToast.show(r.str("message") ?: r.str("success") ?: "Done")
                editing = false; emiForm = null; disbForm = null
                then()
            } catch (e: Exception) { AppToast.show(e.message ?: "Something went wrong") }
        }
    }

    val pickNoc = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        val f = uri?.let { readPicked(context, it) } ?: return@rememberLauncherForActivityResult
        run { api.sendForm("/bank-loans/$id/noc", listOf(FormPart("noc_file", fileName = f.name, mime = f.mime, bytes = f.bytes))) }
    }

    val pickDoc = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        val f = uri?.let { readPicked(context, it) } ?: return@rememberLauncherForActivityResult
        run { api.sendForm("/bank-loans/$id/documents", listOf(FormPart("type", value = docType.ifBlank { "Document" }), FormPart("file", fileName = f.name, mime = f.mime, bytes = f.bytes))) }
    }

    Column(Modifier.fillMaxSize().background(KitPage)) {
        HeroBar(b, data?.optJSONObject("data")?.str("customer") ?: "Bank loan", onBack)
        val d = data?.optJSONObject("data")
        if (d == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (error == null) com.example.gavanhomes.ui.common.EstateLoader(b.base)
                else com.example.gavanhomes.ui.common.EstateError(error, modifier = Modifier.padding(24.dp), onRetry = { reload++ })
            }
            return@Column
        }
        val can = data?.optJSONObject("can") ?: JSONObject()
        val edit = can.optBoolean("edit")
        val delete = can.optBoolean("delete")
        val emis = d.objects("emis")

        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 40.dp)) {
            item {
                CardBox {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(d.str("bank") ?: "Bank not set", fontWeight = FontWeight.ExtraBold, color = KitInk, fontSize = 16.sp, modifier = Modifier.weight(1f))
                        Status(d)
                    }
                    Fact("Project", d.str("project"))
                    Fact("Branch", d.str("branch"))
                    Fact("IFSC", d.str("ifsc"))
                    Fact("Loan amount", rupees(d.optDouble("loan_amount")))
                    Fact("Sanctioned", rupees(d.optDouble("sanctioned")))
                    Fact("Interest", d.str("rate")?.let { "$it%" })
                    Fact("Tenure", d.str("tenure")?.let { "$it months" })
                    Fact("EMI", d.str("emi")?.let { rupees(d.optDouble("emi")) })
                    Fact("EMI starts", prettyDate(d.str("emi_start")))
                    Fact("Closed on", prettyDate(d.str("closed_at")))
                    d.str("notes")?.let { Text(it, color = KitMuted, fontSize = 13.sp) }
                }
            }
            if (edit || delete) item {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (edit) ActionButton("Edit", Color(0xFF0F172A), Modifier.weight(1f)) { editing = true }
                    if (edit && !d.optBoolean("closed")) ActionButton("Close loan", KitGood, Modifier.weight(1f)) {
                        confirm = Triple("Close this loan?", "Yes, close") { run { api.send("POST", "/bank-loans/$id/close", JSONObject()) } }
                    }
                    if (delete) ActionButton("Delete", KitDanger, Modifier.weight(1f)) {
                        confirm = Triple("Delete this loan?", "Yes, delete") { run(then = onBack) { api.delete("/bank-loans/$id") } }
                    }
                }
            }
            item {
                CardBox {
                    Text("No-objection certificate", fontWeight = FontWeight.ExtraBold, color = KitInk)
                    Text(if (d.optBoolean("noc")) "Issued." else "Not uploaded yet.", color = KitMuted, fontSize = 13.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        d.str("noc_url")?.let { url -> ActionButton("View", Color(0xFF0F172A), Modifier.weight(1f)) { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } }
                        if (edit) ActionButton(if (d.optBoolean("noc")) "Replace" else "Upload", KitGood, Modifier.weight(1f)) { pickNoc.launch("*/*") }
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("EMIs", fontWeight = FontWeight.ExtraBold, color = KitInk, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    if (edit) Text("+ Add", color = KitGood, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.clickable { emiForm = JSONObject() }.padding(6.dp))
                }
            }
            if (emis.isEmpty()) item { CardBox { Text("No EMIs recorded.", color = KitMuted, fontSize = 13.sp) } }
            items(emis, key = { it.optInt("id") }) { e ->
                val paid = e.optBoolean("paid")
                CardBox(onClick = if (edit) ({ emiForm = e }) else null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(rupees(e.optDouble("amount")), fontWeight = FontWeight.Bold, color = KitInk)
                            Text(listOfNotNull("due " + (prettyDate(e.str("due_date")) ?: "—"), prettyDate(e.str("paid_at"))?.let { "paid $it" }, e.str("reference")).joinToString(" · "), color = KitMuted, fontSize = 13.sp)
                        }
                        Pill(if (paid) "Paid" else "Unpaid", (if (paid) KitGood else KitDanger).copy(alpha = .14f), if (paid) KitGood else KitDanger)
                        if (delete) Text("✕", color = KitDanger, fontWeight = FontWeight.Bold, modifier = Modifier.clickable {
                            confirm = Triple("Delete this EMI?", "Yes, delete") { run { api.delete("/bank-loans/$id/emis/${e.optInt("id")}") } }
                        }.padding(start = 12.dp, top = 8.dp, bottom = 8.dp))
                    }
                }
            }
            val disbs = d.objects("disbursements")
            item {
                Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Disbursements", fontWeight = FontWeight.ExtraBold, color = KitInk, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    if (edit) Text("+ Add", color = KitGood, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.clickable { disbForm = JSONObject() }.padding(6.dp))
                }
            }
            if (disbs.isEmpty()) item { CardBox { Text("Nothing disbursed yet.", color = KitMuted, fontSize = 13.sp) } }
            items(disbs, key = { "d" + it.optInt("id") }) { x ->
                CardBox(onClick = if (edit) ({ disbForm = x }) else null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(rupees(x.optDouble("amount")), fontWeight = FontWeight.Bold, color = KitInk)
                            Text(listOfNotNull(x.str("stage"), prettyDate(x.str("date")), x.str("remarks")).joinToString(" · "), color = KitMuted, fontSize = 13.sp)
                        }
                        if (delete) Text("✕", color = KitDanger, fontWeight = FontWeight.Bold, modifier = Modifier.clickable {
                            confirm = Triple("Delete this disbursement?", "Yes, delete") { run { api.delete("/bank-loans/$id/disbursements/${x.optInt("id")}") } }
                        }.padding(start = 12.dp, top = 8.dp, bottom = 8.dp))
                    }
                }
            }
            val docs = d.objects("documents")
            item {
                Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Documents", fontWeight = FontWeight.ExtraBold, color = KitInk, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    if (edit) Text("+ Upload", color = KitGood, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.clickable { docType = ""; askDocType = true }.padding(6.dp))
                }
            }
            if (docs.isEmpty()) item { CardBox { Text("No documents uploaded.", color = KitMuted, fontSize = 13.sp) } }
            items(docs, key = { "x" + it.optInt("id") }) { x ->
                CardBox(onClick = x.str("url")?.let { url -> { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(x.str("type") ?: "Document", fontWeight = FontWeight.Bold, color = KitInk)
                            Text(x.str("name").orEmpty(), color = KitMuted, fontSize = 13.sp)
                        }
                        if (delete) Text("✕", color = KitDanger, fontWeight = FontWeight.Bold, modifier = Modifier.clickable {
                            confirm = Triple("Delete this document?", "Yes, delete") { run { api.delete("/bank-loans/$id/documents/${x.optInt("id")}") } }
                        }.padding(start = 12.dp, top = 8.dp, bottom = 8.dp))
                    }
                }
            }
        }
    }

    data?.optJSONObject("data")?.let { d ->
        if (editing) LoanSheet(d, customers, onDismiss = { editing = false }) { body -> run { api.send("PUT", "/bank-loans/$id", body) } }
    }
    emiForm?.let { e ->
        EmiSheet(e, onDismiss = { emiForm = null }) { body ->
            val line = e.optInt("id")
            run { api.send(if (line > 0) "PUT" else "POST", "/bank-loans/$id/emis" + if (line > 0) "/$line" else "", body) }
        }
    }
    disbForm?.let { x ->
        DisbSheet(x, onDismiss = { disbForm = null }) { body ->
            val line = x.optInt("id")
            run { api.send(if (line > 0) "PUT" else "POST", "/bank-loans/$id/disbursements" + if (line > 0) "/$line" else "", body) }
        }
    }
    if (askDocType) SheetBox("Upload a document", { askDocType = false }) {
        Input("What is it? (e.g. Sanction letter)", docType, { docType = it })
        ActionButton("Choose file", KitGood, Modifier.fillMaxWidth(), docType.isNotBlank()) { askDocType = false; pickDoc.launch("*/*") }
    }
    confirm?.let { (title, button, action) ->
        SwalConfirm(title = title, text = "The customer sees this loan in their app.", confirmText = button, onCancel = { confirm = null }, onConfirm = { confirm = null; action() })
    }
}

@Composable
private fun DatePick(label: String, value: String?, onPick: (String) -> Unit) {
    val context = LocalContext.current
    PickerField(label, prettyDate(value)) {
        val date = value?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: LocalDate.now()
        DatePickerDialog(context, { _, y, m, d -> onPick(LocalDate.of(y, m + 1, d).toString()) }, date.year, date.monthValue - 1, date.dayOfMonth).show()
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

/** New loan (loan == null) or edit; the website replaces every field it is sent. */
@Composable
private fun LoanSheet(loan: JSONObject?, customers: List<JSONObject>, onDismiss: () -> Unit, onSave: (JSONObject) -> Unit) {
    fun start(key: String) = loan?.str(key).orEmpty()
    var customer by remember { mutableStateOf(loan?.optInt("customer_id")?.takeIf { it > 0 }) }
    var bank by remember { mutableStateOf(start("bank")) }
    var branch by remember { mutableStateOf(start("branch")) }
    var ifsc by remember { mutableStateOf(start("ifsc")) }
    var amount by remember { mutableStateOf(start("loan_amount")) }
    var sanctioned by remember { mutableStateOf(start("sanctioned")) }
    var rate by remember { mutableStateOf(start("rate")) }
    var tenure by remember { mutableStateOf(start("tenure")) }
    var emi by remember { mutableStateOf(start("emi")) }
    var emiStart by remember { mutableStateOf(loan?.str("emi_start")) }
    var notes by remember { mutableStateOf(start("notes")) }
    var picking by remember { mutableStateOf(false) }

    SheetBox(if (loan == null) "New bank loan" else "Edit loan", onDismiss) {
        PickerField("Customer", customers.firstOrNull { it.optInt("id") == customer }?.str("name") ?: loan?.str("customer")) { picking = true }
        Input("Bank *", bank, { bank = it })
        Input("Branch", branch, { branch = it })
        Input("IFSC", ifsc, { ifsc = it })
        Input("Loan amount *", amount, { amount = it }, keyboard = KeyboardType.Decimal)
        Input("Sanctioned amount", sanctioned, { sanctioned = it }, keyboard = KeyboardType.Decimal)
        Input("Interest rate %", rate, { rate = it }, keyboard = KeyboardType.Decimal)
        Input("Tenure (months)", tenure, { tenure = it }, keyboard = KeyboardType.Number)
        Input("EMI amount", emi, { emi = it }, keyboard = KeyboardType.Decimal)
        DatePick("EMI start date", emiStart) { emiStart = it }
        Input("Notes", notes, { notes = it }, singleLine = false)
        ActionButton("Save", KitGood, Modifier.fillMaxWidth()) {
            fun text(s: String): Any = s.trim().ifEmpty { JSONObject.NULL }
            onSave(JSONObject().put("customer_id", customer ?: JSONObject.NULL).put("bank_name", text(bank)).put("branch", text(branch)).put("ifsc", text(ifsc))
                .put("loan_amount", text(amount)).put("sanctioned_amount", text(sanctioned)).put("interest_rate", text(rate)).put("tenure_months", text(tenure))
                .put("emi_amount", text(emi)).put("emi_start_date", emiStart ?: JSONObject.NULL).put("notes", text(notes)))
        }
    }
    if (picking) ChoiceSheet("Customer", customers.map { Choice(it.optInt("id"), it.str("name") ?: "—") }, setOfNotNull(customer), multi = false, onDismiss = { picking = false }) { ids ->
        customer = ids.firstOrNull()
    }
}

@Composable
private fun EmiSheet(emi: JSONObject, onDismiss: () -> Unit, onSave: (JSONObject) -> Unit) {
    var due by remember { mutableStateOf(emi.str("due_date") ?: LocalDate.now().toString()) }
    var amount by remember { mutableStateOf(emi.str("amount").orEmpty()) }
    var paid by remember { mutableStateOf(emi.optBoolean("paid")) }
    var reference by remember { mutableStateOf(emi.str("reference").orEmpty()) }

    SheetBox(if (emi.has("id")) "Edit EMI" else "Add EMI", onDismiss) {
        DatePick("Due date", due) { due = it }
        Input("Amount", amount, { amount = it }, keyboard = KeyboardType.Decimal)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Paid", color = KitInk, modifier = Modifier.weight(1f))
            Switch(checked = paid, onCheckedChange = { paid = it })
        }
        Input("Transaction reference", reference, { reference = it })
        ActionButton("Save", KitGood, Modifier.fillMaxWidth(), amount.toDoubleOrNull() != null) {
            onSave(JSONObject().put("due_date", due).put("amount", amount.toDouble()).put("paid", if (paid) 1 else 0).put("transaction_reference", reference.trim()))
        }
    }
}

@Composable
private fun DisbSheet(x: JSONObject, onDismiss: () -> Unit, onSave: (JSONObject) -> Unit) {
    var stage by remember { mutableStateOf(x.str("stage").orEmpty()) }
    var amount by remember { mutableStateOf(x.str("amount").orEmpty()) }
    var date by remember { mutableStateOf(x.str("date") ?: LocalDate.now().toString()) }
    var remarks by remember { mutableStateOf(x.str("remarks").orEmpty()) }

    SheetBox(if (x.has("id")) "Edit disbursement" else "Add disbursement", onDismiss) {
        Input("Stage (e.g. Plinth)", stage, { stage = it })
        Input("Amount", amount, { amount = it }, keyboard = KeyboardType.Decimal)
        DatePick("Disbursed on", date) { date = it }
        Input("Remarks", remarks, { remarks = it })
        ActionButton("Save", KitGood, Modifier.fillMaxWidth(), amount.toDoubleOrNull() != null) {
            onSave(JSONObject().put("stage", stage.trim()).put("amount", amount.toDouble()).put("disbursed_at", date).put("remarks", remarks.trim()))
        }
    }
}
