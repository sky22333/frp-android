@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.sky22333.frpandroid.ui

import android.os.Build
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/**
 * M3E 形状阶梯：8 档全部显式给出，而不是只覆盖其中 4 档。
 *
 * Compose 默认的 Shapes 还是 M3 的 4/8/12/16/28；Expressive 的观感来自
 * 更大、更连续的圆角，所以这里按 Expressive 阶梯重写：
 * 小控件 8–12dp，卡片 18dp，大容器 26–36dp，底部大面板 44–52dp。
 * 页面一律引用 `MaterialTheme.shapes.*`，不再各自写 RoundedCornerShape。
 */
val FrpShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(26.dp),
    largeIncreased = RoundedCornerShape(32.dp),
    extraLarge = RoundedCornerShape(36.dp),
    extraLargeIncreased = RoundedCornerShape(44.dp),
    extraExtraLarge = RoundedCornerShape(52.dp),
)

/**
 * M3 Expressive 主题：颜色完全跟随系统动态取色（壁纸），App 不再提供任何配色选项。
 *
 * 之前自己维护一套种子色 + 色板：要先把种子压成角色表（TonalSpot 会把彩度砍掉一大截），
 * 又得在"色板里点的颜色"和"界面里看到的颜色"之间做取舍，最后整页还是一块一块的紫。
 * 现在直接取系统方案：壁纸换色、深浅切换都由系统决定，界面只引用角色名，不再有色值常量。
 *
 * minSdk 24，API 24–30 没有系统取色能力，退回 M3 基线方案（与官方 fallback 一致）。
 */
@Composable
fun FrpAndroidTheme(content: @Composable () -> Unit) {
    MaterialExpressiveTheme(
        colorScheme = frpColorScheme(),
        motionScheme = MotionScheme.expressive(),
        shapes = FrpShapes,
        content = content,
    )
}

@Composable
private fun frpColorScheme(): ColorScheme {
    val context = LocalContext.current
    val dark = isSystemInDarkTheme()
    return when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && dark -> dynamicDarkColorScheme(context)
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> dynamicLightColorScheme(context)
        dark -> darkColorScheme()
        else -> lightColorScheme()
    }
}

/**
 * 动效 token 的唯一出口。
 *
 * 划分依据是 M3E 的两类动效：spatial 管位移/尺寸/形状（可回弹），
 * effects 管颜色/透明度（不过冲，否则会看到颜色"先冲过头再退回来"）。
 * 页面内动画一律从这里取，避免同一动作在不同页面速度不一致。
 * 唯一例外是页面转场：M3 fade-through 的时长是规范值，见 `MainActivity`。
 */
object FrpMotion {
    /** 位移、尺寸、形状变化的默认档。 */
    @Composable
    fun <T> spatial(): FiniteAnimationSpec<T> = MaterialTheme.motionScheme.defaultSpatialSpec()

    /** 颜色、透明度的默认档。 */
    @Composable
    fun <T> effects(): FiniteAnimationSpec<T> = MaterialTheme.motionScheme.defaultEffectsSpec()
}
