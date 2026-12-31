package pt.aguiarvieira.filum.ui.compose

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FormatBold
import androidx.compose.material.icons.rounded.FormatItalic
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.FormatStrikethrough
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Preview
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.dp
import pt.aguiarvieira.filum.ui.markdown.RedditMarkdown

/** Write / Preview switch as a connected button group. */
@Composable
fun WritePreviewSwitch(preview: Boolean, onPreviewChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
        ToggleButton(
            checked = !preview,
            onCheckedChange = { onPreviewChange(false) },
            shapes = ButtonGroupDefaults.connectedLeadingButtonShapes(),
            modifier = Modifier.semantics { role = Role.RadioButton },
        ) {
            Icon(Icons.Rounded.Edit, contentDescription = null)
            Text("  Write")
        }
        ToggleButton(
            checked = preview,
            onCheckedChange = { onPreviewChange(true) },
            shapes = ButtonGroupDefaults.connectedTrailingButtonShapes(),
            modifier = Modifier.semantics { role = Role.RadioButton },
        ) {
            Icon(Icons.Rounded.Preview, contentDescription = null)
            Text("  Preview")
        }
    }
}

/** Markdown text field, or its rendered preview. */
@Composable
fun MarkdownEditor(
    state: TextFieldState,
    preview: Boolean,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    minHeight: androidx.compose.ui.unit.Dp = 200.dp,
) {
    val motion = MaterialTheme.motionScheme
    AnimatedContent(
        targetState = preview,
        label = "editor-preview",
        transitionSpec = { fadeIn(motion.defaultEffectsSpec()) togetherWith fadeOut(motion.fastEffectsSpec()) },
        modifier = modifier,
    ) { showPreview ->
        if (showPreview) {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth().heightIn(min = minHeight),
            ) {
                Box(Modifier.padding(16.dp)) {
                    val text = state.text.toString()
                    if (text.isBlank()) {
                        Text("Nothing to preview", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        RedditMarkdown(text, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        } else {
            OutlinedTextField(
                state = state,
                label = { Text(label) },
                enabled = enabled,
                lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 6),
                textStyle = MaterialTheme.typography.bodyLarge,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth().heightIn(min = minHeight),
            )
        }
    }
}

/** Formatting shortcuts acting on the field's selection. */
@Composable
fun FormattingBar(state: TextFieldState, modifier: Modifier = Modifier, enabled: Boolean = true) {
    fun apply(format: (String, Int, Int) -> Formatted) {
        val selection = state.selection
        val result = format(state.text.toString(), selection.min, selection.max)
        state.edit {
            replace(0, length, result.text)
            this.selection = TextRange(result.selectionStart, result.selectionEnd)
        }
    }
    Row(
        modifier = modifier.horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FormatButton(Icons.Rounded.FormatBold, "Bold", enabled) { apply { t, s, e -> MarkdownFormatting.wrap(t, s, e, "**", placeholder = "bold") } }
        FormatButton(Icons.Rounded.FormatItalic, "Italic", enabled) { apply { t, s, e -> MarkdownFormatting.wrap(t, s, e, "*", placeholder = "italic") } }
        FormatButton(Icons.Rounded.FormatStrikethrough, "Strikethrough", enabled) { apply { t, s, e -> MarkdownFormatting.wrap(t, s, e, "~~") } }
        FormatButton(Icons.Rounded.Link, "Link", enabled) { apply(MarkdownFormatting::link) }
        FormatButton(Icons.Rounded.FormatQuote, "Quote", enabled) { apply { t, s, e -> MarkdownFormatting.linePrefix(t, s, e, "> ") } }
        FormatButton(Icons.AutoMirrored.Rounded.FormatListBulleted, "Bulleted list", enabled) { apply { t, s, e -> MarkdownFormatting.linePrefix(t, s, e, "* ") } }
        FormatButton(Icons.Rounded.Code, "Code", enabled) { apply(MarkdownFormatting::code) }
        FormatButton(Icons.Rounded.VisibilityOff, "Spoiler", enabled) { apply { t, s, e -> MarkdownFormatting.wrap(t, s, e, ">!", "!<", placeholder = "spoiler") } }
    }
}

@Composable
private fun FormatButton(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled) { Icon(icon, contentDescription = label) }
}

internal val EditorPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
