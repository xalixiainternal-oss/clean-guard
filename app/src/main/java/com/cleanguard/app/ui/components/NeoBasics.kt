package com.cleanguard.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.cleanguard.app.ui.motion.LocalMotion
import com.cleanguard.app.ui.motion.springSpec
import com.cleanguard.app.ui.motion.tweenSpec
import com.cleanguard.app.ui.theme.LocalNeoColors
import com.cleanguard.app.ui.theme.NeoTokens

@Composable
fun NeoCard(
    modifier: Modifier = Modifier,
    color: Color? = null,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = LocalNeoColors.current
    val bg = color ?: c.surface
    CompositionLocalProvider(LocalContentColor provides contentColorOn(bg, c)) {
        Column(
            modifier = modifier
                .neoSurface(bg, NeoTokens.CardRadius, onClick, Role.Button)
                .padding(contentPadding),
            content = content,
        )
    }
}

@Composable
fun NeoButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = LocalNeoColors.current.sky,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val c = LocalNeoColors.current
    CompositionLocalProvider(LocalContentColor provides contentColorOn(color, c)) {
        Row(
            modifier = modifier
                .heightIn(min = 52.dp)
                .neoSurface(color, NeoTokens.ButtonRadius, onClick, Role.Button, enabled)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp))
            Text(text.uppercase(), style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
fun NeoIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = LocalNeoColors.current.surface,
) {
    val c = LocalNeoColors.current
    Box(
        modifier = modifier
            .size(NeoTokens.MinTouch)
            .neoSurface(color, NeoTokens.ButtonRadius, onClick, Role.Button),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription, tint = contentColorOn(color, c), modifier = Modifier.size(24.dp))
    }
}

@Composable
fun NeoChip(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    onClick: (() -> Unit)? = null,
) {
    val c = LocalNeoColors.current
    CompositionLocalProvider(LocalContentColor provides contentColorOn(color, c)) {
        Row(
            modifier = modifier
                .neoSurface(color, NeoTokens.ButtonRadius, onClick, Role.Button)
                .padding(horizontal = 12.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
            Text(text, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
fun NeoBadge(text: String, color: Color, modifier: Modifier = Modifier) {
    val c = LocalNeoColors.current
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = contentColorOn(color, c),
        modifier = modifier
            .neoBox(color, radius = NeoTokens.PillRadius, shadowOffset = 2.dp)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, subtitle: String? = null) {
    Column(modifier.fillMaxWidth()) {
        Text(text.uppercase(), Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
        if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
fun NeoToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    onColor: Color = LocalNeoColors.current.green,
    contentDescription: String? = null,
) {
    val c = LocalNeoColors.current
    val haptic = LocalHapticFeedback.current
    val trackColor by animateColorAsState(
        if (checked) onColor else c.muted,
        LocalMotion.current.springSpec(stiffness = Spring.StiffnessMediumLow),
        label = "toggleTrack",
    )
    val knobX by animateDpAsState(
        if (checked) 36.dp else 4.dp,
        LocalMotion.current.springSpec(),
        label = "toggleKnob",
    )
    Box(
        modifier = modifier
            .size(width = 72.dp, height = 48.dp)
            .neoBox(trackColor, radius = NeoTokens.PillRadius, shadowOffset = 3.dp)
            .toggleable(
                value = checked,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Switch,
                onValueChange = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onCheckedChange(it)
                },
            )
            .semantics { if (contentDescription != null) this.contentDescription = contentDescription },
    ) {
        Box(
            Modifier
                .align(Alignment.CenterStart)
                .offset { IntOffset(knobX.roundToPx(), 0) }
                .size(32.dp)
                .background(c.surface, CircleShape)
                .border(NeoTokens.Border, c.ink, CircleShape)
        )
    }
}

@Composable
fun NeoCheckbox(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    color: Color = LocalNeoColors.current.green,
    contentDescription: String? = null,
) {
    val c = LocalNeoColors.current
    val fill by animateColorAsState(if (checked) color else c.surface, LocalMotion.current.tweenSpec(160), label = "checkFill")
    Box(
        modifier = modifier
            .size(NeoTokens.MinTouch)
            .toggleable(
                value = checked,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Checkbox,
                onValueChange = onCheckedChange,
            )
            .semantics { if (contentDescription != null) this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(28.dp).neoBox(fill, radius = 6.dp, shadowOffset = 2.dp), contentAlignment = Alignment.Center) {
            if (checked) Icon(Icons.Outlined.Check, null, tint = contentColorOn(color, c), modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
fun NeoTopBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val c = LocalNeoColors.current
    Column(modifier.fillMaxWidth().background(c.background).statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (onBack != null) {
                NeoIconButton(Icons.AutoMirrored.Outlined.ArrowBack, "Kembali", onBack)
            } else if (icon != null) {
                Box(Modifier.size(44.dp).neoBox(c.mint, radius = 10.dp, shadowOffset = 3.dp), contentAlignment = Alignment.Center) {
                    Icon(icon, null, tint = c.onAccent, modifier = Modifier.size(26.dp))
                }
            }
            Column(Modifier.weight(1f)) {
                Text(title.uppercase(), Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            actions()
        }
        Box(Modifier.fillMaxWidth().height(NeoTokens.Border).background(c.ink))
    }
}

data class NeoNavItem(val route: String, val label: String, val icon: ImageVector)

@Composable
fun NeoBottomBar(
    items: List<NeoNavItem>,
    selectedRoute: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalNeoColors.current
    Column(modifier.fillMaxWidth().background(c.surface)) {
        Box(Modifier.fillMaxWidth().height(NeoTokens.Border).background(c.ink))
        // Tinggi mengikuti isi (min 68 dp) agar aman untuk font besar. Jangan pakai fillMaxHeight di sini:
        // slot bottomBar memberi batas tinggi seluruh layar, sehingga bilah akan melebar memenuhi layar.
        Row(Modifier.fillMaxWidth().navigationBarsPadding()) {
            items.forEach { item ->
                val selected = item.route == selectedRoute
                val bg by animateColorAsState(if (selected) c.muted else Color.Transparent, LocalMotion.current.tweenSpec(200), label = "tabBg")
                val line by animateColorAsState(if (selected) c.ink else Color.Transparent, LocalMotion.current.tweenSpec(200), label = "tabLine")
                Box(
                    Modifier
                        .weight(1f)
                        .heightIn(min = 68.dp)
                        .background(bg)
                        .selectable(selected = selected, role = Role.Tab, onClick = { onSelect(item.route) }),
                ) {
                    Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().height(4.dp).background(line))
                    Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(item.icon, contentDescription = null, tint = c.ink, modifier = Modifier.size(26.dp))
                        Text(item.label.uppercase(), style = MaterialTheme.typography.labelSmall, color = c.ink, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
fun NeoListRow(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
) {
    val c = LocalNeoColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .neoSurface(c.surface, NeoTokens.CardRadius, onClick, Role.Button)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (icon != null) Icon(icon, null, tint = c.ink, modifier = Modifier.size(24.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = c.ink)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = c.ink)
        }
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = c.ink, modifier = Modifier.size(26.dp))
    }
}
