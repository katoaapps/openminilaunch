package com.katoaapps.openminilaunch.ui.conversations

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.katoaapps.openminilaunch.R
import com.katoaapps.openminilaunch.ui.components.PageHeader
import com.katoaapps.openminilaunch.ui.theme.Dimens
import com.katoaapps.openminilaunch.ui.theme.MinkFeatureColors
import com.katoaapps.openminilaunch.ui.theme.Muted

@Composable
internal fun ConversationTourPreview(
    step: ConversationTourStep,
    registry: ConversationTourTargetRegistry,
    embedded: Boolean,
    goBack: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxSize().zIndex(20f),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            Modifier.fillMaxSize().then(
                if (embedded) Modifier else Modifier.statusBarsPadding().navigationBarsPadding(),
            ),
        ) {
            if (!embedded) PageHeader(stringResource(R.string.conversations), goBack)
            when (step.scene) {
                ConversationTourScene.MESSAGE_DETAIL,
                ConversationTourScene.MESSAGE_ACTIONS,
                ConversationTourScene.CONTACT_LINKER -> TourMessageDetailScene(step.scene, registry)
                else -> {
                    ConversationSectionTabs(step.section, onSelected = {})
                    Box(Modifier.fillMaxWidth().weight(1f)) {
                        when (step.scene) {
                            ConversationTourScene.MESSAGE_LIST -> TourMessageList(registry)
                            ConversationTourScene.FAVORITES_LIST -> TourFavoritesList(registry)
                            ConversationTourScene.FAVORITE_QUICK_SETTINGS -> {
                                TourFavoriteDialog(TourFavoriteDialogPage.QUICK_SETTINGS, registry)
                            }
                            ConversationTourScene.FAVORITE_ACTIONS -> {
                                TourFavoriteDialog(TourFavoriteDialogPage.ACTIONS, registry)
                            }
                            ConversationTourScene.FAVORITE_CLIENTS -> {
                                TourFavoriteDialog(TourFavoriteDialogPage.CLIENTS, registry)
                            }
                            ConversationTourScene.CLIENT_LINKER -> TourClientLinker(registry)
                            ConversationTourScene.SHORTCUTS_LIST -> TourShortcutsList(registry)
                            ConversationTourScene.SHORTCUT_ACTIONS -> TourShortcutActions(registry)
                            else -> Unit
                        }
                    }
                }
            }
        }
    }
}
@Composable
private fun TourMessageList(registry: ConversationTourTargetRegistry) {
    Column(
        Modifier.fillMaxSize().padding(horizontal = Dimens.dp16, vertical = Dimens.dp10),
        verticalArrangement = Arrangement.spacedBy(Dimens.dp10),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .conversationTourTarget(registry, ConversationTourTarget.MESSAGE_CARD),
            shape = RoundedCornerShape(Dimens.dp18),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Row(Modifier.padding(Dimens.dp14), verticalAlignment = Alignment.CenterVertically) {
                TourProviderIcon(Icons.Default.Forum, MinkFeatureColors.GoogleMessages, Dimens.dp42)
                Column(Modifier.weight(1f).padding(horizontal = Dimens.dp12)) {
                    Text(
                        ConversationTourFixtures.CONTACT_NAME,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        ConversationTourFixtures.GOOGLE_MESSAGES,
                        color = MinkFeatureColors.GoogleMessages,
                        fontSize = Dimens.sp11,
                    )
                    Text(
                        ConversationTourFixtures.MESSAGE,
                        modifier = Modifier.padding(top = Dimens.dp4),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                    )
                }
                Text("Now", color = Muted, fontSize = Dimens.sp11)
            }
        }
    }
}

@Composable
private fun TourMessageDetailScene(
    scene: ConversationTourScene,
    registry: ConversationTourTargetRegistry,
) {
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = Dimens.dp8, vertical = Dimens.dp6),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = {}) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back))
                }
                TourProviderIcon(Icons.Default.Forum, MinkFeatureColors.GoogleMessages, Dimens.dp38)
                Column(Modifier.weight(1f).padding(horizontal = Dimens.dp10)) {
                    Text(ConversationTourFixtures.CONTACT_NAME, fontWeight = FontWeight.Bold)
                    Text(
                        ConversationTourFixtures.GOOGLE_MESSAGES,
                        color = Muted,
                        fontSize = Dimens.sp11,
                    )
                }
                IconButton(
                    onClick = {},
                    modifier = Modifier.conversationTourTarget(
                        registry,
                        ConversationTourTarget.MESSAGE_ACTION_BUTTON,
                    ),
                ) {
                    Icon(Icons.Default.MoreVert, stringResource(R.string.chat_actions))
                }
            }
            Column(
                Modifier.fillMaxWidth().weight(1f).padding(horizontal = Dimens.dp16),
                verticalArrangement = Arrangement.spacedBy(Dimens.dp10),
            ) {
                TourMessageBubble(
                    text = ConversationTourFixtures.PREVIOUS_MESSAGE,
                    outgoing = true,
                )
                TourMessageBubble(
                    text = ConversationTourFixtures.MESSAGE,
                    outgoing = false,
                )
            }
        }
        if (scene == ConversationTourScene.MESSAGE_ACTIONS) {
            TourShortcutActionMenu(
                registry = registry,
                modifier = Modifier.align(Alignment.TopEnd).padding(top = 58.dp, end = Dimens.dp14),
            )
        }
        if (scene == ConversationTourScene.CONTACT_LINKER) {
            TourContactLinker(registry)
        }
    }
}

