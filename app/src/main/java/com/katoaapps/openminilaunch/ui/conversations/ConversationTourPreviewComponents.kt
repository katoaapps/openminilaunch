package com.katoaapps.openminilaunch.ui.conversations

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.katoaapps.openminilaunch.ui.theme.Dimens
import com.katoaapps.openminilaunch.ui.theme.Muted

@Composable
internal fun TourClientTile(
    app: String,
    chat: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.width(132.dp),
        shape = RoundedCornerShape(Dimens.dp16),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(Dimens.dp1, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(Dimens.dp10), horizontalAlignment = Alignment.CenterHorizontally) {
            TourProviderIcon(app.take(1), color, Dimens.dp40)
            Text(chat, Modifier.padding(top = Dimens.dp5), fontWeight = FontWeight.Bold, maxLines = 1)
            Text(app, color = Muted, fontSize = Dimens.sp10, maxLines = 1)
        }
    }
}

@Composable
internal fun TourProviderIcon(glyph: String, color: Color, size: Dp) {
    Box(
        Modifier.size(size).background(color, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(glyph, color = Color.White, fontWeight = FontWeight.Black)
    }
}

@Composable
internal fun TourProviderIcon(icon: ImageVector, color: Color, size: Dp) {
    Box(
        Modifier.size(size).background(color, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(size * .58f))
    }
}

@Composable
internal fun TourAvatar(name: String, size: Dp, ring: Boolean = false) {
    Surface(
        modifier = Modifier.size(size),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.secondaryContainer,
        border = if (ring) BorderStroke(Dimens.dp3, Color(0xFFCA4E78)) else null,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(Icons.Default.Person, name, tint = MaterialTheme.colorScheme.onSecondaryContainer)
        }
    }
}
