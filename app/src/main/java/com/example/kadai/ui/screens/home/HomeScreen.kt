package com.example.kadai.ui.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForwardIos
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.kadai.R
import com.example.kadai.domain.model.MediaType
import com.example.kadai.domain.usecase.formatCountdown
import com.example.kadai.ui.components.ChallengeCard
import com.example.kadai.ui.components.GroupAvatar
import com.example.kadai.ui.components.KadaiCard
import com.example.kadai.ui.components.KadaiInlineError
import com.example.kadai.ui.components.UserAvatar
import com.example.kadai.ui.components.KadaiErrorState
import com.example.kadai.ui.components.KadaiLoadingState
import com.example.kadai.ui.components.KadaiSectionHeader
import com.example.kadai.ui.components.entrance
import com.example.kadai.ui.components.pressable
import com.example.kadai.ui.theme.Background
import com.example.kadai.ui.theme.Border
import com.example.kadai.ui.theme.KadaiTheme
import com.example.kadai.ui.theme.PurplePrimary
import com.example.kadai.ui.theme.PurpleSoft
import com.example.kadai.ui.theme.Surface
import com.example.kadai.ui.theme.SurfaceElevated
import com.example.kadai.ui.theme.TextDisabled
import com.example.kadai.ui.theme.TextMuted
import com.example.kadai.ui.theme.TextPrimary
import com.example.kadai.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun HomeRoute(
    onGroupClick: (groupId: String) -> Unit,
    onChallengeClick: (dailyChallengeId: String) -> Unit,
    onGroupsClick: () -> Unit,
    onCreateGroupClick: () -> Unit,
    viewModel: HomeViewModel = viewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    HomeScreen(
        state = state,
        onGroupClick = onGroupClick,
        onChallengeClick = onChallengeClick,
        onGroupsClick = onGroupsClick,
        onCreateGroupClick = onCreateGroupClick,
        onRetry = viewModel::retry
    )
}

@Composable
fun HomeScreen(
    state: HomeUiState,
    onGroupClick: (groupId: String) -> Unit,
    onChallengeClick: (dailyChallengeId: String) -> Unit,
    onGroupsClick: () -> Unit,
    onCreateGroupClick: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hasContent = state.userName.isNotBlank() || state.groups.isNotEmpty() ||
        state.challenge != null || state.activity.isNotEmpty()
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Background)
    ) {
        BackgroundGlow()

        when {
            state.isLoading && !hasContent -> KadaiLoadingState(
                modifier = Modifier.statusBarsPadding(),
                message = stringResource(R.string.home_loading)
            )
            state.error != null && !hasContent -> KadaiErrorState(
                message = state.error,
                onRetry = onRetry,
                modifier = Modifier.statusBarsPadding()
            )
            else -> HomeContent(
                state = state,
                onGroupClick = onGroupClick,
                onChallengeClick = onChallengeClick,
                onGroupsClick = onGroupsClick,
                onCreateGroupClick = onCreateGroupClick,
                loadError = state.error,
                onRetry = onRetry,
                now = System.currentTimeMillis()
            )
        }
    }
}

