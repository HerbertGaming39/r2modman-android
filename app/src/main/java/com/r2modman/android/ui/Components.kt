package com.r2modman.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage

private val FieldShape = RoundedCornerShape(4.dp)

/** Bulma `.button`: 38dp tall, 4px 16px padding, 1px border, 3px radius. */
@Composable
fun ModmanButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    danger: Boolean = false,
    enabled: Boolean = true,
    fillWidth: Boolean = false,
) {
    val background = when {
        !enabled -> Color.Transparent
        primary -> MaterialTheme.colorScheme.primary
        danger -> ModmanColors.Danger
        else -> Color.Transparent
    }
    val borderColor = when {
        danger -> ModmanColors.Danger
        primary -> MaterialTheme.colorScheme.primary
        else -> ModmanColors.Border
    }
    val contentColor = when {
        !enabled -> ModmanColors.TextSecondary.copy(alpha = 0.5f)
        primary || danger -> Color.White
        else -> ModmanColors.TextStrong
    }
    Box(
        modifier
            .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier)
            .defaultMinSize(minHeight = 38.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(background)
            .border(1.dp, borderColor, RoundedCornerShape(3.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            color = contentColor,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

enum class TagTone { Light, Info, Warning, Danger, Inactive }

/** Bulma `.tag`: 0.75rem, 2em tall, 4px radius, 0.75em side padding. */
@Composable
fun ModmanTag(text: String, modifier: Modifier = Modifier, tone: TagTone = TagTone.Light) {
    val background = when (tone) {
        TagTone.Info -> Color(0xFF3E8ED0)
        TagTone.Warning -> ModmanColors.Warning
        TagTone.Danger -> ModmanColors.Danger
        TagTone.Inactive -> ModmanColors.InactiveTag
        TagTone.Light -> ModmanColors.TagBackground
    }
    val textColor = when (tone) {
        TagTone.Warning -> ModmanColors.WarningText
        TagTone.Light -> ModmanColors.TagText
        else -> Color.White
    }
    Box(
        modifier
            .clip(RoundedCornerShape(4.dp))
            .background(background)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = textColor, fontSize = 12.sp, lineHeight = 16.sp, maxLines = 1)
    }
}

/** Bulma hero: full-bleed 3rem banner with a 2rem title and 1.25rem subtitle. */
@Composable
fun Hero(title: String, subtitle: String, modifier: Modifier = Modifier, warning: Boolean = false) {
    val background = if (warning) ModmanColors.Warning else ModmanColors.Hero
    val titleColor = if (warning) ModmanColors.WarningText else Color.White
    val subtitleColor = if (warning) ModmanColors.WarningText else ModmanColors.HeroSubtitle
    Box(modifier.fillMaxWidth().background(background)) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 26.dp)) {
            Text(
                title,
                color = titleColor,
                fontSize = 28.sp,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 32.sp,
            )
            Spacer(Modifier.height(4.dp))
            Text(subtitle, color = subtitleColor, fontSize = 18.sp, lineHeight = 24.sp)
        }
    }
}

/** Bulma `.notification`: 4px radius, 1.25rem/1.5rem padding. */
@Composable
fun NotificationBar(
    modifier: Modifier = Modifier,
    warning: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(4.dp))
            .background(if (warning) ModmanColors.Warning.copy(alpha = 0.24f) else ModmanColors.Notification)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

/** Bulma `.menu-label`: uppercase, 0.75em, letter-spaced, muted. */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        modifier = modifier.padding(horizontal = 2.dp, vertical = 6.dp),
        color = ModmanColors.MenuItem,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
fun HorizontalRule(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(ModmanColors.NavHr))
}

/** Bulma `.input`: 2px border, 4px radius, placeholder in muted text. */
@Composable
fun ModmanInput(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    singleLine: Boolean = true,
) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .clip(FieldShape)
            .background(ModmanColors.Background)
            .border(2.dp, ModmanColors.Border, FieldShape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = ModmanColors.TextStrong),
        singleLine = singleLine,
        cursorBrush = SolidColor(ModmanColors.Link),
        decorationBox = { inner ->
            Box {
                if (value.isEmpty() && placeholder.isNotEmpty()) {
                    Text(
                        placeholder,
                        color = ModmanColors.TextSecondary,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                inner()
            }
        },
    )
}

