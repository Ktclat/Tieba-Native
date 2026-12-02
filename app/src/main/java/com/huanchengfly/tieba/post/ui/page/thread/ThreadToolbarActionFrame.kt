package com.huanchengfly.tieba.post.ui.page.thread

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
internal fun ThreadToolbarActionFrame(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier.heightIn(min = 23.dp).widthIn(min = 23.dp)
            .border(1.7.dp, LocalContentColor.current, RoundedCornerShape(6.dp))
            .padding(horizontal = 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}
