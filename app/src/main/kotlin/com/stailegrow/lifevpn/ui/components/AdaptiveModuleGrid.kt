package com.stailegrow.lifevpn.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridScope
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.stailegrow.lifevpn.ui.moduleColumns

/** Same stable saved scroll state whether cards reflow into one or two lanes. */
@Composable
internal fun AdaptiveModuleGrid(modifier:Modifier=Modifier,content:LazyStaggeredGridScope.()->Unit) {
    val state=rememberLazyStaggeredGridState()
    BoxWithConstraints(modifier.fillMaxSize()) {
        LazyVerticalStaggeredGrid(columns=StaggeredGridCells.Fixed(moduleColumns(maxWidth.value,LocalDensity.current.fontScale)),
            state=state,modifier=Modifier.fillMaxSize(),verticalItemSpacing=12.dp,
            horizontalArrangement=Arrangement.spacedBy(12.dp),contentPadding=PaddingValues(top=4.dp,bottom=24.dp),content=content)
    }
}