@Composable
private fun HomeContent(
    state: HomeUiState,
    onGroupClick: (String) -> Unit,
    onChallengeClick: (String) -> Unit,
    onGroupsClick: () -> Unit,
    onCreateGroupClick: () -> Unit,
    loadError: String?,
    onRetry: () -> Unit,
    now: Long
) {
    val ticker by produceState(initialValue = now) {
        while (true) {
            value = System.currentTimeMillis()
            delay(1_000L)
        }
    }
    val challenge = state.challenge

    // Las secciones entran escalonadas una sola vez; al volver a la pestaña ya están en su sitio.
    var appeared by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { appeared = true }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(top = 12.dp, bottom = 120.dp)
    ) {
        if (loadError != null) {
            item(key = "load-error") {
                KadaiInlineError(
                    message = loadError,
                    onRetry = onRetry,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )
            }
        }
        item(key = "greeting") {
            GreetingHeader(
                userName = state.userName,
                photoUrl = state.photoUrl,
                now = now,
                modifier = Modifier
                    .padding(horizontal = 20.dp)
                    .entrance(appeared, order = 0)
            )
            Spacer(modifier = Modifier.height(22.dp))
        }

        item(key = "challenge") {
            Box(modifier = Modifier.entrance(appeared, order = 1)) {
                if (challenge == null) {
                    KadaiCard(modifier = Modifier.padding(horizontal = 20.dp)) {
                        Text(
                            text = stringResource(R.string.home_no_challenge_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.home_no_challenge_message),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextDisabled
                        )
                    }
                } else {
                    val isOpen = challenge.isOpen && challenge.closesAt > ticker
                    ChallengeCard(
                        title = challenge.title,
                        description = challenge.description,
                        timeRemaining = if (isOpen) {
                            formatCountdown(challenge.closesAt - ticker)
                        } else {
                            stringResource(R.string.home_challenge_closed)
                        },
                        participantsText = challenge.participantsText,
                        alreadySubmitted = challenge.alreadySubmitted,
                        isOpen = isOpen,
                        category = challenge.category,
                        participation = challenge.participation,
                        onActionClick = { onChallengeClick(challenge.dailyChallengeId) },
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(30.dp))
        }

        item(key = "groups") {
            Column(modifier = Modifier.entrance(appeared, order = 2)) {
                KadaiSectionHeader(
                    title = stringResource(R.string.home_my_groups),
                    badge = "${state.groups.size}",
                    actionLabel = stringResource(R.string.home_see_all),
                    onActionClick = onGroupsClick,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                Spacer(modifier = Modifier.height(14.dp))
                if (state.groups.isEmpty()) {
                    EmptyGroupsCard(
                        onCreateGroupClick = onCreateGroupClick,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                } else {
                    GroupsCarousel(groups = state.groups, onOpenGroup = onGroupClick)
                }
            }
            Spacer(modifier = Modifier.height(30.dp))
        }

        item(key = "activity_header") {
            KadaiSectionHeader(
                title = stringResource(R.string.home_recent_activity),
                modifier = Modifier
                    .padding(horizontal = 20.dp)
                    .entrance(appeared, order = 3)
            )
            Spacer(modifier = Modifier.height(14.dp))
        }

        if (state.activity.isEmpty()) {
            item(key = "activity_empty") {
                KadaiCard(
                    modifier = Modifier
                        .padding(horizontal = 20.dp)
                        .entrance(appeared, order = 4)
                ) {
                    Text(
                        text = stringResource(R.string.home_no_activity_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.home_no_activity_message),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextDisabled
                    )
                }
            }
        } else {
            itemsIndexed(state.activity, key = { _, item -> item.id }) { index, activity ->
                ActivityRow(
                    item = activity,
                    isFirst = index == 0,
                    isLast = index == state.activity.lastIndex,
                    modifier = Modifier
                        .padding(horizontal = 20.dp)
                        .entrance(appeared, order = 4 + index)
                )
            }
        }
    }
}

@Composable
private fun BackgroundGlow() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(360.dp)
            .background(
                brush = Brush.radialGradient(
                    colors = listOf(PurplePrimary.copy(alpha = 0.18f), Color.Transparent),
                    center = Offset(900f, -80f),
                    radius = 900f
                )
            )
    )
}

private val SpanishLocale: Locale = Locale.forLanguageTag("es-ES")

@Composable
private fun GreetingHeader(userName: String, photoUrl: String?, now: Long, modifier: Modifier = Modifier) {
    val dateText = remember(now / 60_000L) {
        SimpleDateFormat("EEEE, d 'de' MMMM", SpanishLocale)
            .format(Date(now))
            .replaceFirstChar { it.titlecase(SpanishLocale) }
    }
    val hour = remember(now / 60_000L) {
        Calendar.getInstance().apply { timeInMillis = now }.get(Calendar.HOUR_OF_DAY)
    }
    val greeting = stringResource(
        when (hour) {
            in 6..13 -> R.string.home_greeting_morning
            in 14..20 -> R.string.home_greeting_afternoon
            else -> R.string.home_greeting_evening
        }
    )
    val firstName = userName.trim().substringBefore(' ')

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = dateText.uppercase(SpanishLocale),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.2.sp
                ),
                color = TextMuted
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (firstName.isBlank()) {
                    greeting
                } else {
                    stringResource(R.string.home_greeting_with_name, greeting, firstName)
                },
                style = MaterialTheme.typography.displaySmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 28.sp,
                    lineHeight = 32.sp,
                    letterSpacing = (-0.7).sp
                ),
                color = TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (firstName.isNotBlank()) {
            Spacer(modifier = Modifier.width(12.dp))
            UserAvatar(
                name = userName,
                photoUrl = photoUrl,
                size = 46.dp,
                modifier = Modifier.semantics {
                    contentDescription = "Avatar de $firstName"
                }
            )
        }
    }
}

