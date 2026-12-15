package com.example.gavanhomes.ui.settings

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
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import com.example.gavanhomes.ui.common.KitSoft
import com.example.gavanhomes.ui.common.SwalConfirm
import com.example.gavanhomes.ui.common.softShadow
import com.example.gavanhomes.ui.projects.form.Input
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private fun JSONObject.list(key: String): List<JSONObject> = optJSONArray(key)?.let { a -> (0 until a.length()).map { a.getJSONObject(it) } }.orEmpty()

@Composable
private fun Row2(title: String, sub: String?, trailing: String? = null, onClick: () -> Unit) {
    Column(
        Modifier.padding(horizontal = 16.dp, vertical = 5.dp).fillMaxWidth().softShadow(4.dp, RoundedCornerShape(18.dp)).clip(RoundedCornerShape(18.dp)).background(KitCard).clickable { onClick() }.padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, fontWeight = FontWeight.Bold, color = KitInk, modifier = Modifier.weight(1f))
            if (trailing != null) Text(trailing, color = KitMuted, fontSize = 12.sp)
        }
        if (!sub.isNullOrBlank()) Text(sub, color = KitMuted, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
    }
}

@Composable
private fun Btn(text: String, fill: Color, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Text(
        text, color = Color.White, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
        modifier = modifier.clip(RoundedCornerShape(14.dp)).background(if (enabled) fill else fill.copy(alpha = .4f)).clickable(enabled = enabled) { onClick() }.padding(vertical = 13.dp, horizontal = 18.dp),
    )
}

@Composable
private fun DangerBtn(text: String, onClick: () -> Unit) {
    Text(text, color = KitDanger, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(KitDanger.copy(alpha = .1f)).clickable { onClick() }.padding(vertical = 13.dp))
}

/** Runs a call and shows the server's message (a 422 arrives as the exception text); [done] runs only on success. */
private fun CoroutineScope.go(ok: String, call: () -> JSONObject, done: () -> Unit) {
    launch {
        try { val r = withContext(Dispatchers.IO) { call() }; AppToast.show(r.str("message") ?: ok); done() }
        catch (e: Exception) { AppToast.show(e.message ?: "Could not save") }
    }
}

@Composable
private fun Loaded(b: Branding, error: String?, onRetry: () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (error == null) com.example.gavanhomes.ui.common.EstateLoader(b.base)
        else com.example.gavanhomes.ui.common.EstateError(error, modifier = Modifier.padding(24.dp), onRetry = onRetry)
    }
}

/** Settings: the website's master-data pages — departments, project types, service and asset categories, notification templates, addresses. */
@Composable
fun SettingsScreen(api: ApiClient, b: Branding, onBack: () -> Unit) {
    var section by remember { mutableStateOf<JSONObject?>(null) }
    var data by remember { mutableStateOf<JSONObject?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    LaunchedEffect(reload) {
        error = null
        try { data = withContext(Dispatchers.IO) { api.get("/settings-center") } } catch (e: Exception) { error = e.message ?: "Could not load" }
    }

    val s = section
    if (s != null) {
        val can = s.optJSONObject("can") ?: JSONObject()
        val close: () -> Unit = { section = null; reload++ }
        when (s.optString("key")) {
            "departments" -> SimpleList(api, b, s.optString("label"), "/settings-center/departments", can, listOf(Fld("name", "Name *"), Fld("description", "Description", true)), { it.optString("name") }, { it.str("description") }, close)
            "project-types" -> SimpleList(api, b, s.optString("label"), "/settings-center/project-types", can, listOf(Fld("name", "Name *")), { it.optString("name") }, { null }, close)
            "service-categories" -> SimpleList(api, b, s.optString("label"), "/settings-center/service-categories", can, listOf(Fld("name", "Name *")), { it.optString("name") }, { r -> r.optInt("suppliers").takeIf { it > 0 }?.let { "$it supplier${if (it == 1) "" else "s"}" } }, close)
            "asset-categories" -> AssetCategories(api, b, can, close)
            "notification-templates" -> Templates(api, b, can, close)
            "addresses" -> Addresses(api, b, close)
        }
        return
    }
    Column(Modifier.fillMaxSize().background(KitPage)) {
        HeroBar(b, "Settings", onBack)
        val d = data
        if (d == null) { Loaded(b, error) { reload++ }; return@Column }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 10.dp, bottom = 40.dp)) {
            val rows = d.list("data")
            if (rows.isEmpty()) item { Text("You don't have access to any settings page.", color = KitMuted, modifier = Modifier.padding(24.dp)) }
            items(rows) { r -> Row2(r.optString("label"), null, r.optInt("count").toString()) { section = r } }
        }
    }
}

