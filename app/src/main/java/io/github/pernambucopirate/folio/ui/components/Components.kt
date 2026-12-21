@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package io.github.pernambucopirate.folio.ui.components

import io.github.pernambucopirate.folio.i18n.tr

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import io.github.pernambucopirate.folio.data.AchIcon
import io.github.pernambucopirate.folio.data.Book
import io.github.pernambucopirate.folio.data.ReadingStatus
import io.github.pernambucopirate.folio.data.label
import io.github.pernambucopirate.folio.ui.theme.Accent
import java.io.File

// ---------------- Capas ----------------

private val coverPalettes = listOf(
    Color(0xFF1F6F6B) to Color(0xFF0E3F3D),
    Color(0xFFA35F16) to Color(0xFF5E3409),
    Color(0xFFA63D57) to Color(0xFF5C1A2C),
    Color(0xFF3B5BA5) to Color(0xFF1C2E5C),
    Color(0xFF6B4FA0) to Color(0xFF35265A),
    Color(0xFF4F7A3A) to Color(0xFF27411B),
    Color(0xFF8C5A3C) to Color(0xFF4A2D1C),
    Color(0xFF2F4858) to Color(0xFF15232C),
)

fun coverModel(url: String?): Any? = when {
    url.isNullOrBlank() -> null
    url.startsWith("/") -> File(url)
    else -> url
}

@Composable
fun BookCover(book: Book, modifier: Modifier = Modifier, corner: Dp = 8.dp) =
    BookCover(book.title, book.author, book.coverUrl, modifier, corner)

@Composable
fun BookCover(title: String, author: String, coverUrl: String?, modifier: Modifier = Modifier, corner: Dp = 8.dp) {
    val shape = RoundedCornerShape(topStart = corner / 2, bottomStart = corner / 2, topEnd = corner, bottomEnd = corner)
    Box(
        modifier
            .aspectRatio(2f / 3f)
            .shadow(3.dp, shape)
            .clip(shape)
    ) {
        GeneratedCover(title, author)
        val model = coverModel(coverUrl)
        if (model != null) {
            AsyncImage(
                model = model,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        // Sombra da lombada
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(0.08f)
                .background(Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 0.30f), Color.Transparent)))
        )
    }
}

@Composable
private fun GeneratedCover(title: String, author: String) {
    val (c1, c2) = coverPalettes[(title.hashCode() and Int.MAX_VALUE) % coverPalettes.size]
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Brush.linearGradient(listOf(c1, c2)))
    ) {
        val w = maxWidth.value
        if (w < 64f) {
            Text(
                title.trim().take(1).uppercase(),
                color = Color.White.copy(alpha = 0.92f),
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                fontSize = (w * 0.5f).sp,
                modifier = Modifier.align(Alignment.Center),
            )
        } else {
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(start = (w * 0.14f).dp, end = (w * 0.08f).dp, top = (w * 0.14f).dp, bottom = (w * 0.10f).dp)
            ) {
                Text(
                    title,
                    color = Color.White,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = (w / 8.5f).coerceIn(9f, 20f).sp,
                    lineHeight = (w / 7.5f).coerceIn(11f, 24f).sp,
                    maxLines = 5,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height((w * 0.06f).dp))
                Box(
                    Modifier
                        .width((w * 0.25f).dp)
                        .height(2.dp)
                        .background(Color.White.copy(alpha = 0.6f))
                )
                Spacer(Modifier.weight(1f))
                if (author.isNotBlank()) {
                    Text(
                        author,
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = (w / 12f).coerceIn(8f, 13f).sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

// ---------------- Progresso ----------------

@Composable
fun PillProgress(
    progress: Float,
    modifier: Modifier = Modifier,
    height: Dp = 8.dp,
    color: Color = MaterialTheme.colorScheme.primary,
    track: Color = MaterialTheme.colorScheme.surfaceVariant,
) {
    val animated by animateFloatAsState(progress.coerceIn(0f, 1f), tween(700, easing = FastOutSlowInEasing), label = "pill")
    Box(
        modifier
            .height(height)
            .clip(CircleShape)
            .background(track)
    ) {
        if (animated > 0f) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(animated)
                    .clip(CircleShape)
                    .background(color)
            )
        }
    }
}

@Composable
fun ProgressRing(
    progress: Float,
    modifier: Modifier = Modifier,
    stroke: Dp = 12.dp,
    color: Color = MaterialTheme.colorScheme.primary,
    track: Color = MaterialTheme.colorScheme.surfaceVariant,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val animated by animateFloatAsState(progress.coerceIn(0f, 1f), tween(900, easing = FastOutSlowInEasing), label = "ring")
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val sw = stroke.toPx()
            val d = size.minDimension - sw
            val topLeft = Offset((size.width - d) / 2f, (size.height - d) / 2f)
            drawArc(track, -90f, 360f, false, topLeft, Size(d, d), style = Stroke(sw))
            if (animated > 0f) {
                drawArc(color, -90f, 360f * animated, false, topLeft, Size(d, d), style = Stroke(sw, cap = StrokeCap.Round))
            }
        }
        content()
    }
}