@Composable
private fun InitialAvatar(initial: String, size: Int, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(size.dp)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(PurplePrimary, Color(0xFFC026D3))))
            .border(1.5.dp, Color.White.copy(alpha = 0.18f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initial,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
                fontSize = (size * 0.38f).sp
            ),
            color = Color.White
        )
    }
}

/**
 * Carrusel horizontal: cada grupo enseña directamente su podio, sin pasos intermedios.
 * Todas las tarjetas comparten la altura de la más alta para que la fila se lea ordenada.
 */
@Composable
private fun GroupsCarousel(
    groups: List<HomeGroupItem>,
    onOpenGroup: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Max)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        groups.forEach { group ->
            HomeGroupCard(
                group = group,
                onOpenGroup = { onOpenGroup(group.id) },
                modifier = Modifier
                    .width(264.dp)
                    .fillMaxHeight()
            )
        }
    }
}

@Composable
private fun HomeGroupCard(
    group: HomeGroupItem,
    onOpenGroup: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier = modifier
            .pressable(
                shape = shape,
                onClickLabel = stringResource(R.string.home_open_group),
                onClick = onOpenGroup
            )
            .background(
                Brush.verticalGradient(listOf(SurfaceElevated, Surface))
            )
            .border(1.dp, Border, shape)
            .padding(16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GroupAvatar(
                name = group.name,
                photoUrl = group.photoUrl,
                size = 46.dp,
                cornerRadius = 14.dp
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = group.name,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (group.memberCount == 1) {
                        stringResource(R.string.home_members_one)
                    } else {
                        stringResource(R.string.home_members_many, group.memberCount)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.ArrowForwardIos,
                contentDescription = null,
                tint = TextDisabled,
                modifier = Modifier.size(14.dp)
            )
        }

        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = stringResource(R.string.home_top3_title).uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            ),
            color = PurpleSoft
        )
        Spacer(modifier = Modifier.height(8.dp))

        if (group.topRanking.isEmpty()) {
            Text(
                text = stringResource(R.string.home_no_points),
                style = MaterialTheme.typography.bodySmall,
                color = TextDisabled
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                group.topRanking.forEachIndexed { index, item ->
                    HomeRankingRow(position = index + 1, item = item)
                }
            }
        }
    }
}

@Composable
private fun HomeRankingRow(position: Int, item: HomeRankingItem) {
    val medalColor = when (position) {
        1 -> Color(0xFFFBBF24)
        2 -> Color(0xFFCBD5E1)
        else -> Color(0xFFD97706)
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(medalColor.copy(alpha = 0.16f))
                .border(1.dp, medalColor.copy(alpha = 0.5f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "$position",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = medalColor
            )
        }
        Text(
            text = item.displayName,
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = stringResource(R.string.home_points, item.points),
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = TextPrimary
        )
    }
}

@Composable
private fun EmptyGroupsCard(onCreateGroupClick: () -> Unit, modifier: Modifier = Modifier) {
    KadaiCard(modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(PurplePrimary.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Group,
                    contentDescription = null,
                    tint = PurpleSoft,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.home_no_groups_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary
                )
                Text(
                    text = stringResource(R.string.home_no_groups_message),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextDisabled
                )
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
        Row(
            modifier = Modifier
                .pressable(shape = RoundedCornerShape(12.dp), onClick = onCreateGroupClick)
                .background(PurplePrimary.copy(alpha = 0.14f))
                .padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Add,
                contentDescription = null,
                tint = PurpleSoft,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = stringResource(R.string.home_create_first_group),
                style = MaterialTheme.typography.labelLarge,
                color = PurpleSoft
            )
        }
    }
}

/**
 * Fila de actividad dentro de una lista agrupada: las filas comparten una única superficie con
 * separadores finos, como una lista del sistema, en lugar de una tarjeta suelta por evento.
 */
