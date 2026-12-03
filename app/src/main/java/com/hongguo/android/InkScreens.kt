package com.hongguo.android

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hongguo.account.AccountSection
import com.hongguo.account.AccountSessionStatus
import com.hongguo.account.AccountState
import com.hongguo.account.AccountViewModel
import java.util.Locale
import com.hongguo.account.protocol.RankBoard
import com.hongguo.account.protocol.RankEntry

/* ---------------------------------------------------------------------------------------------
 * G · 墨青: 大图卡片流。页面顶部是一条可横滑的 Hero 卡片带（大图 + 底部渐变蒙层 + 浮层标题），
 * 下方各区块沿用同一套「圆角大图 + 蒙层信息」的卡片语言。不做全屏沉浸单页流（那是沉浸暗场），
 * 也不做刻度尺版面（那是集刻度）。色值唯一真相源是 AppTheme.kt 的 InkPalette / InkDarkPalette。
 * ------------------------------------------------------------------------------------------- */

/** Hero 与封面卡片的蒙层底色：浅色主题用墨青深调，深色主题压到纯黑，保证白字始终可读。 */
private fun HongguoPalette.inkOverlay(): Color = if (isDark) Color(0xFF000000) else Color(0xFF0C1D1C)

/** 卡面渐变的常用两段：上透明、下压深，白字叠在上面。 */
private fun HongguoPalette.coverScrim(): Brush = Brush.verticalGradient(
    listOf(Color.Transparent, inkOverlay().copy(alpha = .12f), inkOverlay().copy(alpha = .88f)),
)

@Composable
private fun InkSurface(content: @Composable () -> Unit) {
    val p = LocalHongguoPalette.current
    Box(Modifier.fillMaxSize().background(p.canvas)) { content() }
}

// ---------------------------------------------------------------- 进度

private data class InkProgress(val total: Int, val watched: Int, val next: Int, val remaining: Int)

private fun inkProgressOf(card: DramaCard, state: HongguoUiState): InkProgress {
    val entry = state.history.firstOrNull { it.card.id == card.id }
        ?: state.favorites.firstOrNull { it.card.id == card.id }
    val total = card.episodeCount.coerceAtLeast(0)
    val watched = (entry?.episodeIndex ?: 0).coerceIn(0, total)
    return InkProgress(
        total = total,
        watched = watched,
        next = (watched + 1).coerceIn(1, total.coerceAtLeast(1)),
        remaining = (total - watched).coerceAtLeast(0),
    )
}

private fun inkDuration(episodes: Int): String {
    // 每集约 2 分钟，向上取整到分钟，超过 60 分钟折成小时。
    val minutes = episodes * 2
    return if (minutes >= 60) "约 ${minutes / 60} 小时 ${minutes % 60} 分钟".replace(" 0 分钟", "")
    else "约 $minutes 分钟"
}

// ---------------------------------------------------------------- 基础部件

@Composable
private fun InkTopBar(title: String, trailing: String = "") {
    val p = LocalHongguoPalette.current
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, Modifier.weight(1f), color = p.ink, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        if (trailing.isNotEmpty()) {
            Text(trailing, color = p.muted, fontSize = 12.sp)
        }
    }
}

@Composable
private fun InkSearchEntry(onClick: () -> Unit) {
    val p = LocalHongguoPalette.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 6.dp)
            .clip(RoundedCornerShape(12.dp)).background(p.cream)
            .clickable(onClick = onClick).testTag("ink_search_entry")
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(Icons.Outlined.Search, null, tint = p.muted, modifier = Modifier.size(17.dp))
        Text("搜索短剧、演员", color = p.muted, fontSize = 13.sp)
    }
}

@Composable
private fun InkSectionTitle(title: String, trailing: String = "", onTrailing: (() -> Unit)? = null) {
    val p = LocalHongguoPalette.current
    Row(
        Modifier.fillMaxWidth().padding(top = 26.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, Modifier.weight(1f), color = p.ink, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        if (trailing.isNotEmpty()) {
            Text(
                trailing,
                Modifier
                    .then(if (onTrailing != null) Modifier.clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onTrailing).testTag("ink_section_trailing") else Modifier)
                    .padding(horizontal = if (onTrailing != null) 4.dp else 0.dp, vertical = 2.dp),
                color = if (onTrailing != null) p.accentText else p.muted,
                fontSize = 12.sp,
                fontWeight = if (onTrailing != null) FontWeight.Medium else FontWeight.Normal,
            )
        }
    }
}

