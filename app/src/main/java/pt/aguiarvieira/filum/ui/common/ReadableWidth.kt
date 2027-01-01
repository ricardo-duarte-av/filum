package pt.aguiarvieira.filum.ui.common

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Longest comfortable line for posts and comments on wide windows. */
val ReadableMaxWidth = 840.dp

/** Centres a text-heavy column and caps its width on tablets and unfolded foldables; no-op on phones. */
fun Modifier.readableWidth(): Modifier =
    fillMaxWidth().wrapContentWidth(Alignment.CenterHorizontally).widthIn(max = ReadableMaxWidth)
