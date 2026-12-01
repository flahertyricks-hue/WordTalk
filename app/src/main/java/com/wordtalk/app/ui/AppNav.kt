package com.wordtalk.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.wordtalk.app.AppContainer
import com.wordtalk.app.ui.components.WheelSkin
import com.wordtalk.app.ui.components.WtWheel
import com.wordtalk.app.ui.components.WtWheelGap
import com.wordtalk.app.ui.components.WtWheelHost
import com.wordtalk.app.ui.components.WtWheelWidthRatio
import com.wordtalk.app.ui.home.HomeScreen
import com.wordtalk.app.ui.learn.LearnScreen
import com.wordtalk.app.ui.mine.MineScreen
import com.wordtalk.app.ui.phonetic.PhoneticScreen
import com.wordtalk.app.ui.reading.ReadingArticleScreen
import com.wordtalk.app.ui.reading.ReadingListScreen
import com.wordtalk.app.ui.session.SessionScreen
import com.wordtalk.app.ui.slang.SlangScreen
import com.wordtalk.app.ui.components.WtGlyphKind
import com.wordtalk.app.ui.soon.SoonScreen
import com.wordtalk.app.ui.theme.WT
import com.wordtalk.app.ui.welcome.WelcomeOverlay

/** 叠在首页之上的页面。首页本身不进栈。 */
sealed class Dest {
    object Home : Dest()
    object Session : Dest()
    /** review = true 时先过"到期待复习"的词，而不是往后学新词。 */
    data class Learn(val review: Boolean = false) : Dest()
    /** 还没做的档位：正经一页，不再弹系统 Toast。 */
    data class Soon(val title: String, val note: String, val glyph: WtGlyphKind) : Dest()
    /** 阅读文章列表：沿用掌机转盘来选文章。 */
    object Reading : Dest()
    /** 单篇阅读：全屏书本模式，暂时收起底部转盘，把面积让给正文。 */
    data class ReadingArticle(val id: String) : Dest()
    object Phonetic : Dest()
    /** 热词：不是做题，只翻卡片，所以它和学新词一样走整屏掌机，不挂转盘。 */
    object Slang : Dest()
    object Mine : Dest()
}

/**
 * 单页栈导航（2026-11-29 第二版）。
 *
 * 两处改动：
 * 1. 不再给 `safeDrawing` 留边距 —— 状态栏已经在 MainActivity 里整个收起来了，
 *    再留一条就白掉一截。只保留刘海(displayCutout)的避让，那是物理遮挡。
 * 2. 转场从淡入淡出换成"新页从右侧推入 + 旧页轻微左移并淡出 12%"。
 *    层级关系一眼看得出来，返回时方向反过来 —— 这是最省成本也最像原生的一点。
 */
