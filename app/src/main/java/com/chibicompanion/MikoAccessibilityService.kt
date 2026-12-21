package com.chibicompanion

import android.content.Context

/**
 * Sideload edition intentionally contains no Android Accessibility Service.
 * The methods remain as safe compatibility stubs for shared command routing.
 */
object MikoAccessibilityService {
    fun isEnabled(context: Context): Boolean = false
    fun tap(query: String): Boolean = false
    fun type(value: String): Boolean = false
    fun submit(): Boolean = false
    fun tapResultTitle(query: String): Boolean = false
    fun scroll(direction: String): Boolean = false
    fun back(): Boolean = false
    fun home(): Boolean = false
    fun notifications(): Boolean = false
    fun quickSettings(): Boolean = false
    fun screenSummary(): String = "Cross-app screen control is not included in this Miko sideload edition."
    fun launchApp(name: String): Boolean = false
}