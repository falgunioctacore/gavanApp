package com.example.gavanhomes.ui.tasks

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.gavanhomes.data.ApiException
import com.example.gavanhomes.ui.common.KitCard
import com.example.gavanhomes.ui.common.KitGood
import com.example.gavanhomes.ui.common.KitInk
import com.example.gavanhomes.ui.common.KitMuted
import com.example.gavanhomes.ui.projects.form.Input

/** A site task is not completed without a remark or a photo: the server answers 422 on "remark" and the app asks for the remark. */
internal fun needsRemark(e: Exception): Boolean = (e as? ApiException)?.errors?.containsKey("remark") == true

/** Asks for the remark that completes a site task (a photo can be added in the task's discussion instead). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CompletionRemarkSheet(onClose: () -> Unit, onDone: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    ModalBottomSheet(onDismissRequest = onClose, containerColor = KitCard) {
        Column(Modifier.navigationBarsPadding().imePadding().padding(horizontal = 20.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Complete this site task", fontWeight = FontWeight.ExtraBold, fontSize = 19.sp, color = KitInk)
            Text("A site task needs a remark or a photo before it is completed. Write what was done here — or add a photo in the task's discussion and complete it again.", color = KitMuted, fontSize = 13.sp)
            Input("What was done?", text, { text = it; error = null }, error, singleLine = false)
            Text("Save remark and complete", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(KitGood).clickable { if (text.isBlank()) error = "Please write a remark." else onDone(text.trim()) }.padding(vertical = 15.dp))
        }
    }
}