@Composable
fun AppNav(container: AppContainer) {
    val stack = remember { mutableStateListOf<Dest>() }
    var showWelcome by remember { mutableStateOf(!container.prefs.onboardingSeen()) }

    fun push(d: Dest) = stack.add(d)
    fun pop() {
        if (stack.isNotEmpty()) stack.removeAt(stack.size - 1)
    }

    BackHandler(enabled = stack.isNotEmpty()) { pop() }
    BackHandler(enabled = showWelcome) { /* 首次说明只走"开始使用" */ }

    Surface(modifier = Modifier.fillMaxSize(), color = WT.Bg) {
        // 只让开左右（横屏刘海）和底部的物理缺口。顶部不再吃 displayCutout：
        // 系统栏已经隐藏，再垫一条就是白白浪费几十 dp，画面顶不到屏幕边。
        Box(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(
                    WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal),
                ),
        ) {
            val top: Dest = stack.lastOrNull() ?: Dest.Home

            // 转盘常驻：它不在 AnimatedContent 里，换页时一动不动。
            // 页面只往上半区渲染，并通过 WtWheelHost 登记自己的 count / 回调。
            val host = remember { WtWheelHost() }
            val hasWheel = top is Dest.Home || top is Dest.Mine || top is Dest.Soon ||
                top is Dest.Reading

            Column(Modifier.fillMaxSize()) {
                AnimatedContent(
                    targetState = top,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    transitionSpec = {
                        val forward = targetState !is Dest.Home
                        // 只换上半部分，位移就收着点：整屏滑会显得下半区也在动
                        val enter = slideInHorizontally(
                            animationSpec = tween(240, easing = FastOutSlowInEasing),
                        ) { full -> if (forward) full / 4 else -full / 4 }
                        val exit = slideOutHorizontally(
                            animationSpec = tween(220, easing = FastOutSlowInEasing),
                        ) { full -> if (forward) -full / 4 else full / 4 }
                        (enter + fadeIn(tween(180))) togetherWith (exit + fadeOut(tween(140)))
                    },
                    label = "nav",
                ) { key ->
                    when (key) {
                        is Dest.Home -> HomeScreen(
                            container = container,
                            host = host,
                            onStart = { push(Dest.Learn()) },
                            onReview = { push(Dest.Learn(review = true)) },
                            onRead = { push(Dest.Reading) },
                            onOpenSlang = { push(Dest.Slang) },
                            onOpenMine = { push(Dest.Mine) },
                            onSoon = { title, note, glyph -> push(Dest.Soon(title, note, glyph)) },
                        )

                        is Dest.Learn -> LearnScreen(
                            container = container,
                            review = key.review,
                            onBack = { pop() },
                        )

                        is Dest.Soon -> SoonScreen(
                            title = key.title,
                            note = key.note,
                            glyph = key.glyph,
                            host = host,
                            onBack = { pop() },
                        )

                        is Dest.Reading -> ReadingListScreen(
                            container = container,
                            host = host,
                            onBack = { pop() },
                            onOpen = { id -> push(Dest.ReadingArticle(id)) },
                        )

                        is Dest.ReadingArticle -> ReadingArticleScreen(
                            container = container,
                            articleId = key.id,
                            onBack = { pop() },
                        )

                        is Dest.Session -> SessionScreen(
                            container = container,
                            onBack = { pop() },
                        )

                        is Dest.Phonetic -> PhoneticScreen(
                            container = container,
                            onBack = { pop() },
                        )

                        is Dest.Slang -> SlangScreen(
                            container = container,
                            onBack = { pop() },
                        )

                        is Dest.Mine -> MineScreen(
                            container = container,
                            host = host,
                            onBack = { pop() },
                            onStartLearning = { push(Dest.Learn()) },
                            onReview = { push(Dest.Learn(review = true)) },
                        )
                    }
                }

                if (hasWheel) {
                    // 操控区（2026-11-30）：屏幕从这儿切成两块 ——
                    // 上面是"显示区"（各页内容，配色跟主题走），下面是"操控区"（这块机身 + 转盘，用另一套色调）。
                    // 它整块在 AnimatedContent 之外：换页只换上半区，下半身一动不动。
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                        val d = maxWidth * WtWheelWidthRatio
                        val deckLight = WT.Deck.luminance() > 0.5f
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(d + 24.dp)
                                .clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
                                .background(WT.Deck),
                            contentAlignment = Alignment.Center,
                        ) {
                            // 机身上沿的一道倒角：浅色机身压一道深线，深色机身提一道亮线
                            Box(
                                Modifier
                                    .align(Alignment.TopCenter)
                                    .fillMaxWidth()
                                    .height(1.5.dp)
                                    .background(
                                        if (deckLight) Color.Black.copy(alpha = 0.16f)
                                        else Color.White.copy(alpha = 0.14f)
                                    ),
                            )
                            // 换页时重建转盘：盘直接落在新档位，不从上一页的角度甩过来。
                            // 同一页内档位变化仍然走连续累计角度。
                            key(top::class) {
                                WtWheel(
                                    count = host.count,
                                    index = host.index.coerceIn(0, (host.count - 1).coerceAtLeast(0)),
                                    onIndex = { host.onIndex(it) },
                                    onCommit = { host.onCommit() },
                                    onPrev = { host.onPrev() },
                                    onMenu = { host.onMenu() },
                                    onTick = { host.onTick?.invoke() },
                                    diameter = d,
                                    skin = when (top) {
                                        is Dest.Mine -> WheelSkin.Vinyl
                                        else -> WheelSkin.Classic
                                    },
                                    centerContent = host.center,
                                )
                            }
                        }
                    }
                }
            }

            if (showWelcome) {
                WelcomeOverlay(
                    onStart = {
                        container.prefs.setOnboardingSeen()
                        showWelcome = false
                    },
                )
            }
        }
    }
}



