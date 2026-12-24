package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.FiberTerracotta
import com.example.ui.theme.FiberThemeTokens

@Composable
fun FiberTopBar(
    title: String,
    isIncognito: Boolean,
    isSearchOpen: Boolean,
    searchQuery: String,
    showSearchAndIncognito: Boolean,
    isDrawerOpen: Boolean = false,
    onMenuClick: () -> Unit,
    onSearchToggle: (Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onIncognitoToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = FiberThemeTokens.colors

    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        if (isSearchOpen) {
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .shadow(2.dp, CircleShape, ambientColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)),
                shape = CircleShape,
                color = colors.pill,
                border = BorderStroke(1.dp, colors.border)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = "Search conversations",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = onSearchQueryChange,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            cursorBrush = SolidColor(FiberTerracotta),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("search_conversations_input")
                        )
                    }
                    IconButton(
                        onClick = { onSearchToggle(false) },
                        modifier = Modifier.testTag("close_search_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close search",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        } else {
            // Left circular minimal hamburger button (matches screenshot)
            Surface(
                modifier = Modifier
                    .size(48.dp)
                    .shadow(
                        elevation = 3.dp,
                        shape = CircleShape,
                        ambientColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f),
                        spotColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
                    ),
                shape = CircleShape,
                color = colors.pill
            ) {
                IconButton(
                    onClick = onMenuClick,
                    modifier = Modifier.testTag("open_drawer_button")
                ) {
                    MinimalMenuIcon(
                        color = MaterialTheme.colorScheme.onSurface,
                        isOpen = isDrawerOpen
                    )
                }
            }

            // Optional centered title only inside active chats or secondary tabs
            AnimatedVisibility(
                visible = title.isNotBlank() || isIncognito,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isIncognito) {
                        Surface(
                            shape = CircleShape,
                            color = colors.terracottaSoft
                        ) {
                            Text(
                                text = "Private",
                                style = MaterialTheme.typography.labelSmall,
                                color = FiberTerracotta,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    } else {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (showSearchAndIncognito) {
                // Right joined search + ghost incognito pill (exact match to screenshot)
                Surface(
                    modifier = Modifier.shadow(
                        elevation = 3.dp,
                        shape = CircleShape,
                        ambientColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f),
                        spotColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
                    ),
                    shape = CircleShape,
                    color = colors.pill
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { onSearchToggle(true) },
                            modifier = Modifier.testTag("search_chats_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Search,
                                contentDescription = stringResource(R.string.cd_search_chats),
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        val incognitoPillScale by animateFloatAsState(
                            targetValue = if (isIncognito) 1.04f else 1f,
                            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                            label = "incognito_pill_scale"
                        )
                        Surface(
                            shape = RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp),
                            color = if (isIncognito) colors.terracottaSoft else colors.pill,
                            modifier = Modifier.scale(incognitoPillScale)
                        ) {
                            IconButton(
                                onClick = onIncognitoToggle,
                                modifier = Modifier.testTag("toggle_incognito_button")
                            ) {
                                IncognitoGhostIcon(
                                    color = if (isIncognito) FiberTerracotta else MaterialTheme.colorScheme.onSurface,
                                    filled = isIncognito
                                )
                            }
                        }
                    }
                }
            } else {
                Spacer(modifier = Modifier.width(48.dp))
            }
        }
    }
}