@Composable
private fun ColumnScope.TourMessageBubble(text: String, outgoing: Boolean) {
    Surface(
        modifier = Modifier.align(if (outgoing) Alignment.End else Alignment.Start).widthIn(max = 310.dp),
        shape = RoundedCornerShape(Dimens.dp18),
        color = if (outgoing) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
    ) {
        Text(text, Modifier.padding(horizontal = Dimens.dp14, vertical = Dimens.dp10))
    }
}

@Composable
internal fun TourShortcutActionMenu(
    registry: ConversationTourTargetRegistry,
    modifier: Modifier = Modifier,
    wholeMenuTarget: Boolean = false,
) {
    Surface(
        modifier = modifier.widthIn(min = 250.dp).then(
            if (wholeMenuTarget) {
                Modifier.conversationTourTarget(registry, ConversationTourTarget.SHORTCUT_ACTIONS)
            } else {
                Modifier
            },
        ),
        shape = RoundedCornerShape(Dimens.dp18),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = Dimens.dp12,
    ) {
        Column(Modifier.padding(vertical = Dimens.dp6)) {
            TourActionRow(
                icon = Icons.AutoMirrored.Filled.OpenInNew,
                label = stringResource(R.string.open_conversation),
                target = ConversationTourTarget.ACTION_OPEN_CHAT,
                registry = registry,
                enabledTarget = !wholeMenuTarget,
            )
            TourActionRow(
                icon = Icons.Default.Star,
                label = stringResource(R.string.add_to_favorites),
                target = ConversationTourTarget.ACTION_ADD_FAVORITE,
                registry = registry,
                enabledTarget = !wholeMenuTarget,
            )
            TourActionRow(
                icon = Icons.Default.Link,
                label = stringResource(R.string.link_to_contact),
                target = ConversationTourTarget.ACTION_LINK_CONTACT,
                registry = registry,
                enabledTarget = !wholeMenuTarget,
            )
        }
    }
}

@Composable
private fun TourActionRow(
    icon: ImageVector,
    label: String,
    target: ConversationTourTarget,
    registry: ConversationTourTargetRegistry,
    enabledTarget: Boolean,
) {
    Row(
        Modifier.fillMaxWidth().then(
            if (enabledTarget) Modifier.conversationTourTarget(registry, target) else Modifier,
        ).padding(horizontal = Dimens.dp16, vertical = Dimens.dp12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null)
        Text(label, Modifier.padding(start = Dimens.dp12), fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun BoxScope.TourContactLinker(registry: ConversationTourTargetRegistry) {
    Surface(
        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(.66f),
        shape = RoundedCornerShape(topStart = Dimens.dp28, topEnd = Dimens.dp28),
        color = MaterialTheme.colorScheme.background,
        shadowElevation = Dimens.dp16,
    ) {
        Column(Modifier.padding(Dimens.dp18)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.link_to_contact), fontWeight = FontWeight.Black)
                    Text(ConversationTourFixtures.GOOGLE_MESSAGES, color = Muted, fontSize = Dimens.sp12)
                }
                Icon(Icons.Default.Close, stringResource(R.string.close))
            }
            Spacer(Modifier.height(Dimens.dp12))
            TourContactRow(
                name = ConversationTourFixtures.CONTACT_NAME,
                detail = ConversationTourFixtures.PHONE_NUMBER,
                selected = true,
                modifier = Modifier.conversationTourTarget(
                    registry,
                    ConversationTourTarget.CONTACT_LIST,
                ),
            )
            TourContactRow("Jordan Lee", "(415) 555-0177", false)
            TourContactRow("Priya Shah", "(415) 555-0194", false)
        }
    }
}

@Composable
private fun TourContactRow(
    name: String,
    detail: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.fillMaxWidth().padding(vertical = Dimens.dp9),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TourAvatar(name, Dimens.dp40)
        Column(Modifier.weight(1f).padding(horizontal = Dimens.dp10)) {
            Text(name, fontWeight = FontWeight.Bold)
            Text(detail, color = Muted, fontSize = Dimens.sp12)
        }
        if (selected) Icon(Icons.Default.Check, null, tint = MaterialTheme.colorScheme.primary)
    }
}