// ---------------- Peças pequenas ----------------

@Composable
fun StatTile(
    icon: ImageVector,
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.primary,
) {
    Surface(modifier, shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.padding(14.dp)) {
            Box(
                Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(19.dp))
            }
            Spacer(Modifier.height(10.dp))
            Text(value, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
        }
    }
}

@Composable
fun RatingBar(rating: Int, onRate: ((Int) -> Unit)?, modifier: Modifier = Modifier, size: Dp = 30.dp) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        for (i in 1..5) {
            val filled = i <= rating
            val base = Modifier.size(size)
            Icon(
                imageVector = if (filled) Icons.Filled.Star else Icons.Filled.StarBorder,
                contentDescription = tr("{0} estrela(s)", i),
                tint = if (filled) Accent.gold else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                modifier = if (onRate != null) base.clip(CircleShape).clickable { onRate(if (rating == i) 0 else i) } else base,
            )
        }
    }
}

@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        if (action != null && onAction != null) {
            TextButton(onClick = onAction) { Text(action) }
        }
    }
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(88.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(42.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(16.dp))
            Button(onClick = onAction) { Text(actionLabel) }
        }
    }
}

@Composable
fun StatusBadge(status: ReadingStatus, modifier: Modifier = Modifier) {
    val (bg, fg) = statusColors(status)
    Surface(modifier, shape = CircleShape, color = bg, contentColor = fg) {
        Text(
            status.label,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

@Composable
fun statusColors(status: ReadingStatus): Pair<Color, Color> {
    val cs = MaterialTheme.colorScheme
    return when (status) {
        ReadingStatus.READING -> cs.primaryContainer to cs.onPrimaryContainer
        ReadingStatus.WANT_TO_READ -> cs.secondaryContainer to cs.onSecondaryContainer
        ReadingStatus.READ -> cs.tertiaryContainer to cs.onTertiaryContainer
        ReadingStatus.ABANDONED -> cs.surfaceVariant to cs.onSurfaceVariant
    }
}

fun achIcon(icon: AchIcon): ImageVector = when (icon) {
    AchIcon.BOOK -> Icons.Filled.AutoStories
    AchIcon.PAGES -> Icons.Filled.Description
    AchIcon.FIRE -> Icons.Filled.LocalFireDepartment
    AchIcon.BOLT -> Icons.Filled.Bolt
    AchIcon.TARGET -> Icons.Filled.TrackChanges
    AchIcon.TIMER -> Icons.Filled.Timer
    AchIcon.HEAVY -> Icons.Filled.FitnessCenter
    AchIcon.PALETTE -> Icons.Filled.Palette
    AchIcon.PEOPLE -> Icons.Filled.People
    AchIcon.STAR -> Icons.Filled.Star
    AchIcon.EDIT -> Icons.Filled.RateReview
    AchIcon.SHELF -> Icons.Filled.CollectionsBookmark
    AchIcon.REPEAT -> Icons.Filled.Repeat
    AchIcon.SPEED -> Icons.Filled.Speed
    AchIcon.MOON -> Icons.Filled.NightsStay
    AchIcon.SUN -> Icons.Filled.WbSunny
    AchIcon.TROPHY -> Icons.Filled.EmojiEvents
    AchIcon.CALENDAR -> Icons.Filled.Event
    AchIcon.FOCUS -> Icons.Filled.CenterFocusStrong
    AchIcon.LOCK -> Icons.Filled.Lock
    AchIcon.SNOW -> Icons.Filled.AcUnit
    AchIcon.QUOTE -> Icons.Filled.FormatQuote
    AchIcon.HISTORY -> Icons.Filled.History
    AchIcon.HEART -> Icons.Filled.Favorite
    AchIcon.EXPLORE -> Icons.Filled.Explore
    AchIcon.MEDAL -> Icons.Filled.MilitaryTech
    AchIcon.CATEGORY -> Icons.Filled.Category
    AchIcon.FEATHER -> Icons.Filled.HistoryEdu
    AchIcon.MOVIE -> Icons.Filled.Movie
    AchIcon.PLAN -> Icons.Filled.Today
}

/** Medalha circular de uma conquista. */
@Composable
fun AchievementMedal(icon: AchIcon, tier: Int, unlocked: Boolean, modifier: Modifier = Modifier, size: Dp = 64.dp) {
    val color = Accent.tier(tier)
    val bg = if (unlocked) Brush.linearGradient(listOf(color, color.copy(alpha = 0.65f)))
    else Brush.linearGradient(listOf(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.surfaceVariant))
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(bg),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            achIcon(icon),
            contentDescription = null,
            tint = if (unlocked) Color.White else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
            modifier = Modifier.size(size * 0.46f),
        )
        if (!unlocked) {
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .size(size * 0.34f)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Lock, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(size * 0.2f))
            }
        }
    }
}
