package me.spica27.spicamusic.ui.home.player_bar

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import me.spica27.spicamusic.common.entity.BottomBarLayout
import me.spica27.spicamusic.ui.theme.Shapes
import me.spica27.spicamusic.ui.theme.Spacing

/** 只切换外观参数，两种布局共用播放、导航和拖拽状态。 */
@Immutable
internal class BottomBarAppearance private constructor(
    val isFloating: Boolean,
) {
    val horizontalMargin = if (isFloating) FloatingBarDefaults.HorizontalMargin else 0.dp
    val bottomMargin = if (isFloating) FloatingBarDefaults.BottomMargin else 0.dp
    val gap = if (isFloating) FloatingBarDefaults.Gap else 0.dp
    val miniPlayerMinHeight = if (isFloating) 64.dp else 70.dp
    val miniPlayerPadding =
        if (isFloating) {
            PaddingValues(start = Spacing.Medium, top = Spacing.Small, end = Spacing.Small, bottom = Spacing.Small)
        } else {
            PaddingValues(horizontal = 16.dp, vertical = 10.dp)
        }
    val coverShape = if (isFloating) Shapes.MediumCornerBasedShape else RoundedCornerShape(10.dp)
    val playButtonShape = if (isFloating) RoundedCornerShape(14.dp) else Shapes.LargeCornerBasedShape
    val playIconPadding = if (isFloating) Spacing.Small else Spacing.Medium
    val navigationMinHeight = if (isFloating) 64.dp else 76.dp
    val navigationVerticalPadding = if (isFloating) 8.dp else 12.dp
    val revealTopRadius = if (isFloating) FloatingBarDefaults.CornerRadius else 20.dp
    val revealBottomRadius = if (isFloating) FloatingBarDefaults.CornerRadius else 0.dp
    val miniPlayerShape =
        if (isFloating) FloatingBarDefaults.Shape else RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    val navigationShape = if (isFloating) FloatingBarDefaults.Shape else RoundedCornerShape(0.dp)
    val indicatorShape = if (isFloating) Shapes.LargeCornerBasedShape else Shapes.ExtraLargeCornerBasedShape

    fun miniPlayerContainerColor(colors: ColorScheme) =
        if (isFloating) colors.primary.copy(alpha = 0.07f).compositeOver(colors.surfaceContainer) else colors.primaryContainer

    fun miniPlayerContentColor(colors: ColorScheme) = if (isFloating) colors.onSurface else colors.onPrimaryContainer

    fun navigationContainerColor(colors: ColorScheme) = if (isFloating) colors.surfaceContainer else colors.surface

    // 扁平色板的主色有时接近卡片底色，借用同色系的前景色突出选中项和进度线。
    fun accentColor(colors: ColorScheme) =
        if (isFloating && ColorUtils.calculateContrast(colors.primary.toArgb(), colors.surfaceContainer.toArgb()) < 4.5) {
            lerp(colors.primary, colors.onPrimaryContainer, 0.7f)
        } else {
            colors.primary
        }

    companion object {
        private val traditional = BottomBarAppearance(isFloating = false)
        private val floating = BottomBarAppearance(isFloating = true)

        fun forLayout(layout: BottomBarLayout): BottomBarAppearance =
            when (layout) {
                BottomBarLayout.Traditional -> traditional
                BottomBarLayout.Floating -> floating
            }
    }
}
