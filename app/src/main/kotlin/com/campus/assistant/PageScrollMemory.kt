package com.campus.assistant

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.*
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import kotlinx.coroutines.flow.collect

internal data class ScrollPosition(val index:Int=0,val offset:Int=0)
internal class PageScrollMemory {
    private val positions=mutableMapOf<String,ScrollPosition>()
    fun clear() { positions.clear() }
    fun get(key:String)=positions[key]?:ScrollPosition()
    fun put(key:String,index:Int,offset:Int) { positions[key]=ScrollPosition(index,offset) }
}
internal val LocalScrollMemory=staticCompositionLocalOf<PageScrollMemory?> { null }
internal val LocalScrollRoute=staticCompositionLocalOf { "" }
internal val LocalScrollScope=staticCompositionLocalOf { "" }
@Composable internal fun rememberCampusListState(route:String=LocalScrollRoute.current):LazyListState {
    val memory=LocalScrollMemory.current
    val initial=remember(memory,route) { memory?.get(route)?:ScrollPosition() }
    val state=key(route) { rememberLazyListState(initial.index,initial.offset) }
    LaunchedEffect(memory,route,state) {
        if(memory!=null && route.isNotEmpty()) snapshotFlow {
            ScrollPosition(state.firstVisibleItemIndex,state.firstVisibleItemScrollOffset)
        }.collect { memory.put(route,it.index,it.offset) }
    }
    DisposableEffect(memory,route,state) {
        onDispose { if(route.isNotEmpty()) memory?.put(route,state.firstVisibleItemIndex,state.firstVisibleItemScrollOffset) }
    }
    return state
}
internal fun NavGraphBuilder.campusPage(route:String,content:@Composable (NavBackStackEntry)->Unit) {
    composable(route) { entry ->
        val pageKey=if(route=="course/{courseId}") "course/"+entry.arguments?.getString("courseId").orEmpty() else route
        val scope=LocalScrollScope.current
        CompositionLocalProvider(LocalScrollRoute provides (if(scope.isBlank()) pageKey else "$scope/$pageKey")) {
            LocalPageFrame.current(route) { content(entry) }
        }
    }
}