/** r2modman puts the label above the input instead of floating it. */
@Composable
fun LabeledInput(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    singleLine: Boolean = true,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, color = ModmanColors.Text, style = MaterialTheme.typography.bodySmall)
        ModmanInput(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = placeholder,
            singleLine = singleLine,
        )
    }
}

/** Bulma card: 4px radius, soft drop shadow, background colour surface. */
@Composable
fun ModmanCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(4.dp))
            .background(MaterialTheme.colorScheme.background)
            .padding(vertical = 4.dp),
        content = content,
    )
}

/**
 * r2modman's expandable mod card: 48px logo, bold header, chevron on the right,
 * description body and a footer of actions that only appears when expanded.
 */
@Composable
fun ExpandableCard(
    title: @Composable () -> Unit,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    description: (@Composable ColumnScope.() -> Unit)? = null,
    imageUrl: String? = null,
    leading: (@Composable () -> Unit)? = null,
    otherIcons: (@Composable RowScope.() -> Unit)? = null,
    footer: (@Composable RowScope.() -> Unit)? = null,
) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(4.dp))
            .background(MaterialTheme.colorScheme.background),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            leading?.invoke()
            if (imageUrl != null) {
                AsyncImage(
                    model = imageUrl,
                    contentDescription = null,
                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(4.dp)),
                )
            }
            Box(Modifier.weight(1f)) { title() }
            otherIcons?.let { Row(verticalAlignment = Alignment.CenterVertically) { it() } }
            Icon(
                if (expanded) Icons.Filled.KeyboardArrowDown else Icons.Filled.KeyboardArrowRight,
                contentDescription = if (expanded) "Collapse" else "Expand",
                tint = ModmanColors.TextSecondary,
                modifier = Modifier.size(22.dp),
            )
        }

        if (expanded && description != null) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) { description() }
        }

        if (expanded && footer != null) {
            HorizontalRule(Modifier.padding(top = 8.dp))
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) { footer() }
        }
    }
}

/** Letter tile used when a game or mod has no artwork. */
@Composable
fun AvatarTile(letter: String, modifier: Modifier = Modifier, size: Int = 44) {
    Box(
        modifier
            .size(size.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(ModmanColors.BorderSecondary),
        contentAlignment = Alignment.Center,
    ) {
        Text(letter, color = ModmanColors.TextStrong, fontWeight = FontWeight.Bold, fontSize = 18.sp)
    }
}

@Composable
fun EmptyState(icon: ImageVector, title: String, subtitle: String, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(icon, contentDescription = null, tint = ModmanColors.TextSecondary, modifier = Modifier.size(56.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, color = ModmanColors.TextStrong)
        Text(
            subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = ModmanColors.TextSecondary,
            modifier = Modifier.padding(horizontal = 12.dp),
        )
    }
}

@Composable
fun StatusLine(vm: AppViewModel, modifier: Modifier = Modifier) {
    val busyText = vm.busy
    val statusText = vm.status
    if (busyText != null) {
        Row(
            modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            androidx.compose.material3.CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.secondary,
            )
            Text(busyText, style = MaterialTheme.typography.bodySmall, color = ModmanColors.TextSecondary)
        }
    } else if (statusText != null) {
        Row(
            modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                statusText,
                style = MaterialTheme.typography.bodySmall,
                color = ModmanColors.TextSecondary,
                modifier = Modifier.weight(1f),
            )
            Box(
                Modifier
                    .clip(RoundedCornerShape(3.dp))
                    .clickable { vm.clearStatus() }
                    .padding(4.dp),
            ) {
                Icon(Icons.Filled.Close, contentDescription = "Dismiss", tint = ModmanColors.TextSecondary, modifier = Modifier.size(16.dp))
            }
        }
    }
}

/** Small clickable icon used in the activity bar and card headers. */
@Composable
fun IconAction(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = ModmanColors.TextSecondary,
) {
    Box(
        modifier
            .clip(RoundedCornerShape(4.dp))
            .clickable(onClick = onClick)
            .padding(8.dp),
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(20.dp))
    }
}

@Composable
fun VerticalGap(height: Int) {
    Spacer(Modifier.height(height.dp))
}

@Composable
fun HorizontalGap(width: Int) {
    Spacer(Modifier.width(width.dp))
}
