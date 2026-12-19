package com.pixelkarma.pkpad

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

internal fun dragResults(percent: Float, deltaPx: Float, widthPx: Int): Float =
    (percent - deltaPx * 100f / widthPx.coerceAtLeast(1)).coerceIn(15f,55f)

@Composable
fun ResultWidthPreview(m: PadModel, p: Palette, font: Int, numbers: Boolean) {
    val rows = listOf("500" to "500", "@1 * 0.7" to "350", "@2 - 30" to "320")
    Text("Result width", Modifier.padding(top = 10.dp))
    Text("Drag the divider to resize the columns.", style = MaterialTheme.typography.bodySmall)
    BoxWithConstraints(Modifier.fillMaxWidth().padding(vertical = 12.dp)
        .clip(MaterialTheme.shapes.medium).border(1.dp,p.ink.copy(.22f),MaterialTheme.shapes.medium)) {
        val widthPx = constraints.maxWidth
        val results = maxWidth * (m.resultWidth / 100f)
        val divider = maxWidth - results
        var position by remember { mutableFloatStateOf(m.resultWidth.toFloat()) }
        val drag = rememberDraggableState { delta ->
            position = dragResults(position,delta,widthPx)
            m.resizeResults(position.roundToInt())
        }
        ProvideTextStyle(MaterialTheme.typography.bodyMedium.copy(
            fontFamily = FontFamily.Monospace,fontSize = font.sp,lineHeight = (font * 1.8f).sp)) {
            Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                rows.forEachIndexed { index, (input, result) ->
                    Row(Modifier.fillMaxWidth(),verticalAlignment = Alignment.CenterVertically) {
                        if (numbers) Text((index+1).toString(), Modifier.width(38.dp),
                            fontSize = (font*.8f).sp,textAlign = TextAlign.Center,color = p.ink.copy(.6f))
                        else Spacer(Modifier.width(6.dp))
                        Text(highlight(input,p,m.settings), Modifier.weight(1f), maxLines = 1,
                            overflow = TextOverflow.Ellipsis)
                        Text(result,Modifier.width(results).padding(horizontal = 5.dp),color = p.number,
                            textAlign = TextAlign.End,maxLines = 1,overflow = TextOverflow.Ellipsis)
                    }
                }
                Spacer(Modifier.height(48.dp))
            }
        }
        Box(Modifier.matchParentSize()) {
            Box(Modifier.offset(x = divider).fillMaxHeight().width(1.dp).background(p.number.copy(.65f)))
            Box(Modifier.offset(x = divider - 24.dp).width(48.dp).fillMaxHeight()
                .semantics {
                    contentDescription = "Result width"
                    stateDescription = m.resultWidth.toString() + "%"
                    progressBarRangeInfo = ProgressBarRangeInfo(m.resultWidth.toFloat(),15f..55f,39)
                    setProgress {
                        position = it.coerceIn(15f,55f)
                        m.resizeResults(position.roundToInt())
                        true
                    }
                }
                .draggable(drag,Orientation.Horizontal, onDragStarted = { position = m.resultWidth.toFloat() }),
                contentAlignment = Alignment.BottomCenter) {
                Row(Modifier.padding(bottom = 10.dp).background(p.number,CircleShape).padding(vertical = 3.dp)) {
                    Icon(Icons.Filled.KeyboardArrowLeft,null,Modifier.size(20.dp),tint = p.background)
                    Icon(Icons.Filled.KeyboardArrowRight,null,Modifier.size(20.dp),tint = p.background)
                }
            }
        }
    }
}
