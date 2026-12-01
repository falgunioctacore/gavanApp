package com.example.gavanhomes.ui.files

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.gavanhomes.data.ApiClient
import com.example.gavanhomes.data.ApiException
import com.example.gavanhomes.data.str
import com.example.gavanhomes.ui.common.AppToast
import com.example.gavanhomes.ui.common.Branding
import com.example.gavanhomes.ui.common.Downloads
import com.example.gavanhomes.ui.common.KitDanger
import com.example.gavanhomes.ui.common.KitGood
import com.example.gavanhomes.ui.common.KitInk
import com.example.gavanhomes.ui.common.KitMuted
import com.example.gavanhomes.ui.common.SwalConfirm
import com.example.gavanhomes.ui.inventory.InvAmber
import com.example.gavanhomes.ui.inventory.InvBlue
import com.example.gavanhomes.ui.inventory.InvPurple
import com.example.gavanhomes.ui.inventory.PeoplePick
import com.example.gavanhomes.ui.leads.Choice
import com.example.gavanhomes.ui.leads.ChoiceSheet
import com.example.gavanhomes.ui.leads.SmallAction
import com.example.gavanhomes.ui.procurement.ActionButton
import com.example.gavanhomes.ui.projects.form.Input
import com.example.gavanhomes.ui.tasks.objs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** What the actions work on: a folder (with everything inside it), the ticked files, or both. */
class ToolTarget(val title: String, val fileIds: List<String>, val folderIds: List<String>)

