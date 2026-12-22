package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ai.NlpAnalysisResult
import com.example.data.local.ArtifactEntity
import com.example.ui.NlpStudioUiState
import com.example.ui.theme.FiberTerracotta
import com.example.ui.theme.FiberThemeTokens
import com.example.ui.theme.JetBrainsMonoFontFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudioScreen(
    nlpInput: String,
    nlpState: NlpStudioUiState,
    artifacts: List<ArtifactEntity>,
    onBackToChat: () -> Unit,
    onNlpInputChange: (String) -> Unit,
    onRunAnalysis: () -> Unit,
    onDeleteArtifact: (String) -> Unit
) {
    BackHandler(onBack = onBackToChat)

    val colors = FiberThemeTokens.colors
    var segment by remember { mutableIntStateOf(0) } // 0 = NLP Analyzer, 1 = Code Artifacts

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text(
                    text = "NLP Studio",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Real-time language analysis and saved code artifacts.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(14.dp))

                Surface(
                    shape = CircleShape,
                    color = colors.subtleSurface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        StudioSegmentPill(
                            label = "Analyzer",
                            selected = segment == 0,
                            modifier = Modifier.weight(1f),
                            onClick = { segment = 0 }
                        )
                        StudioSegmentPill(
                            label = "Artifacts (${artifacts.size})",
                            selected = segment == 1,
                            modifier = Modifier.weight(1f),
                            onClick = { segment = 1 }
                        )
                    }
                }
            }

            if (segment == 0) {
                item {
                    OutlinedTextField(
                        value = nlpInput,
                        onValueChange = onNlpInputChange,
                        placeholder = { Text("Paste any message, note, or transcript to analyze...") },
                        minLines = 4,
                        maxLines = 8,
                        shape = RoundedCornerShape(18.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = FiberTerracotta,
                            unfocusedBorderColor = colors.border,
                            focusedContainerColor = colors.subtleSurface,
                            unfocusedContainerColor = colors.subtleSurface
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("nlp_input_field")
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        onClick = onRunAnalysis,
                        enabled = nlpInput.isNotBlank() && nlpState !is NlpStudioUiState.Analyzing,
                        shape = CircleShape,
                        color = if (nlpInput.isNotBlank()) colors.obsidian else colors.navActivePill,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("run_nlp_analysis_button")
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (nlpState is NlpStudioUiState.Analyzing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = colors.onObsidian
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Analyzing...",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.onObsidian
                                )
                            } else {
                                Text(
                                    text = "Analyze text",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (nlpInput.isNotBlank()) colors.onObsidian else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                when (nlpState) {
                    is NlpStudioUiState.Error -> item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = nlpState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }

                    is NlpStudioUiState.Success -> item {
                        NlpResultPanel(nlpState.result)
                    }

                    else -> item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = colors.subtleSurface,
                            border = BorderStroke(1.dp, colors.border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Structured insights",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Get live summary, sentiment polarity, tone, language detection, key entities, next actions, and a natural emoji-free rewrite.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            } else {
                if (artifacts.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = colors.subtleSurface,
                            border = BorderStroke(1.dp, colors.border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "No artifacts saved yet",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Code blocks generated during chat are collected here automatically.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(artifacts, key = { it.id }) { artifact ->
                        ArtifactCard(artifact = artifact, onDelete = { onDeleteArtifact(artifact.id) })
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioSegmentPill(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = FiberThemeTokens.colors
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) colors.sheet else colors.subtleSurface,
        modifier = modifier.height(48.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NlpResultPanel(result: NlpAnalysisResult) {
    val colors = FiberThemeTokens.colors
    val clipboard = LocalClipboardManager.current
    var copiedRewrite by remember(result.polishedRewrite) { mutableStateOf(false) }
    val normalizedSentiment = ((result.sentimentScore + 1.0) / 2.0).toFloat().coerceIn(0f, 1f)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = colors.subtleSurface,
            border = BorderStroke(1.dp, colors.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Summary", style = MaterialTheme.typography.labelMedium, color = FiberTerracotta)
                Text(result.summary, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)

                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Sentiment: ${result.sentiment}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = String.format("%+.2f", result.sentimentScore),
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                LinearProgressIndicator(
                    progress = { normalizedSentiment },
                    color = FiberTerracotta,
                    trackColor = colors.border,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape)
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetricChip("Tone: ${result.tone}")
                    MetricChip("Language: ${result.language}")
                    MetricChip("Style: ${result.readingLevel}")
                }
            }
        }

        if (result.keyEntities.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = colors.subtleSurface,
                border = BorderStroke(1.dp, colors.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Key entities", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        result.keyEntities.forEach { MetricChip(it) }
                    }
                }
            }
        }

        if (result.actionItems.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = colors.subtleSurface,
                border = BorderStroke(1.dp, colors.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("Action items", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    result.actionItems.forEach { item ->
                        Text(
                            text = "\u2022 $item",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        if (result.polishedRewrite.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = colors.subtleSurface,
                border = BorderStroke(1.dp, colors.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Polished rewrite",
                            style = MaterialTheme.typography.labelMedium,
                            color = FiberTerracotta
                        )
                        IconButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(result.polishedRewrite))
                                copiedRewrite = true
                            }
                        ) {
                            Icon(
                                imageVector = if (copiedRewrite) Icons.Rounded.Check else Icons.Outlined.ContentCopy,
                                contentDescription = "Copy polished rewrite",
                                tint = if (copiedRewrite) colors.sage else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Text(
                        text = result.polishedRewrite,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(end = 10.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MetricChip(text: String) {
    val colors = FiberThemeTokens.colors
    Surface(
        shape = CircleShape,
        color = colors.sheet,
        border = BorderStroke(1.dp, colors.border)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun ArtifactCard(
    artifact: ArtifactEntity,
    onDelete: () -> Unit
) {
    val colors = FiberThemeTokens.colors
    val clipboard = LocalClipboardManager.current
    var copied by remember(artifact.id) { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = colors.subtleSurface,
        border = BorderStroke(1.dp, colors.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 4.dp, top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = artifact.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = artifact.language.lowercase(),
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = colors.inkMuted
                    )
                }
                Row {
                    IconButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(artifact.code))
                            copied = true
                        }
                    ) {
                        Icon(
                            imageVector = if (copied) Icons.Rounded.Check else Icons.Outlined.ContentCopy,
                            contentDescription = "Copy artifact code",
                            tint = if (copied) colors.sage else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Outlined.Delete,
                            contentDescription = "Delete artifact",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            Text(
                text = artifact.code,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    lineHeight = 18.sp
                ),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, bottom = 14.dp, top = 4.dp)
            )
        }
    }
}