@Composable
private fun ActivityRow(
    item: HomeActivityItem,
    isFirst: Boolean,
    isLast: Boolean,
    modifier: Modifier = Modifier
) {
    val radius = 20.dp
    val shape = RoundedCornerShape(
        topStart = if (isFirst) radius else 0.dp,
        topEnd = if (isFirst) radius else 0.dp,
        bottomStart = if (isLast) radius else 0.dp,
        bottomEnd = if (isLast) radius else 0.dp
    )
    val isVideo = item.mediaType == MediaType.VIDEO

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            InitialAvatar(initial = item.userInitial, size = 40)

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = TextPrimary)) {
                            append(item.userName)
                        }
                        append(" ")
                        append(stringResource(R.string.home_activity_action))
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = listOf(item.groupName, item.timestamp)
                        .filter { it.isNotBlank() }
                        .joinToString("  ·  "),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextDisabled,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(SurfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isVideo) Icons.Outlined.Videocam else Icons.Outlined.Image,
                    contentDescription = stringResource(
                        if (isVideo) R.string.home_activity_video else R.string.home_activity_photo
                    ),
                    tint = TextMuted,
                    modifier = Modifier.size(17.dp)
                )
            }
        }
        if (!isLast) {
            Box(
                modifier = Modifier
                    .padding(start = 66.dp)
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Border.copy(alpha = 0.6f))
            )
        }
    }
}

@Preview(
    name = "Home conectado",
    showBackground = true,
    backgroundColor = 0xFF0F0F12,
    device = "spec:width=390dp,height=844dp,dpi=460"
)
@Composable
private fun HomeScreenPreview() {
    KadaiTheme {
        HomeScreen(
            state = HomeUiState(
                isLoading = false,
                userName = "Alex García",
                groups = listOf(
                    HomeGroupItem(
                        id = "group_pandilla",
                        name = "Pandilla",
                        photoUrl = "res://group_cover_pandilla",
                        description = "El grupo de siempre",
                        memberCount = 5,
                        topRanking = listOf(
                            HomeRankingItem("user_alex", "Alex García", "A", 440),
                            HomeRankingItem("user_maria", "María R.", "M", 200),
                            HomeRankingItem("user_carlos", "Carlos M.", "C", 180)
                        )
                    ),
                    HomeGroupItem(
                        id = "group_uni",
                        name = "Uni 2024",
                        photoUrl = "res://group_cover_uni",
                        description = "Compañeros de universidad",
                        memberCount = 3,
                        topRanking = listOf(
                            HomeRankingItem("user_carlos", "Carlos M.", "C", 145),
                            HomeRankingItem("user_alex", "Alex García", "A", 90)
                        )
                    ),
                    HomeGroupItem(
                        id = "group_curro",
                        name = "Curro Squad",
                        photoUrl = "res://group_cover_curro",
                        description = "Los del trabajo",
                        memberCount = 2,
                        topRanking = emptyList()
                    )
                ),
                challenge = HomeChallengeItem(
                    dailyChallengeId = "daily_001",
                    title = "Grita en medio de la calle",
                    description = "Sube un vídeo gritando en medio de la calle. Cuanto antes lo hagas, más puntos te llevas.",
                    category = "Atrevido",
                    closesAt = System.currentTimeMillis() + 8 * 3_600_000L,
                    participantsText = "3 de 5 han participado",
                    alreadySubmitted = false,
                    isOpen = true,
                    participation = 0.6f
                ),
                activity = listOf(
                    HomeActivityItem(
                        id = "proof_001",
                        userName = "María R.",
                        userInitial = "M",
                        action = "Subió su prueba diaria",
                        groupName = "Pandilla",
                        timestamp = "hace 14 min",
                        mediaType = MediaType.VIDEO
                    ),
                    HomeActivityItem(
                        id = "proof_003",
                        userName = "Sara L.",
                        userInitial = "S",
                        action = "Subió su prueba diaria",
                        groupName = "Pandilla",
                        timestamp = "hace 2 h",
                        mediaType = MediaType.PHOTO
                    )
                )
            ),
            onGroupClick = {},
            onChallengeClick = {},
            onGroupsClick = {},
            onCreateGroupClick = {},
            onRetry = {}
        )
    }
}
