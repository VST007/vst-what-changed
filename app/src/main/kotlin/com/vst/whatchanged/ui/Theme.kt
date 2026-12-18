package com.vst.whatchanged.ui

import androidx.annotation.FontRes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.vst.whatchanged.R

// The exact colours and fonts of VST Walls, so both look like one family.
val Ink = Color(0xFF0E1014)
val Card = Color(0xFF12141A)
val CardHigh = Color(0xFF1D2027)
val Line = Color(0xFF3A404A)
val LineSoft = Color(0x803A404A)
val Square = Color(0xFF262A32)
val Paper = Color(0xFFEEEBE4)
val Muted = Color(0xFFA7ABB3)
val Amber = Color(0xFFF2B84B)
val OnAmber = Color(0xFF1A1406)

private val Colors = darkColorScheme(
    primary = Amber, onPrimary = OnAmber, secondary = Amber, onSecondary = OnAmber,
    background = Ink, onBackground = Paper, surface = Card, onSurface = Paper,
    surfaceVariant = CardHigh, onSurfaceVariant = Muted,
    surfaceContainer = CardHigh, surfaceContainerLow = Card, surfaceContainerHigh = CardHigh,
    outline = Line, outlineVariant = Line,
)

@OptIn(ExperimentalTextApi::class)
private fun variableFont(@FontRes file: Int) = FontFamily(
    listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold).map {
        Font(file, weight = it, variationSettings = FontVariation.Settings(FontVariation.weight(it.weight)))
    },
)

/** Titles and headings. */
val SpaceGrotesk = variableFont(R.font.space_grotesk)
val Inter = variableFont(R.font.inter)

@Composable
fun WhatChangedTheme(content: @Composable () -> Unit) {
    val base = Typography()
    MaterialTheme(
        colorScheme = Colors,
        typography = base.copy(
            bodyLarge = base.bodyLarge.copy(fontFamily = Inter), bodyMedium = base.bodyMedium.copy(fontFamily = Inter),
            labelLarge = base.labelLarge.copy(fontFamily = Inter), headlineSmall = base.headlineSmall.copy(fontFamily = SpaceGrotesk),
        ),
        content = content,
    )
}
