package com.jeiel.daddylog.ui.screens

import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import com.jeiel.daddylog.data.Angle
import com.jeiel.daddylog.data.CareKind

enum class Tab(val route: String, val label: String) { TODAY("today", "오늘"), PHOTOS("photos", "사진"), CHANGE("change", "변화"), MORE("more", "더보기") }

/** 화면 이동. 그림만 그리는 시험에서는 [nav]가 없다. */
class Navigator(private val nav: NavController?) {
    fun back() { nav?.popBackStack() }

    fun tab(tab: Tab) {
        nav?.navigate(tab.route) {
            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun care(id: Long = 0, kind: CareKind = CareKind.PILL) = to("care?id=$id&kind=${kind.name}")
    fun note(date: String) = to("note/$date")
    fun camera(angle: Angle) = to("camera/${angle.name}")
    fun photo(id: Long) = to("photo/$id")
    fun fit(before: Long, after: Long) = to("fit/$before/$after")
    fun import() = to("import")

    private fun to(route: String) { nav?.navigate(route) { launchSingleTop = true } }
}
