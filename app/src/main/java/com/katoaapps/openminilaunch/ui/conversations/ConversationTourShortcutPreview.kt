package com.katoaapps.openminilaunch.ui.conversations

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import com.katoaapps.openminilaunch.ui.theme.Dimens
import com.katoaapps.openminilaunch.ui.theme.MinkFeatureColors

@Composable
internal fun TourShortcutsList(registry: ConversationTourTargetRegistry) {
    Column(Modifier.fillMaxSize().padding(Dimens.dp16)) {
        Text(
            ConversationTourFixtures.GOOGLE_MESSAGES,
            fontWeight = FontWeight.Black,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TourClientTile(
            app = ConversationTourFixtures.GOOGLE_MESSAGES,
            chat = ConversationTourFixtures.CONTACT_NAME,
            color = MinkFeatureColors.GoogleMessages,
            modifier = Modifier.padding(top = Dimens.dp8).conversationTourTarget(
                registry,
                ConversationTourTarget.SHORTCUT_CARD,
            ),
        )
    }
}

@Composable
internal fun TourShortcutActions(registry: ConversationTourTargetRegistry) {
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.padding(Dimens.dp16)) {
            Text(ConversationTourFixtures.GOOGLE_MESSAGES, fontWeight = FontWeight.Black)
            TourClientTile(
                app = ConversationTourFixtures.GOOGLE_MESSAGES,
                chat = ConversationTourFixtures.CONTACT_NAME,
                color = MinkFeatureColors.GoogleMessages,
                modifier = Modifier.padding(top = Dimens.dp8),
            )
        }
        TourShortcutActionMenu(
            registry = registry,
            modifier = Modifier.align(Alignment.Center),
            wholeMenuTarget = true,
        )
    }
}