/**
 * The website's folder menu and bulk actions: move, department and category, who can see it, share with people or a role, link a folder to a
 * booking, download as ZIP and delete. Data: GET /file-center/tool-options, POST /file-center/tools.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FileToolsSheet(api: ApiClient, b: Branding, uuid: String, target: ToolTarget, onClose: () -> Unit, onDone: () -> Unit, extra: List<Pair<String, () -> Unit>> = emptyList()) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var o by remember { mutableStateOf<JSONObject?>(null) }
    var pick by remember { mutableStateOf<String?>(null) }          // which list is open
    var confirm by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    LaunchedEffect(uuid) {
        try { o = withContext(Dispatchers.IO) { api.detail("/projects/$uuid/file-center/tool-options") } }
        catch (e: Exception) { AppToast.show(e.message ?: "Could not load"); onClose() }
    }
    val x = o ?: return
    val can = x.optJSONObject("can") ?: JSONObject()
    val oneFolder = target.folderIds.size == 1 && target.fileIds.isEmpty()

    fun run(action: String, fields: JSONObject.() -> Unit = {}) {
        if (busy) return
        busy = true
        val body = JSONObject().put("action", action).put("file_ids", JSONArray(target.fileIds.mapNotNull { it.toIntOrNull() })).put("folder_ids", JSONArray(target.folderIds.mapNotNull { it.toIntOrNull() }))
        body.fields()
        scope.launch {
            try { val r = withContext(Dispatchers.IO) { api.send("POST", "/projects/$uuid/file-center/tools", body) }; AppToast.show(r.str("message") ?: "Done"); onDone() }
            catch (e: ApiException) { AppToast.show(e.errors.values.firstOrNull { it.isNotBlank() } ?: e.message ?: "Could not do that") }
            catch (e: Exception) { AppToast.show(e.message ?: "Could not do that") }
            busy = false; pick = null
        }
    }
    fun zip() {
        val q = "file_ids=" + target.fileIds.joinToString(",") + "&folder_ids=" + target.folderIds.joinToString(",")
        AppToast.show("Preparing the ZIP…")
        scope.launch {
            try {
                val (served, bytes) = withContext(Dispatchers.IO) { api.download("/projects/$uuid/file-center/zip?$q") }
                val name = if (served.endsWith(".zip", true)) served else target.title.replace(Regex("[^A-Za-z0-9 _-]"), " ").trim().ifBlank { "files" } + ".zip"
                val uri = withContext(Dispatchers.IO) { Downloads.save(context, name, "application/zip", bytes) }
                Downloads.notifyReady(context, "ZIP ready", name, "application/zip", uri)
                AppToast.show("$name saved to Downloads/GavanHomes"); onDone()
            } catch (e: Exception) { AppToast.show(e.message ?: "Could not make the ZIP") }
        }
    }

    ModalBottomSheet(onDismissRequest = onClose, containerColor = com.example.gavanhomes.ui.common.KitCard, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(target.title, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = KitInk)
            if (oneFolder) Text("Applies to the folder and everything inside it.", color = KitMuted, fontSize = 12.sp)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                extra.forEach { (label, go) -> SmallAction(label, b.base) { go() } }
                if (can.optBoolean("edit")) {
                    SmallAction("Move", InvPurple) { pick = "move" }
                    SmallAction("Department", InvBlue) { pick = "department" }
                    SmallAction("Category", InvBlue) { pick = "category" }
                    SmallAction("Who can see it", InvAmber) { pick = "access" }
                    SmallAction("Share with people", KitGood) { pick = "people" }
                    SmallAction("Share with a role", KitGood) { pick = "role" }
                    if (oneFolder) SmallAction("Link to a booking", InvPurple) { pick = "booking" }
                }
                SmallAction("⤓  Download ZIP", InvBlue) { zip() }
                if (can.optBoolean("delete")) SmallAction("Delete", KitDanger) { confirm = true }
            }
            if (busy) Text("Please wait…", color = KitMuted, fontSize = 13.sp)
        }
    }

    fun rows(key: String) = x.objs(key).map { Choice(it.optInt("id").toString(), it.optString("name")) }
    val close = { pick = null }
    when (pick) {
        "move" -> ChoiceSheet("Move to", x.objs("folders").filter { it.optInt("id").toString() !in target.folderIds }.map { Choice(it.optInt("id").toString(), it.optString("name")) }, null, b, allowNone = true, noneLabel = "All files (root)", onClose = close) { id -> pick = null; run("move") { if (id.isNotBlank()) put("target_folder_id", id.toInt()) } }
        "department" -> ChoiceSheet("Department", rows("departments"), null, b, onClose = close) { id -> pick = null; if (id.isNotBlank()) run("classify") { put("department_id", id.toInt()) } }
        "category" -> ChoiceSheet("Category", rows("categories"), null, b, onClose = close) { id -> pick = null; if (id.isNotBlank()) run("classify") { put("category_id", id.toInt()) } }
        "access" -> ChoiceSheet("Who can see it", x.objs("access").map { Choice(it.optString("key"), it.optString("name")) }, null, b, onClose = close) { key -> pick = null; if (key.isNotBlank()) run("access") { put("access", key) } }
        "role" -> ChoiceSheet("Share with a role", x.optJSONArray("roles")?.let { a -> (0 until a.length()).map { Choice(a.getString(it), a.getString(it)) } }.orEmpty(), null, b, onClose = close) { role -> pick = null; if (role.isNotBlank()) run("share") { put("role", role) } }
        "people" -> PeoplePick(x.objs("people"), emptySet(), b, "Share with", onClose = close) { ids -> pick = null; if (ids.isNotEmpty()) run("share") { put("user_ids", JSONArray(ids)) } }
        "booking" -> ChoiceSheet("Link to a booking", rows("bookings"), null, b, allowNone = true, noneLabel = "No booking (unlink)", onClose = close) { id -> pick = null; run("link_booking") { if (id.isNotBlank()) put("booking_id", id.toInt()) } }
    }
    if (confirm) SwalConfirm(title = "Delete ${target.title}?", text = "Files go to the trash, where they can be restored. Folders chosen are removed.", confirmText = "Yes, delete",
        onConfirm = { confirm = false; run("delete") }, onCancel = { confirm = false })
}

/** The category master: categories with their sub-types, added, renamed and removed by an administrator. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoriesSheet(api: ApiClient, b: Branding, uuid: String, onClose: () -> Unit, onChanged: () -> Unit) {
    val scope = rememberCoroutineScope()
    var d by remember { mutableStateOf<JSONObject?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<JSONObject?>(null) }       // the category being renamed
    var parent by remember { mutableStateOf<JSONObject?>(null) }        // a sub-type is being added under this one
    var name by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var removing by remember { mutableStateOf<JSONObject?>(null) }
    LaunchedEffect(uuid, attempt) {
        try { d = withContext(Dispatchers.IO) { api.detail("/projects/$uuid/file-center/categories") } }
        catch (e: Exception) { AppToast.show(e.message ?: "Could not load"); onClose() }
    }
    val x = d ?: return
    val can = x.optBoolean("can")
    fun reset() { editing = null; parent = null; name = ""; error = null }
    fun send(call: () -> JSONObject) {
        scope.launch {
            try { val r = withContext(Dispatchers.IO) { call() }; AppToast.show(r.str("message") ?: "Saved"); reset(); attempt++; onChanged() }
            catch (e: ApiException) { error = e.errors.values.firstOrNull { it.isNotBlank() } ?: e.message }
            catch (e: Exception) { error = e.message ?: "Could not save" }
        }
    }
    ModalBottomSheet(onDismissRequest = onClose, containerColor = com.example.gavanhomes.ui.common.KitCard, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.navigationBarsPadding().imePadding().padding(horizontal = 20.dp).padding(bottom = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("File categories", fontWeight = FontWeight.ExtraBold, fontSize = 19.sp, color = KitInk)
            if (can) {
                Input(editing?.let { "New name for " + it.optString("name") } ?: parent?.let { "Sub-type of " + it.optString("name") } ?: "New category", name, { name = it; error = null }, error)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    ActionButton(if (editing != null) "Save name" else "Add", KitGood) {
                        if (name.isBlank()) { error = "Type a name."; return@ActionButton }
                        val body = JSONObject().put("name", name.trim())
                        editing?.let { body.put("id", it.optInt("id")) }
                        parent?.let { body.put("parent_id", it.optInt("id")) }
                        send { api.send("POST", "/projects/$uuid/file-center/categories", body) }
                    }
                    if (editing != null || parent != null) SmallAction("Cancel", KitMuted) { reset() }
                }
            }
            Column(Modifier.fillMaxWidth().heightIn(max = 400.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                x.objs("rows").forEach { c ->
                    val top = c.optInt("depth") == 0
                    Row(Modifier.fillMaxWidth().padding(start = if (top) 0.dp else 18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(c.optString("name") + (c.optInt("files").takeIf { it > 0 }?.let { "  ($it)" } ?: ""), color = KitInk, fontWeight = if (top) FontWeight.Bold else FontWeight.Normal, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        if (can) {
                            if (top) SmallAction("+ Sub", InvBlue) { reset(); parent = c }
                            SmallAction("✎", InvAmber) { reset(); editing = c; name = c.optString("name") }
                            SmallAction("✕", KitDanger) { removing = c }
                        }
                    }
                }
            }
        }
    }
    removing?.let { c ->
        SwalConfirm(title = "Remove “${c.optString("name")}”?", text = "Only a category that nothing uses can be removed.", confirmText = "Yes, remove",
            onConfirm = { removing = null; send { api.delete("/projects/$uuid/file-center/categories/${c.optInt("id")}") } }, onCancel = { removing = null })
    }
}
