package com.example.gavanhomes.ui.leads

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.gavanhomes.ui.common.KitCard
import com.example.gavanhomes.ui.common.KitInk
import com.example.gavanhomes.ui.common.KitMuted
import com.example.gavanhomes.ui.projects.form.Input
import com.example.gavanhomes.ui.tasks.SendButton

/** A status or label change needs a remark; it is written into the lead's timeline. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RemarkSheet(title: String, onClose: () -> Unit, onSave: (String) -> Unit) {
    var remark by remember { mutableStateOf("") }
    ModalBottomSheet(onDismissRequest = onClose, containerColor = KitCard) {
        Column(Modifier.navigationBarsPadding().imePadding().padding(horizontal = 20.dp).padding(bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = KitInk)
            Text("Why is it changing? The remark is saved in the lead's timeline.", color = KitMuted, fontSize = 13.sp)
            Input("Remark", remark, { remark = it.take(1000) }, singleLine = false)
            SendButton("Save", remark.isNotBlank()) { onSave(remark.trim()) }
        }
    }
}
