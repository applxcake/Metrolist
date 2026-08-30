package com.metrolist.shared.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.metrolist.shared.ui.utils.LinkSegment
import com.metrolist.shared.ui.utils.toLinkSegments

@Composable
fun ExpandableText(
    text: String = "",
    modifier: Modifier = Modifier,
    collapsedMaxLines: Int = 3,
    initiallyExpanded: Boolean = false,
    showMoreText: String,
    showLessText: String,
    linkColor: Color = MaterialTheme.colorScheme.primary,
    bodyColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    onExpandedChange: ((Boolean) -> Unit)? = null,
) {
    var isExpanded by remember(initiallyExpanded) { mutableStateOf(initiallyExpanded) }
    var hasOverflow by remember { mutableStateOf(false) }
    var textLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }
    val uriHandler = LocalUriHandler.current
    val toggleExpanded: () -> Unit = {
        isExpanded = !isExpanded
        onExpandedChange?.invoke(isExpanded)
    }

    val runs = remember(text) { text.toLinkSegments() }

    val annotatedText: AnnotatedString =
        remember(text, runs, linkColor) {
            if (runs.isEmpty()) {
                AnnotatedString(text)
            } else {
                buildAnnotatedString {
                    runs.forEach { segment ->
                        if (segment.url != null) {
                            pushStringAnnotation(tag = "URL", annotation = segment.url)
                            withStyle(SpanStyle(color = linkColor)) {
                                append(segment.text)
                            }
                            pop()
                        } else {
                            append(segment.text)
                        }
                    }
                }
            }
        }

    Column(
        modifier = modifier.animateContentSize(),
    ) {
        Text(
            text = annotatedText,
            modifier =
                Modifier.pointerInput(annotatedText, hasOverflow) {
                    detectTapGestures { position ->
                        val offset = textLayoutResult?.getOffsetForPosition(position) ?: return@detectTapGestures
                        annotatedText
                            .getStringAnnotations(tag = "URL", start = offset, end = offset)
                            .firstOrNull()
                            ?.let { annotation ->
                                runCatching { uriHandler.openUri(annotation.item) }
                                return@detectTapGestures
                            }
                        if (hasOverflow) {
                            toggleExpanded()
                        }
                    }
                },
            style = MaterialTheme.typography.bodyMedium.copy(color = bodyColor),
            maxLines = if (isExpanded) Int.MAX_VALUE else collapsedMaxLines,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { layoutResult ->
                textLayoutResult = layoutResult
                hasOverflow = layoutResult.hasVisualOverflow || layoutResult.lineCount > collapsedMaxLines
            },
        )

        if (hasOverflow) {
            Text(
                text = if (isExpanded) showLessText else showMoreText,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier =
                    Modifier
                        .padding(top = 4.dp)
                        .clickable(onClick = toggleExpanded),
            )
        }
    }
}
