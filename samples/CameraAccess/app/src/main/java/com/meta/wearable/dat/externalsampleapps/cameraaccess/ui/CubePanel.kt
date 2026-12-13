// CubePanel - phone UI for "Solve Cube": aiming square, colour check, and move-by-move guide.

package com.meta.wearable.dat.externalsampleapps.cameraaccess.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.meta.wearable.dat.externalsampleapps.cameraaccess.cube.CubeColors
import com.meta.wearable.dat.externalsampleapps.cameraaccess.cube.CubeGuide
import com.meta.wearable.dat.externalsampleapps.cameraaccess.cube.CubePhase
import com.meta.wearable.dat.externalsampleapps.cameraaccess.cube.CubeUiState

private val PanelBg = Color(0xE6101418)

/** Centred square on the live preview showing where to hold the cube face. */
@Composable
fun CubeAimSquare(previewAspect: Float) {
  BoxWithConstraints(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
    // The preview fills the screen height; the photo crop is a fraction of the frame's width.
    val side = minOf(maxHeight * previewAspect, maxWidth) * CubeColors.CROP_FRACTION
    Box(
        modifier =
            Modifier.size(side)
                .border(3.dp, Color.White, RoundedCornerShape(12.dp))
    )
  }
}

@Composable
fun CubePanel(
    state: CubeUiState,
    onCancel: () -> Unit,
    onRetake: () -> Unit,
    onRescanAll: () -> Unit,
    onCycleSticker: (face: Int, index: Int) -> Unit,
    onSolve: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onRepeat: () -> Unit,
) {
  Column(
      modifier =
          Modifier.fillMaxWidth()
              .background(PanelBg, RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
              .navigationBarsPadding()
              .padding(20.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    when (state.phase) {
      CubePhase.SCANNING -> Scanning(state, onRetake, onCancel)
      CubePhase.REVIEW -> Review(state, onCycleSticker, onSolve, onRescanAll, onCancel)
      CubePhase.SOLVING -> {
        Row(verticalAlignment = Alignment.CenterVertically) {
          CircularProgressIndicator(color = Color.White, modifier = Modifier.size(28.dp))
          Text("  Working out the moves…", color = Color.White, fontSize = 18.sp)
        }
      }
      CubePhase.GUIDING -> Guiding(state, onNext, onPrevious, onRepeat, onCancel)
      CubePhase.DONE -> {
        Title("Solved! 🎉")
        SwitchButton(label = "Close", onClick = onCancel)
      }
    }
  }
}

@Composable
private fun Title(text: String) {
  Text(text, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun Hint(text: String) {
  Text(text, color = Color.White.copy(alpha = 0.75f), fontSize = 15.sp)
}

@Composable
private fun Scanning(state: CubeUiState, onRetake: () -> Unit, onCancel: () -> Unit) {
  val step = CubeGuide.STEPS[state.stepIndex]
  Row(verticalAlignment = Alignment.CenterVertically) {
    Column(modifier = Modifier.weight(1f)) {
      Hint("Face ${state.stepIndex + 1} of 6")
      Title(step.title)
      Hint(
          if (state.countdown > 0) "Photo in ${state.countdown}… keep it inside the square"
          else "Taking photo…"
      )
    }
    state.lastCrop?.let {
      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Image(
            bitmap = it.asImageBitmap(),
            contentDescription = "Last face read",
            modifier = Modifier.size(72.dp).clip(RoundedCornerShape(8.dp)),
        )
        Hint("last face")
      }
    }
  }
  Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
    Box(Modifier.weight(1f)) {
      SwitchButton(label = "Retake last", onClick = onRetake, enabled = state.rawFaces.isNotEmpty())
    }
    Box(Modifier.weight(1f)) { SwitchButton(label = "Cancel", onClick = onCancel, isDestructive = true) }
  }
}

@Composable
private fun Review(
    state: CubeUiState,
    onCycleSticker: (Int, Int) -> Unit,
    onSolve: () -> Unit,
    onRescanAll: () -> Unit,
    onCancel: () -> Unit,
) {
  Title("Check the colours")
  Hint("Tap a sticker that's wrong to change it. Centres can't change.")
  state.message?.let { Text(it, color = Color(0xFFFFB4A9), fontSize = 15.sp) }
  // Colour shown for each choice = what the camera saw on that face's centre.
  val swatch = state.rawFaces.map { Color(it[4]) }
  Column(
      modifier = Modifier.verticalScroll(rememberScrollState()),
      verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    for (rowStart in 0 until 6 step 3) {
      Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        for (f in rowStart until rowStart + 3) {
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            FaceGrid(state.assigned[f], swatch) { idx -> onCycleSticker(f, idx) }
            Hint(CubeGuide.STEPS[f].title.substringBefore(':'))
          }
        }
      }
    }
  }
  SwitchButton(label = "Solve", onClick = onSolve)
  Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
    Box(Modifier.weight(1f)) { SwitchButton(label = "Rescan all", onClick = onRescanAll) }
    Box(Modifier.weight(1f)) { SwitchButton(label = "Cancel", onClick = onCancel, isDestructive = true) }
  }
}

@Composable
private fun FaceGrid(assigned: IntArray, swatch: List<Color>, onTap: (Int) -> Unit) {
  Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
    for (r in 0 until 3) {
      Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        for (c in 0 until 3) {
          val idx = r * 3 + c
          Box(
              modifier =
                  Modifier.size(28.dp)
                      .clip(RoundedCornerShape(4.dp))
                      .background(swatch.getOrElse(assigned[idx]) { Color.Gray })
                      .then(
                          if (idx == 4) Modifier.border(2.dp, Color.White, RoundedCornerShape(4.dp))
                          else Modifier
                      )
                      .clickable(enabled = idx != 4) { onTap(idx) }
          )
        }
      }
    }
  }
}

@Composable
private fun Guiding(
    state: CubeUiState,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onRepeat: () -> Unit,
    onCancel: () -> Unit,
) {
  val move = state.moves[state.moveIndex]
  Hint("Green facing you, white on top · Move ${state.moveIndex + 1} of ${state.moves.size}")
  Text(
      CubeGuide.spoken(move),
      color = Color.White,
      fontSize = 28.sp,
      fontWeight = FontWeight.Bold,
  )
  Text(
      state.moves.mapIndexed { i, m -> if (i == state.moveIndex) "[$m]" else m }.joinToString(" "),
      color = Color.White.copy(alpha = 0.7f),
      fontSize = 15.sp,
      textAlign = TextAlign.Start,
  )
  SwitchButton(label = "Next move", onClick = onNext)
  Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
    Box(Modifier.weight(1f)) {
      SwitchButton(label = "Back", onClick = onPrevious, enabled = state.moveIndex > 0)
    }
    Box(Modifier.weight(1f)) { SwitchButton(label = "Repeat", onClick = onRepeat) }
    Box(Modifier.width(96.dp)) { SwitchButton(label = "Stop", onClick = onCancel, isDestructive = true) }
  }
}