private class Fld(val key: String, val label: String, val multi: Boolean = false)

/** A list with ＋ Add, tap-to-edit and delete — for the pages that are only a name (and a note). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SimpleList(api: ApiClient, b: Branding, title: String, path: String, can: JSONObject, fields: List<Fld>, name: (JSONObject) -> String, sub: (JSONObject) -> String?, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var rows by remember { mutableStateOf<List<JSONObject>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<JSONObject?>(null) }       // an empty object = a new one
    var confirm by remember { mutableStateOf<JSONObject?>(null) }
    LaunchedEffect(reload) {
        error = null
        try { rows = withContext(Dispatchers.IO) { api.get(path) }.list("data") } catch (e: Exception) { error = e.message ?: "Could not load" }
    }
    BackHandler { onBack() }
    Column(Modifier.fillMaxSize().background(KitPage)) {
        HeroBar(b, title, onBack)
        val list = rows
        if (list == null) { Loaded(b, error) { reload++ }; return@Column }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 10.dp, bottom = 40.dp)) {
            if (can.optBoolean("create")) item { Btn("＋  Add", KitGood, Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth()) { editing = JSONObject() } }
            if (list.isEmpty()) item { Text("Nothing here yet.", color = KitMuted, modifier = Modifier.padding(24.dp)) }
            items(list, key = { it.optInt("id") }) { r -> Row2(name(r), sub(r)) { if (can.optBoolean("edit") || can.optBoolean("delete")) editing = r } }
        }
    }
    editing?.let { e ->
        val isNew = !e.has("id")
        val vals = remember(e) { mutableStateMapOf<String, String>().also { m -> fields.forEach { f -> m[f.key] = e.str(f.key).orEmpty() } } }
        val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { editing = null }, sheetState = sheet, containerColor = KitCard) {
            Column(Modifier.navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 12.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(if (isNew) "New · $title" else "Edit · $title", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = KitInk)
                fields.forEach { f -> Input(f.label, vals[f.key].orEmpty(), { vals[f.key] = it }, singleLine = !f.multi) }
                if (isNew || can.optBoolean("edit")) Btn("Save", KitGood, Modifier.fillMaxWidth(), vals[fields.first().key].orEmpty().isNotBlank()) {
                    val body = JSONObject().also { j -> fields.forEach { f -> j.put(f.key, vals[f.key].orEmpty().trim()) } }
                    scope.go("Saved", { if (isNew) api.send("POST", path, body) else api.send("PUT", "$path/${e.optInt("id")}", body) }) { editing = null; reload++ }
                }
                if (!isNew && can.optBoolean("delete")) DangerBtn("Delete") { confirm = e }
            }
        }
    }
    confirm?.let { e ->
        SwalConfirm(title = "Delete ${name(e)}?", text = "This cannot be undone.", confirmText = "Yes, delete", onCancel = { confirm = null },
            onConfirm = { confirm = null; scope.go("Deleted", { api.delete("$path/${e.optInt("id")}") }) { editing = null; reload++ } })
    }
}

private val FieldTypes = listOf("text", "number", "date", "email", "checkbox", "select", "textarea")

@Composable
private fun Chip(label: String, on: Boolean, onClick: () -> Unit) {
    Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (on) Color.White else KitInk, maxLines = 1,
        modifier = Modifier.clip(RoundedCornerShape(20.dp)).background(if (on) KitInk else KitSoft).clickable { onClick() }.padding(horizontal = 14.dp, vertical = 8.dp))
}

/** Asset categories: a name, a note, an optional parent category and the extra fields an asset of this kind carries. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AssetCategories(api: ApiClient, b: Branding, can: JSONObject, onBack: () -> Unit) {
    val path = "/settings-center/asset-categories"
    val scope = rememberCoroutineScope()
    var rows by remember { mutableStateOf<List<JSONObject>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<JSONObject?>(null) }
    var confirm by remember { mutableStateOf<JSONObject?>(null) }
    LaunchedEffect(reload) {
        error = null
        try { rows = withContext(Dispatchers.IO) { api.get(path) }.list("data") } catch (e: Exception) { error = e.message ?: "Could not load" }
    }
    BackHandler { onBack() }
    Column(Modifier.fillMaxSize().background(KitPage)) {
        HeroBar(b, "Asset categories", onBack)
        val list = rows
        if (list == null) { Loaded(b, error) { reload++ }; return@Column }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 10.dp, bottom = 40.dp)) {
            if (can.optBoolean("create")) item { Btn("＋  Add", KitGood, Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth()) { editing = JSONObject() } }
            if (list.isEmpty()) item { Text("Nothing here yet.", color = KitMuted, modifier = Modifier.padding(24.dp)) }
            items(list, key = { it.optInt("id") }) { r ->
                val n = r.list("fields").size
                Row2(r.optString("name"), listOfNotNull(r.str("parent")?.let { "Under $it" }, n.takeIf { it > 0 }?.let { "$it extra field${if (it == 1) "" else "s"}" }).joinToString(" · ")) { if (can.optBoolean("edit") || can.optBoolean("delete")) editing = r }
            }
        }
    }
    editing?.let { e ->
        val isNew = !e.has("id")
        var name by remember(e) { mutableStateOf(e.str("name").orEmpty()) }
        var desc by remember(e) { mutableStateOf(e.str("description").orEmpty()) }
        var parent by remember(e) { mutableStateOf(if (e.has("parent_id") && !e.isNull("parent_id")) e.optInt("parent_id") else 0) }
        val flds = remember(e) { mutableStateListOf<Pair<String, String>>().also { l -> e.list("fields").forEach { l.add(it.optString("name") to it.optString("type", "text")) } } }
        val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { editing = null }, sheetState = sheet, containerColor = KitCard) {
            Column(Modifier.navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 12.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(if (isNew) "New asset category" else "Edit asset category", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = KitInk)
                Input("Name *", name, { name = it })
                Input("Description", desc, { desc = it }, singleLine = false)
                Text("Under (optional)", color = KitMuted, fontSize = 12.sp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("None", parent == 0) { parent = 0 }
                    rows.orEmpty().filter { it.optInt("id") != e.optInt("id") && it.isNull("parent_id") }.forEach { p -> Chip(p.optString("name"), parent == p.optInt("id")) { parent = p.optInt("id") } }
                }
                Text("Extra fields on an asset of this kind", color = KitMuted, fontSize = 12.sp)
                flds.forEachIndexed { i, (fn, ft) ->
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(KitSoft).padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.weight(1f)) { Input("Field name", fn, { flds[i] = it to ft }) }
                            Text("✕", color = KitDanger, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { flds.removeAt(i) }.padding(12.dp))
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            FieldTypes.forEach { t -> Chip(t, ft == t) { flds[i] = fn to t } }
                        }
                    }
                }
                Text("＋ Add a field", color = KitGood, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { flds.add("" to "text") }.padding(vertical = 6.dp))
                if (isNew || can.optBoolean("edit")) Btn("Save", KitGood, Modifier.fillMaxWidth(), name.isNotBlank()) {
                    val body = JSONObject().put("name", name.trim()).put("description", desc.trim()).put("parent_id", if (parent == 0) JSONObject.NULL else parent)
                        .put("fields", JSONArray().also { a -> flds.filter { it.first.isNotBlank() }.forEach { a.put(JSONObject().put("name", it.first.trim()).put("type", it.second)) } })
                    scope.go("Saved", { if (isNew) api.send("POST", path, body) else api.send("PUT", "$path/${e.optInt("id")}", body) }) { editing = null; reload++ }
                }
                if (!isNew && can.optBoolean("delete")) DangerBtn("Delete") { confirm = e }
            }
        }
    }
    confirm?.let { e ->
        SwalConfirm(title = "Delete ${e.optString("name")}?", text = "This cannot be undone.", confirmText = "Yes, delete", onCancel = { confirm = null },
            onConfirm = { confirm = null; scope.go("Deleted", { api.delete("$path/${e.optInt("id")}") }) { editing = null; reload++ } })
    }
}

/** Notification templates: the wording of every message the system sends. A template you have not changed uses the built-in text. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Templates(api: ApiClient, b: Branding, can: JSONObject, onBack: () -> Unit) {
    val path = "/settings-center/notification-templates"
    val scope = rememberCoroutineScope()
    var data by remember { mutableStateOf<JSONObject?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    var open by remember { mutableStateOf<JSONObject?>(null) }        // the template being edited (full detail)
    var confirmReset by remember { mutableStateOf(false) }
    LaunchedEffect(reload) {
        error = null
        try { data = withContext(Dispatchers.IO) { api.get(path) } } catch (e: Exception) { error = e.message ?: "Could not load" }
    }
    BackHandler { onBack() }
    Column(Modifier.fillMaxSize().background(KitPage)) {
        HeroBar(b, "Notification templates", onBack)
        val d = data
        if (d == null) { Loaded(b, error) { reload++ }; return@Column }
        val q = query.trim().lowercase()
        val rows = d.list("data").filter { q.isEmpty() || it.optString("label").lowercase().contains(q) || it.optString("group").lowercase().contains(q) }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 6.dp, bottom = 40.dp)) {
            item { Box(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) { Input("Search", query, { query = it }) } }
            items(rows, key = { it.optString("type") }) { r ->
                Row2(r.optString("label"), r.optString("group"), if (r.optBoolean("custom")) "Edited" else null) {
                    scope.launch {
                        try { open = withContext(Dispatchers.IO) { api.get("$path/${r.optString("type")}") } } catch (e: Exception) { AppToast.show(e.message ?: "Could not open") }
                    }
                }
            }
        }
    }
    open?.let { o ->
        val t = o.optJSONObject("data") ?: return@let
        val type = t.optString("type")
        var subject by remember(o) { mutableStateOf(t.str("subject").orEmpty()) }
        var body by remember(o) { mutableStateOf(t.str("body").orEmpty()) }
        val vars = o.optJSONObject("vars")?.optJSONArray(type)?.let { a -> (0 until a.length()).map { a.getString(it) } }.orEmpty()
        val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { open = null }, sheetState = sheet, containerColor = KitCard) {
            Column(Modifier.navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 12.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(t.optString("label"), fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = KitInk)
                if (!t.optBoolean("custom")) Text("Using the built-in wording. Save to replace it.", color = KitMuted, fontSize = 12.sp)
                if (vars.isNotEmpty()) Text("You can use: " + vars.joinToString("  ") { "{$it}" }, color = KitMuted, fontSize = 12.sp)
                Input("Subject *", subject, { subject = it })
                Input("Message *", body, { body = it }, singleLine = false)
                if (can.optBoolean("edit")) {
                    Btn("Save", KitGood, Modifier.fillMaxWidth(), subject.isNotBlank() && body.isNotBlank()) {
                        scope.go("Template saved", { api.send("PUT", "$path/$type", JSONObject().put("subject", subject.trim()).put("body", body)) }) { open = null; reload++ }
                    }
                    if (t.optBoolean("custom")) DangerBtn("Reset to built-in wording") { confirmReset = true }
                }
            }
        }
        if (confirmReset) SwalConfirm(title = "Reset this template?", text = "Your wording is removed and the built-in text is used again.", confirmText = "Yes, reset", onCancel = { confirmReset = false },
            onConfirm = { confirmReset = false; scope.go("Template reset", { api.delete("$path/$type") }) { open = null; reload++ } })
    }
}

/** Delivery and billing addresses of one project — the ones the purchase-order form offers. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Addresses(api: ApiClient, b: Branding, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var projects by remember { mutableStateOf<List<JSONObject>?>(null) }
    var project by remember { mutableStateOf<JSONObject?>(null) }
    var rows by remember { mutableStateOf<List<JSONObject>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var adding by remember { mutableStateOf<String?>(null) }          // "delivery" | "billing"
    var confirm by remember { mutableStateOf<JSONObject?>(null) }
    LaunchedEffect(Unit) { projects = runCatching { withContext(Dispatchers.IO) { api.list("projects").items } }.getOrDefault(emptyList()) }
    LaunchedEffect(project, reload) {
        val p = project ?: return@LaunchedEffect
        error = null
        try { rows = withContext(Dispatchers.IO) { api.get("/projects/${p.optString("uuid")}/addresses") }.list("data") } catch (e: Exception) { error = e.message ?: "Could not load" }
    }
    val back = { if (project != null) { project = null; rows = null } else onBack() }
    BackHandler { back() }
    Column(Modifier.fillMaxSize().background(KitPage)) {
        HeroBar(b, project?.optString("name") ?: "Addresses", { back() })
        val p = project
        if (p == null) {
            val list = projects
            if (list == null) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { com.example.gavanhomes.ui.common.EstateLoader(b.base) }
            else LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 10.dp, bottom = 40.dp)) {
                item { Text("Choose a project", color = KitMuted, modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) }
                items(list, key = { it.optInt("id") }) { r -> Row2(r.optString("name"), r.str("city")) { project = r; rows = null } }
            }
            return@Column
        }
        val list = rows
        if (list == null) { Loaded(b, error) { reload++ }; return@Column }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 10.dp, bottom = 40.dp)) {
            item {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Btn("＋  Delivery", KitGood, Modifier.weight(1f)) { adding = "delivery" }
                    Btn("＋  Billing", KitGood, Modifier.weight(1f)) { adding = "billing" }
                }
            }
            if (list.isEmpty()) item { Text("No addresses for this project yet.", color = KitMuted, modifier = Modifier.padding(24.dp)) }
            items(list, key = { it.optInt("id") }) { r ->
                val billing = r.optString("type") == "billing"
                Row2(
                    if (billing) r.str("company_name") ?: "Billing" else r.str("contact_name") ?: "Delivery",
                    listOfNotNull(r.str("address"), r.str("state"), r.str("contact_number"), r.str("gstin")?.let { "GSTIN $it" }).joinToString(" · "),
                    if (billing) "Billing" else "Delivery",
                ) { confirm = r }
            }
        }
    }
    val p = project
    adding?.let { kind ->
        val vals = remember(kind) { mutableStateMapOf<String, String>() }
        val billing = kind == "billing"
        val need = if (billing) listOf("company_name", "address", "state") else listOf("address", "state", "contact_name", "contact_number")
        val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { adding = null }, sheetState = sheet, containerColor = KitCard) {
            Column(Modifier.navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 12.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(if (billing) "New billing address" else "New delivery address", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = KitInk)
                if (billing) Input("Company name *", vals["company_name"].orEmpty(), { vals["company_name"] = it })
                Input("Address *", vals["address"].orEmpty(), { vals["address"] = it }, singleLine = false)
                Input("State *", vals["state"].orEmpty(), { vals["state"] = it })
                if (billing) Input("GSTIN", vals["gstin"].orEmpty(), { vals["gstin"] = it.uppercase() })
                else {
                    Input("Contact name *", vals["contact_name"].orEmpty(), { vals["contact_name"] = it })
                    Input("Contact number *", vals["contact_number"].orEmpty(), { vals["contact_number"] = it.filter(Char::isDigit).take(15) }, keyboard = androidx.compose.ui.text.input.KeyboardType.Phone)
                }
                Btn("Save", KitGood, Modifier.fillMaxWidth(), need.all { !vals[it].isNullOrBlank() } && p != null) {
                    val body = JSONObject().also { j -> vals.forEach { (k, v) -> if (v.isNotBlank()) j.put(k, v.trim()) } }
                    scope.go("Address saved", { api.send("POST", "/projects/${p!!.optString("uuid")}/addresses/$kind", body) }) { adding = null; reload++ }
                }
            }
        }
    }
    confirm?.let { r ->
        SwalConfirm(title = "Remove this address?", text = r.optString("address"), confirmText = "Yes, remove", onCancel = { confirm = null },
            onConfirm = { confirm = null; scope.go("Removed", { api.delete("/projects/${p?.optString("uuid")}/addresses/${r.optInt("id")}") }) { reload++ } })
    }
}
