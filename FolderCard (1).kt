package com.padhai.mode

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Glass card: title, daayin taraf summary, andar ki cheezein hamesha khuli. */
@Composable
fun FolderCard(title: String, summary: String = "", content: @Composable ColumnScope.() -> Unit) {
    NexoCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(themed(12, 18).dp), verticalArrangement = Arrangement.spacedBy(themed(8, 14).dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(title, fontSize = themed(16, 18).sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Text(summary, fontSize = 13.sp, color = if (summary == "All good") androidx.compose.ui.graphics.Color(0xFF4ADE80) else MaterialTheme.colorScheme.primary)
            }
            content()
        }
    }
}