@Composable
private fun InkLoadingLine() {
    val p = LocalHongguoPalette.current
    Row(
        Modifier.fillMaxWidth().padding(vertical = 22.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(Modifier.size(16.dp), color = p.accent, strokeWidth = 2.dp)
        Text("加载中", Modifier.padding(start = 10.dp), color = p.muted, fontSize = 13.sp)
    }
}

@Composable
private fun InkErrorLine(message: String, onRetry: () -> Unit) {
    val p = LocalHongguoPalette.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(p.softAccent)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            message,
            Modifier.weight(1f),
            color = p.noticeText,
            fontSize = 13.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            "重试",
            Modifier.clip(RoundedCornerShape(6.dp)).clickable(onClick = onRetry)
                .testTag("ink_retry").padding(horizontal = 8.dp, vertical = 4.dp),
            color = p.accentText,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun InkEmptyLine(title: String, hint: String) {
    val p = LocalHongguoPalette.current
    Column(Modifier.fillMaxWidth().padding(vertical = 30.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, color = p.ink, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        Text(hint, Modifier.padding(top = 6.dp), color = p.muted, fontSize = 12.sp)
    }
}

@Composable
private fun InkPrimaryButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val p = LocalHongguoPalette.current
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent),
    ) {
        Icon(Icons.Outlined.PlayArrow, null, modifier = Modifier.size(19.dp))
        Text(text, Modifier.padding(start = 6.dp), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** 圆角封面，统一裁切比例由调用方给。 */
@Composable
private fun InkPoster(card: DramaCard, modifier: Modifier = Modifier) {
    val p = LocalHongguoPalette.current
    Box(modifier.clip(RoundedCornerShape(14.dp)).background(p.cream)) {
        if (card.cover.isNotBlank()) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current).data(card.cover).crossfade(true).build(),
                contentDescription = card.title,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        }
    }
}

/**
 * 大图卡片：图片铺满，底部渐变蒙层压住标题与副标题。这是墨青的核心视觉单元，
 * Home 的 Hero 带、发现页的榜单大卡、详情页头图都用它。
 */
@Composable
private fun InkHeroCard(
    card: DramaCard,
    modifier: Modifier = Modifier,
    badge: String = "",
    headline: String = "",
    subline: String = "",
    footer: (@Composable () -> Unit)? = null,
    onOpen: () -> Unit,
) {
    val p = LocalHongguoPalette.current
    Box(
        modifier.clip(RoundedCornerShape(18.dp)).background(p.cream)
            .clickable(onClick = onOpen).testTag("ink_hero_${card.id}"),
    ) {
        if (card.cover.isNotBlank()) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current).data(card.cover).crossfade(true).build(),
                contentDescription = card.title,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        }
        Box(Modifier.matchParentSize().background(p.coverScrim()))
        if (badge.isNotEmpty()) {
            Text(
                badge,
                Modifier.align(Alignment.TopStart).padding(12.dp)
                    .clip(RoundedCornerShape(8.dp)).background(p.accent.copy(alpha = .92f))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
                color = p.onAccent,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Column(Modifier.align(Alignment.BottomStart).padding(14.dp)) {
            Text(
                if (headline.isNotEmpty()) headline else card.title,
                color = Color.White,
                fontSize = 19.sp,
                lineHeight = 24.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (subline.isNotEmpty()) {
                Text(
                    subline,
                    Modifier.padding(top = 5.dp),
                    color = Color.White.copy(alpha = .82f),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            footer?.invoke()
        }
    }
}

/** 卡片带里的一张小卡：圆角封面 + 蒙层 + 一行标题，用于「为你推荐」「热度精选」。 */
@Composable
private fun InkCoverTile(
    card: DramaCard,
    modifier: Modifier = Modifier,
    note: String = "",
    onOpen: () -> Unit,
) {
    val p = LocalHongguoPalette.current
    Column(modifier.clickable(onClick = onOpen).testTag("ink_tile_${card.id}")) {
        Box(Modifier.fillMaxWidth().aspectRatio(3f / 4.1f).clip(RoundedCornerShape(14.dp)).background(p.cream)) {
            if (card.cover.isNotBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current).data(card.cover).crossfade(true).build(),
                    contentDescription = card.title,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            }
            Box(Modifier.matchParentSize().background(p.coverScrim()))
            if (note.isNotEmpty()) {
                Text(
                    note,
                    Modifier.align(Alignment.BottomStart).padding(9.dp),
                    color = Color.White.copy(alpha = .9f),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Text(
            card.title,
            Modifier.padding(top = 8.dp),
            color = p.ink,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

// ---------------------------------------------------------------- Home

@Composable
fun InkHome(state: HongguoUiState, model: HongguoViewModel) {
    InkSurface {
        val p = LocalHongguoPalette.current
        val items = state.home.items
        val resume = state.history.firstOrNull()
        val list = rememberLazyListState()
        var pickOffset by rememberSaveable { mutableIntStateOf(0) }

        // Hero 带：继续观看排第一，其后是首页前几部；去重，最多 5 张。
        val heroCards = buildList {
            resume?.card?.let { add(it) }
            for (card in items) {
                if (size >= 5) break
                if (none { existing -> existing.id == card.id }) add(card)
            }
        }.take(5)

        val pool = items.filter { card -> heroCards.none { it.id == card.id } }.distinctBy { it.id }
        val picks = if (pool.size <= 3) pool else List(3) { pool[(pickOffset + it) % pool.size] }

        LoadAheadEffect(
            state.home,
            { list.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1 },
            { list.layoutInfo.totalItemsCount },
            onLoad = model::loadMoreHome,
        )

        LazyColumn(
            Modifier.fillMaxSize().testTag("ink_home"),
            state = list,
            contentPadding = PaddingValues(bottom = 24.dp).plusNavClearance(),
        ) {
            item { InkTopBar("红果", "墨青") }
            item { InkSearchEntry { model.selectTab(AppTab.SEARCH) } }

            item {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(22.dp),
                ) {
                    listOf(
                        HomeFeed.RECOMMEND to "热度",
                        HomeFeed.LATEST to "新剧",
                        HomeFeed.COMIC to "漫剧",
                        HomeFeed.GUESS to "推荐",
                    ).forEach { (feed, label) ->
                        val selected = state.homeFeed == feed
                        Column(
                            Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(6.dp))
                                .clickable { model.selectHomeFeed(feed) }
                                .testTag("ink_feed_${feed.name.lowercase()}"),
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(
                                label,
                                color = if (selected) p.ink else p.muted,
                                fontSize = if (selected) 16.sp else 14.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            )
                            Box(
                                Modifier.padding(top = 5.dp).width(20.dp).height(2.dp)
                                    .background(if (selected) p.accent else Color.Transparent),
                            )
                        }
                    }
                }
            }

            when {
                heroCards.isEmpty() && state.home.loading -> item { InkLoadingLine() }
                heroCards.isEmpty() && state.home.error != null ->
                    item { Box(Modifier.padding(horizontal = 20.dp)) { InkErrorLine(state.home.error!!, model::refreshHome) } }
                heroCards.isEmpty() -> item { InkEmptyLine("还没有可看的剧", "换个频道看看") }
                else -> item {
                    // Hero 带：横向大图卡片，露出下一张的一角暗示可滑。
                    LazyRow(
                        Modifier.fillMaxWidth().padding(top = 10.dp),
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(heroCards, key = { "hero_${it.id}" }) { card ->
                            val progress = inkProgressOf(card, state)
                            val isResume = resume?.card?.id == card.id
                            InkHeroCard(
                                card = card,
                                modifier = Modifier.width(288.dp).aspectRatio(16f / 10f),
                                badge = if (isResume) "继续观看" else if (progress.watched > 0) "看到第 ${progress.watched} 集" else "",
                                subline = buildString {
                                    append("全 ${progress.total} 集")
                                    if (progress.remaining > 0) append(" · 还剩 ${progress.remaining} 集 · ${inkDuration(progress.remaining)}")
                                    else append(" · 已看完")
                                },
                                onOpen = {
                                    if (isResume) model.openLibrary(resume!!) else model.openDrama(card)
                                },
                            )
                        }
                    }
                }
            }

            if (pool.isNotEmpty()) {
                item {
                    Column(Modifier.padding(horizontal = 20.dp)) {
                        InkSectionTitle("为你推荐", "", null)
                        pool.take(6).chunked(2).forEachIndexed { rowIndex, row ->
                            Row(
                                Modifier.fillMaxWidth().padding(bottom = 14.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                row.forEach { card ->
                                    val progress = inkProgressOf(card, state)
                                    InkCoverTile(
                                        card = card,
                                        modifier = Modifier.weight(1f),
                                        note = if (progress.watched > 0) "看到第 ${progress.watched} 集" else "全 ${progress.total} 集",
                                    ) { model.openDrama(card) }
                                }
                                repeat(2 - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            }

            if (picks.isNotEmpty()) {
                item {
                    Column(Modifier.padding(horizontal = 20.dp)) {
                        InkSectionTitle(
                            "热度精选",
                            "换一批",
                            onTrailing = { if (pool.size > 3) pickOffset = (pickOffset + 3) % pool.size },
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            picks.forEach { card ->
                                InkCoverTile(card, Modifier.weight(1f), "全 ${card.episodeCount} 集") {
                                    model.openDrama(card)
                                }
                            }
                            repeat(3 - picks.size) { Spacer(Modifier.weight(1f)) }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }

            if (state.home.loadingMore) item { InkLoadingLine() }
        }
    }
}

// ---------------------------------------------------------------- Discover

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InkDiscover(state: HongguoUiState, model: HongguoViewModel) {
    InkSurface {
        val p = LocalHongguoPalette.current
        val items = state.category.items
        var showFilters by rememberSaveable { mutableStateOf(false) }
        val list = rememberLazyListState()

        LaunchedEffect(Unit) { model.loadRankPreview() }
        LoadAheadEffect(
            state.category,
            { list.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1 },
            { list.layoutInfo.totalItemsCount },
            state.browseDraft == state.browseApplied,
            model::loadMoreBrowse,
        )

        Column(Modifier.fillMaxSize()) {
            InkTopBar("发现", if (items.isEmpty()) "" else "${items.size} 部")
            InkSearchEntry { model.selectTab(AppTab.SEARCH) }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    if (state.browseDraft.genre == "short_play") "全部短剧" else state.browseDraft.genre,
                    Modifier.weight(1f),
                    color = p.muted,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "筛选",
                    Modifier.clip(RoundedCornerShape(9.dp)).background(p.cream)
                        .clickable { showFilters = true }.testTag("ink_filters")
                        .padding(horizontal = 13.dp, vertical = 8.dp),
                    color = p.ink,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                )
            }

            LazyColumn(
                Modifier.fillMaxSize().testTag("ink_discover"),
                state = list,
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 24.dp).plusNavClearance(),
            ) {
                item {
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        RankBoard.entries.forEach { board ->
                            val selected = board == state.rankBoard
                            Text(
                                board.label,
                                Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(6.dp))
                                    .clickable { model.selectRankBoard(board) }
                                    .testTag("ink_rank_board_${board.route}"),
                                color = if (selected) p.ink else p.muted,
                                fontSize = 14.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            )
                        }
                    }
                }

                item { InkSectionTitle("排行榜", "查看全部", model::openRank) }
                when {
                    state.rankError != null && state.rankEntries.isEmpty() ->
                        item { InkErrorLine(state.rankError!!, model::retryRankPreview) }
                    state.rankLoading && state.rankEntries.isEmpty() -> item { InkLoadingLine() }
                    state.rankEntries.isEmpty() -> item { InkEmptyLine("榜单暂时为空", "稍后重试，或打开完整榜单查看") }
                    else -> item {
                        // 榜单大卡：横滑，名次压在蒙层左上角。
                        LazyRow(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(state.rankEntries.take(8), key = { "rank_${it.series.id}" }) { entry ->
                                InkHeroCard(
                                    card = entry.toCard(),
                                    modifier = Modifier.width(220.dp).aspectRatio(3f / 4f),
                                    badge = "#${entry.rank}",
                                    subline = if (entry.heat.isNotBlank()) "热度 ${entry.heat}" else "全 ${entry.episodeCount} 集",
                                    onOpen = { model.openDrama(entry.toCard()) },
                                )
                            }
                        }
                    }
                }

                if (state.rankEntries.isNotEmpty()) {
                    item {
                        Text(
                            "完整榜单",
                            Modifier.fillMaxWidth().padding(top = 12.dp)
                                .clip(RoundedCornerShape(12.dp)).background(p.cream)
                                .clickable { model.openRank() }.testTag("ink_rank_more")
                                .padding(vertical = 12.dp),
                            color = p.accentText,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                        )
                    }
                }

                item { InkSectionTitle("全部剧集", "", null) }
                when {
                    items.isEmpty() && state.category.loading -> item { InkLoadingLine() }
                    items.isEmpty() && state.category.error != null ->
                        item { InkErrorLine(state.category.error!!, model::loadMoreBrowse) }
                    items.isEmpty() -> item { InkEmptyLine("这个条件下没有剧", "换个类型或清掉筛选试试") }
                    else -> itemsIndexed(items.chunked(2), key = { _, row -> row.first().id }) { _, row ->
                        Row(
                            Modifier.fillMaxWidth().padding(bottom = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            row.forEach { card ->
                                val progress = inkProgressOf(card, state)
                                InkCoverTile(
                                    card = card,
                                    modifier = Modifier.weight(1f),
                                    note = if (progress.watched > 0) "看到第 ${progress.watched} 集" else "全 ${progress.total} 集",
                                ) { model.openDrama(card) }
                            }
                            repeat(2 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
                if (state.category.loadingMore) item { InkLoadingLine() }
            }
        }

        if (showFilters) ModalBottomSheet(onDismissRequest = { model.discardBrowseDraft(); showFilters = false }) {
            FilterSheetContent(state, model) { showFilters = false }
        }
    }
}

// ---------------------------------------------------------------- Detail

@Composable
fun InkDetail(state: HongguoUiState, model: HongguoViewModel, accountModel: AccountViewModel) {
    InkSurface {
        val p = LocalHongguoPalette.current
        val card = state.selectedCard ?: return@InkSurface
        val detail = state.detail
        val progress = inkProgressOf(card, state)
        val episodes = detail?.episodes.orEmpty()
        val favorite = state.favorites.any { it.card.id == card.id }

        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(start = 6.dp, end = 10.dp, top = 4.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = model::closeDetail, modifier = Modifier.testTag("ink_detail_back")) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, "返回", tint = p.ink)
                }
                Text(
                    card.title,
                    Modifier.weight(1f),
                    color = p.muted,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(9.dp))
                        .clickable { model.toggleFavorite(card) }
                        .testTag("ink_favorite_toggle")
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        if (favorite) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                        if (favorite) "取消追更" else "加入追更",
                        tint = if (favorite) p.accent else p.muted,
                        modifier = Modifier.size(19.dp),
                    )
                    Text(
                        if (favorite) "已追更" else "追更",
                        color = if (favorite) p.accentText else p.ink,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }

            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 28.dp).plusNavClearance(),
            ) {
                // 头图：整宽大卡，标题压在蒙层上，这是墨青在详情页的主视觉。
                item {
                    InkHeroCard(
                        card = card,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 6.dp)
                            .aspectRatio(16f / 11f),
                        badge = if (progress.watched > 0) "看到第 ${progress.watched} 集" else "",
                        subline = buildString {
                            append("全 ${progress.total} 集")
                            if (episodes.isNotEmpty()) append(" · 已更新 ${episodes.size} 集")
                            if (progress.remaining > 0) append(" · 还剩 ${inkDuration(progress.remaining)}")
                        },
                        footer = {
                            if (progress.watched > 0) {
                                Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        Modifier.weight(1f).height(3.dp).clip(CircleShape)
                                            .background(Color.White.copy(alpha = .28f)),
                                    ) {
                                        Box(
                                            Modifier.fillMaxWidth(
                                                (progress.watched.toFloat() / progress.total.coerceAtLeast(1))
                                                    .coerceIn(0f, 1f),
                                            ).fillMaxHeight().background(p.accent),
                                        )
                                    }
                                    Text(
                                        "${progress.watched}/${progress.total}",
                                        Modifier.padding(start = 8.dp),
                                        color = Color.White.copy(alpha = .9f),
                                        fontSize = 11.sp,
                                    )
                                }
                            }
                        },
                        onOpen = {
                            model.playEpisode((progress.next - 1).coerceAtLeast(0))
                        },
                    )
                }

                item {
                    Column(Modifier.padding(horizontal = 20.dp)) {
                        InkSectionTitle("选集", if (episodes.isNotEmpty()) "已更新 ${episodes.size} 集" else "")
                    }
                }

                item {
                    Column(Modifier.padding(horizontal = 20.dp)) {
                        when {
                            state.loadingDetail && episodes.isEmpty() -> InkLoadingLine()
                            state.detailError != null && episodes.isEmpty() ->
                                InkErrorLine(state.detailError!!, onRetry = { model.retryDetails() })
                            episodes.isEmpty() -> InkEmptyLine("暂无可用集数", "稍后再试")
                            else -> {
                                val perRow = 5
                                episodes.chunked(perRow).forEachIndexed { rowIndex, row ->
                                    Row(
                                        Modifier.fillMaxWidth().padding(bottom = 8.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        row.forEachIndexed { colIndex, episode ->
                                            val index = rowIndex * perRow + colIndex
                                            val current = index + 1 == progress.watched
                                            val seen = index + 1 < progress.watched
                                            Box(
                                                Modifier.weight(1f).heightIn(min = 46.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(if (current) p.accent else p.cream)
                                                    .border(
                                                        1.dp,
                                                        if (current) p.accent else p.line,
                                                        RoundedCornerShape(10.dp),
                                                    )
                                                    .clickable { model.playEpisode(index) }
                                                    .testTag("ink_episode_${index + 1}"),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    "${index + 1}",
                                                    color = when {
                                                        current -> p.onAccent
                                                        seen -> p.muted
                                                        else -> p.ink
                                                    },
                                                    fontSize = 12.5.sp,
                                                    fontWeight = if (current) FontWeight.SemiBold else FontWeight.Medium,
                                                )
                                            }
                                        }
                                        repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
                                    }
                                }
                            }
                        }
                    }
                }

                if (card.summary.isNotBlank()) {
                    item {
                        Column(Modifier.padding(horizontal = 20.dp)) {
                            InkSectionTitle("简介", "", null)
                            Text(card.summary, color = p.muted, fontSize = 14.sp, lineHeight = 22.sp)
                        }
                    }
                }

                item {
                    Column(Modifier.padding(horizontal = 20.dp).padding(top = 18.dp)) {
                        FavoritePair(
                            card = card,
                            localFavorite = favorite,
                            onToggleLocal = { model.toggleFavorite(card) },
                            model = accountModel,
                            onSignIn = { model.selectTab(AppTab.ACCOUNT) },
                        )
                    }
                }

                if (detail != null) {
                    item {
                        Column(Modifier.padding(horizontal = 20.dp).padding(top = 6.dp)) {
                            RelatedWorksSection(state, model, accountModel, horizontalPadding = 0)
                        }
                    }
                }
            }

            if (episodes.isNotEmpty()) {
                InkPrimaryButton(
                    buildString {
                        if (progress.watched > 0) append("播放第 ${progress.next} 集") else append("从第 1 集开始")
                    },
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp).navigationBarsPadding(),
                ) { model.playEpisode((progress.next - 1).coerceAtLeast(0)) }
            }
        }
    }
}

// ---------------------------------------------------------------- Library

@Composable
fun InkLibrary(state: HongguoUiState, model: HongguoViewModel, accountModel: AccountViewModel) {
    InkSurface {
        val p = LocalHongguoPalette.current
        val history = state.tab == AppTab.HISTORY
        val entries = if (history) state.history else state.favorites
        val totalEpisodes = entries.sumOf { it.card.episodeCount }
        val watchedEpisodes = entries.sumOf { it.episodeIndex.coerceIn(0, it.card.episodeCount.coerceAtLeast(0)) }
        val remaining = (totalEpisodes - watchedEpisodes).coerceAtLeast(0)
        var editing by rememberSaveable(state.tab, state.libraryCloud) { mutableStateOf(false) }

        LaunchedEffect(entries.isEmpty()) { if (entries.isEmpty()) editing = false }
        LaunchedEffect(state.openReservations) {
            if (state.openReservations) {
                accountModel.selectSection(com.hongguo.account.AccountSection.RESERVATIONS)
                accountModel.refresh()
                model.consumeReservationsIntent()
            }
        }

        if (state.libraryCloud) {
            Column(Modifier.fillMaxSize()) {
                InkTopBar("云片单", "红果账号")
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(22.dp),
                ) {
                    listOf(
                        Triple("追更", false, "ink_favorites"),
                        Triple("历史", true, "ink_history"),
                        Triple("云片单", null, "ink_cloud"),
                    ).forEach { (label, tabHistory, tag) ->
                        Text(
                            label,
                            Modifier.heightIn(min = 44.dp).clickable {
                                if (tabHistory != null) {
                                    model.selectLibrarySource(false)
                                    model.selectTab(if (tabHistory) AppTab.HISTORY else AppTab.FAVORITES)
                                }
                            }.testTag(tag),
                            color = if (tabHistory == null) p.accentText else p.muted,
                            fontSize = 15.sp,
                            fontWeight = if (tabHistory == null) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    }
                }
                Box(Modifier.fillMaxSize().weight(1f)) {
                    InkCloudLibrary(accountModel, model::openLibrary) { model.selectTab(AppTab.ACCOUNT) }
                }
            }
            return@InkSurface
        }

        LazyColumn(
            Modifier.fillMaxSize().testTag("ink_library"),
            contentPadding = PaddingValues(bottom = 24.dp).plusNavClearance(),
        ) {
            item { InkTopBar(if (history) "历史" else "追更", "${entries.size} 部") }
            item {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(22.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    listOf(
                        Triple("追更", false, "ink_favorites"),
                        Triple("历史", true, "ink_history"),
                        Triple("云片单", null, "ink_cloud"),
                    ).forEach { (label, tabHistory, tag) ->
                        val active = when (tabHistory) {
                            null -> state.libraryCloud
                            else -> !state.libraryCloud && history == tabHistory
                        }
                        Column(
                            Modifier.clickable {
                                when (tabHistory) {
                                    null -> model.selectLibrarySource(true)
                                    else -> {
                                        model.selectLibrarySource(false)
                                        model.selectTab(if (tabHistory) AppTab.HISTORY else AppTab.FAVORITES)
                                    }
                                }
                            }.testTag(tag),
                        ) {
                            Text(
                                label,
                                color = if (active) p.ink else p.muted,
                                fontSize = 15.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                            )
                            Box(
                                Modifier.padding(top = 5.dp).width(32.dp).height(2.dp)
                                    .background(if (active) p.accent else Color.Transparent),
                            )
                        }
                    }
                    if (entries.isNotEmpty()) {
                        Spacer(Modifier.weight(1f))
                        Text(
                            if (editing) "完成" else "整理",
                            Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(8.dp))
                                .clickable { editing = !editing }.testTag("ink_library_edit")
                                .padding(horizontal = 10.dp),
                            color = p.accentText,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }

            item {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 14.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        if (entries.isEmpty()) "还没有记录" else "共 ${entries.size} 部 · $totalEpisodes 集",
                        Modifier.weight(1f),
                        color = p.ink,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    if (entries.isNotEmpty()) {
                        Text(
                            "已看 $watchedEpisodes 集 · 剩 $remaining 集",
                            color = p.muted,
                            fontSize = 12.sp,
                        )
                    }
                }
            }

            if (entries.isEmpty()) {
                item {
                    InkEmptyLine(
                        if (history) "还没有播放记录" else "还没有追更的剧",
                        if (history) "看过的剧会自动出现在这里" else "在首页点开一部剧，收藏后会出现在这里",
                    )
                }
            } else {
                itemsIndexed(entries, key = { _, entry -> entry.card.id }) { _, entry ->
                    Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(p.card)
                                .clickable { model.openLibrary(entry) }
                                .testTag("ink_library_row_${entry.card.id}")
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            InkPoster(entry.card, Modifier.width(64.dp).height(88.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    entry.card.title,
                                    color = p.ink,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    buildString {
                                        append("全 ${entry.card.episodeCount} 集")
                                        if (entry.episodeIndex > 0) append(" · 看到第 ${entry.episodeIndex} 集")
                                    },
                                    Modifier.padding(top = 4.dp),
                                    color = p.muted,
                                    fontSize = 12.sp,
                                )
                                if (entry.episodeIndex > 0 && entry.card.episodeCount > 0) {
                                    Box(
                                        Modifier.padding(top = 8.dp).fillMaxWidth().height(3.dp)
                                            .clip(CircleShape).background(p.line),
                                    ) {
                                        Box(
                                            Modifier.fillMaxWidth(
                                                (entry.episodeIndex.toFloat() / entry.card.episodeCount)
                                                    .coerceIn(0f, 1f),
                                            ).fillMaxHeight().background(p.accent),
                                        )
                                    }
                                }
                            }
                            if (editing) {
                                RemoveBadge(
                                    if (history) "删除${entry.card.title}的记录" else "取消收藏${entry.card.title}",
                                    Modifier,
                                ) {
                                    if (history) model.removeHistory(entry.card.id) else model.toggleFavorite(entry.card)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Mine

@Composable
fun InkMine(
    state: HongguoUiState,
    model: HongguoViewModel,
    updateState: UpdateUiState,
    updateModel: UpdateViewModel,
    accountName: String? = null,
    accountStatus: String = "登录后查看手机片单",
    accountAvatar: String? = null,
    onAccount: () -> Unit = { model.selectTab(AppTab.ACCOUNT) },
    openSettings: () -> Unit = { model.selectTab(AppTab.SETTINGS) },
) {
    InkSurface {
        val p = LocalHongguoPalette.current
        LazyColumn(
            Modifier.fillMaxSize().testTag("ink_mine"),
            contentPadding = PaddingValues(bottom = 24.dp).plusNavClearance(),
        ) {
            item { InkTopBar("我的", "") }
            item {
                // 账号卡：墨青渐变 + 细描边，是「我的」页的主视觉。
                Box(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 8.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Brush.linearGradient(listOf(p.accountCardStart, p.accountCardEnd)))
                        .border(1.dp, p.accountCardBorder, RoundedCornerShape(20.dp))
                        .clickable(onClick = onAccount)
                        .testTag("ink_account_card")
                        .padding(16.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(54.dp).clip(CircleShape).background(p.softAccent),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (accountAvatar.isNullOrBlank()) {
                                Icon(
                                    Icons.Outlined.PersonOutline,
                                    accountName ?: "本机用户",
                                    tint = p.accentText,
                                    modifier = Modifier.size(28.dp),
                                )
                            } else {
                                AsyncImage(
                                    model = ImageRequest.Builder(LocalContext.current).data(accountAvatar)
                                        .crossfade(true).build(),
                                    contentDescription = accountName,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop,
                                )
                            }
                        }
                        Column(Modifier.padding(start = 14.dp).weight(1f)) {
                            Text(
                                accountName ?: "本机用户",
                                color = p.ink,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(accountStatus, Modifier.padding(top = 4.dp), color = p.muted, fontSize = 12.sp)
                        }
                        Icon(Icons.Outlined.ChevronRight, "账号", tint = p.muted, modifier = Modifier.size(18.dp))
                    }
                }
            }
            item {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp)
                        .clip(RoundedCornerShape(16.dp)).background(p.card).padding(vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    InkMineStat("${state.favorites.size}", "追更") { model.selectTab(AppTab.FAVORITES) }
                    Box(Modifier.width(1.dp).height(28.dp).background(p.line))
                    InkMineStat("${state.history.size}", "历史") { model.selectTab(AppTab.PLAY_HISTORY) }
                }
            }
            item {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    InkMenuRow(Icons.Outlined.BookmarkBorder, "我的追更", "收藏的剧与进度", "ink_my_favorites") {
                        model.selectTab(AppTab.FAVORITES)
                    }
                    InkMenuRow(Icons.Outlined.History, "播放历史", "本机的观看记录", "ink_my_history") {
                        model.selectTab(AppTab.PLAY_HISTORY)
                    }
                    InkMenuRow(Icons.Outlined.BookmarkBorder, "我的预约", "红果账号的预约列表", "ink_my_reservations") {
                        model.showReservations()
                    }
                    InkMenuRow(Icons.Outlined.Settings, "设置", "主题与播放偏好", "ink_my_settings", openSettings)
                }
            }
        }
    }
}

@Composable
private fun InkMineStat(value: String, label: String, onClick: () -> Unit) {
    val p = LocalHongguoPalette.current
    Column(
        Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, color = p.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Text(label, Modifier.padding(top = 3.dp), color = p.muted, fontSize = 12.sp)
    }
}

@Composable
private fun InkMenuRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    tag: String,
    onClick: () -> Unit,
) {
    val p = LocalHongguoPalette.current
    Row(
        Modifier.fillMaxWidth().padding(vertical = 3.dp)
            .clip(RoundedCornerShape(14.dp)).background(p.card)
            .clickable(onClick = onClick).testTag(tag)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, null, tint = p.accentText, modifier = Modifier.size(20.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = p.ink, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, Modifier.padding(top = 2.dp), color = p.muted, fontSize = 11.5.sp)
        }
        Icon(Icons.Outlined.ChevronRight, null, tint = p.muted, modifier = Modifier.size(17.dp))
    }
}

// ---------------------------------------------------------------- Cloud library (墨青)

private fun inkPosition(positionMs: Long): String {
    val seconds = positionMs.coerceAtLeast(0) / 1000
    return String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60)
}

/**
 * 墨青云片单：全宽大图单列。每张卡是 16:9 封面 + 渐变蒙层 + 浮层标题，
 * 历史条目在卡底带一条进度，预约条目用角标区分已上线/待上线。
 */
@Composable
internal fun InkCloudLibrary(
    accountModel: AccountViewModel,
    onOpenLibrary: (LibraryEntry) -> Unit,
    onSignIn: () -> Unit,
) {
    val p = LocalHongguoPalette.current
    val state by accountModel.state.collectAsStateWithLifecycle()
    val owner = accountModel.ownerKey
    LaunchedEffect(owner, state.sessionStatus) {
        if (owner != null && state.sessionStatus == AccountSessionStatus.LOGGED_IN && !state.busy) accountModel.refresh()
    }
    var removeTarget by remember(owner, state.sessionStatus) { mutableStateOf<LibraryEntry?>(null) }

    val entries = when (state.selectedSection) {
        AccountSection.HISTORY -> state.history
        AccountSection.FAVORITES -> state.favorites
        AccountSection.LIKES -> state.likes
        AccountSection.RESERVATIONS -> state.reservations
    }
    val error = when (state.selectedSection) {
        AccountSection.HISTORY -> state.historyError
        AccountSection.FAVORITES -> state.favoritesError
        AccountSection.LIKES -> state.likesError
        AccountSection.RESERVATIONS -> state.reservationsError
    }

    LazyColumn(
        Modifier.fillMaxSize().testTag("ink_cloud_library"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 12.dp).plusNavClearance(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        state.message?.let { message ->
            item { AccountNotice(message, "知道了", accountModel::consumeMessage, tag = "ink_cloud_message") }
        }

        if (state.sessionStatus != AccountSessionStatus.LOGGED_IN || state.profile == null) {
            item { InkCloudGate(state, onSignIn) }
        } else {
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            state.profile?.nickname?.ifBlank { "红果账号" }.orEmpty(),
                            color = p.ink,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        accountStatsLine(state)?.let {
                            Text(
                                it,
                                Modifier.padding(top = 2.dp),
                                color = p.muted,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Text(
                        if (state.busy) "同步中" else "刷新",
                        Modifier.clip(RoundedCornerShape(9.dp)).background(p.cream)
                            .clickable(enabled = !state.busy) { accountModel.refresh() }
                            .testTag("ink_cloud_refresh")
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        color = if (state.busy) p.muted else p.accentText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }

            item {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    listOf(
                        Triple(AccountSection.HISTORY, "历史", state.history.size),
                        Triple(AccountSection.FAVORITES, "收藏", state.favorites.size),
                        Triple(AccountSection.LIKES, "点赞", state.likes.size),
                        Triple(AccountSection.RESERVATIONS, "预约", state.reservations.size),
                    ).forEach { (section, label, count) ->
                        val active = state.selectedSection == section
                        Column(
                            Modifier.clip(RoundedCornerShape(6.dp))
                                .clickable { accountModel.selectSection(section) }
                                .testTag("ink_cloud_section_${section.name.lowercase(Locale.ROOT)}"),
                        ) {
                            Text(
                                if (count > 0) "$label $count" else label,
                                color = if (active) p.ink else p.muted,
                                fontSize = 14.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                            )
                            Box(
                                Modifier.padding(top = 5.dp).width(24.dp).height(2.dp)
                                    .background(if (active) p.accent else Color.Transparent),
                            )
                        }
                    }
                }
            }

            error?.let { message ->
                item { InkErrorLine(message, accountModel::refresh) }
            }

            if (entries.isEmpty() && error == null) {
                item {
                    InkEmptyLine(
                        if (state.busy) "正在读取账号片单…" else when (state.selectedSection) {
                            AccountSection.HISTORY -> "暂时没有读取到观看记录"
                            AccountSection.FAVORITES -> "暂时没有读取到收藏作品"
                            AccountSection.LIKES -> "暂时没有读取到点赞作品"
                            AccountSection.RESERVATIONS -> "暂时没有读取到预约作品"
                        },
                        "下拉刷新，或在账号管理里重新连接",
                    )
                }
            }

            items(entries, key = { state.selectedSection.name + ":" + it.card.id }) { entry ->
                val section = state.selectedSection
                val online = entry.card.id in state.reservationOnlineIds
                val canOpen = section != AccountSection.RESERVATIONS || online
                val releaseText = state.reservationReleaseTexts[entry.card.id].orEmpty()
                val progress = if (section == AccountSection.HISTORY && entry.card.episodeCount > 0) {
                    (entry.episodeIndex.toFloat() / entry.card.episodeCount).coerceIn(0f, 1f)
                } else null
                InkCloudCard(
                    entry = entry,
                    section = section,
                    canOpen = canOpen,
                    badge = when (section) {
                        AccountSection.HISTORY -> if (entry.episodeIndex > 0) "第 ${entry.episodeIndex} 集" else ""
                        AccountSection.RESERVATIONS -> if (online) "已上线" else "待上线"
                        AccountSection.FAVORITES -> if (entry.card.id in state.favoriteUncertainIds) "待核对" else ""
                        AccountSection.LIKES -> ""
                    },
                    subline = when (section) {
                        AccountSection.HISTORY ->
                            "看到 ${inkPosition(entry.positionMs)} · 共 ${entry.card.episodeCount} 集"
                        AccountSection.FAVORITES, AccountSection.LIKES ->
                            if (entry.card.episodeCount > 0) "全 ${entry.card.episodeCount} 集" else "查看剧集"
                        AccountSection.RESERVATIONS ->
                            if (online) "已上线，可直接播放"
                            else releaseLabel(releaseText, entry.updatedAt).ifEmpty { "上线时间暂未公布" }
                    },
                    progress = progress,
                    busy = entry.card.id in state.favoriteBusyIds,
                    uncertain = entry.card.id in state.favoriteUncertainIds,
                    onOpen = { onOpenLibrary(entry) },
                    onRemove = { removeTarget = entry },
                    onResolve = { accountModel.resolveFavorite(entry.card.id) },
                )
            }

            item {
                Text(
                    "历史每次读取最近 50 条；预约按上线状态各读取 20 条。收藏与历史各缓存最多 200 部，与本机片单分别保存。",
                    color = p.muted,
                    fontSize = 11.sp,
                    lineHeight = 18.sp,
                    modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
                )
            }
        }
    }

    AccountConfirmationDialogs(false, {}, {}, removeTarget, { removeTarget = null }, { entry ->
        removeTarget = null
        accountModel.setFavorite(entry.card, false, owner)
    })
}

/** 未连接账号时的大卡：沿用账号卡的渐变与描边，不额外画一套空态。 */
@Composable
private fun InkCloudGate(state: AccountState, onSignIn: () -> Unit) {
    val p = LocalHongguoPalette.current
    val title = when (state.sessionStatus) {
        AccountSessionStatus.WEBSITE_ONLY -> "官网已登录，云片单待连接"
        AccountSessionStatus.NEEDS_VERIFICATION -> "账号需要重新验证"
        AccountSessionStatus.RESTORING -> "正在确认已保存账号"
        else -> "连接红果账号，查看云片单"
    }
    val body = when (state.sessionStatus) {
        AccountSessionStatus.WEBSITE_ONLY -> "官网登录已安全保存在本机，连接账号后可查看收藏、历史与预约。"
        AccountSessionStatus.NEEDS_VERIFICATION -> "已保留账号和上次读取的片单，验证完成后可继续使用。"
        AccountSessionStatus.RESTORING -> "确认完成后，会显示账号收藏、观看历史与预约。"
        else -> "本机记录单独保留，登录不会上传本机旧记录。"
    }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
            .background(Brush.linearGradient(listOf(p.accountCardStart, p.accountCardEnd)))
            .border(1.dp, p.accountCardBorder, RoundedCornerShape(20.dp))
            .padding(22.dp).testTag("ink_cloud_gate"),
    ) {
        Text(title, color = p.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Text(body, Modifier.padding(top = 8.dp), color = p.muted, fontSize = 13.sp, lineHeight = 20.sp)
        when {
            state.sessionStatus == AccountSessionStatus.RESTORING ->
                CircularProgressIndicator(
                    Modifier.padding(top = 16.dp).size(20.dp),
                    color = p.accent,
                    strokeWidth = 2.dp,
                )
            else -> InkPrimaryButton(
                if (state.sessionStatus == AccountSessionStatus.SIGNED_OUT) "登录红果账号" else "打开账号管理",
                Modifier.padding(top = 16.dp),
            ) { onSignIn() }
        }
    }
}

/** 全宽单列的大图卡：16:9 封面 + 蒙层 + 浮层标题；收藏区在卡下带一行操作。 */
@Composable
private fun InkCloudCard(
    entry: LibraryEntry,
    section: AccountSection,
    canOpen: Boolean,
    badge: String,
    subline: String,
    progress: Float?,
    busy: Boolean,
    uncertain: Boolean,
    onOpen: () -> Unit,
    onRemove: () -> Unit,
    onResolve: () -> Unit,
) {
    val p = LocalHongguoPalette.current
    Column(Modifier.fillMaxWidth()) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(18.dp))
                .background(p.cream)
                .clickable(enabled = canOpen, onClick = onOpen)
                .testTag("ink_cloud_card_${entry.card.id}"),
        ) {
            if (entry.card.cover.isNotBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current).data(entry.card.cover).crossfade(true).build(),
                    contentDescription = entry.card.title,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            }
            Box(Modifier.matchParentSize().background(p.coverScrim()))
            if (badge.isNotEmpty()) {
                Text(
                    badge,
                    Modifier.align(Alignment.TopStart).padding(12.dp)
                        .clip(RoundedCornerShape(8.dp)).background(p.accent.copy(alpha = .92f))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    color = p.onAccent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(14.dp)) {
                Text(
                    entry.card.title,
                    color = Color.White,
                    fontSize = 17.sp,
                    lineHeight = 22.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subline.isNotEmpty()) {
                    Text(
                        subline,
                        Modifier.padding(top = 4.dp),
                        color = Color.White.copy(alpha = .82f),
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (progress != null) {
                Box(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(3.dp)
                        .background(Color.White.copy(alpha = .25f)),
                ) {
                    Box(Modifier.fillMaxWidth(progress).fillMaxHeight().background(p.accent))
                }
            }
        }
        if (section == AccountSection.FAVORITES) {
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.End) {
                when {
                    busy -> Text("处理中", color = p.muted, fontSize = 12.sp, modifier = Modifier.padding(vertical = 6.dp))
                    uncertain -> Text(
                        "核对状态",
                        Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onResolve)
                            .testTag("ink_cloud_resolve_${entry.card.id}")
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        color = p.accentText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    else -> Text(
                        "取消收藏",
                        Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onRemove)
                            .testTag("ink_cloud_remove_${entry.card.id}")
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        color = p.muted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }
}
