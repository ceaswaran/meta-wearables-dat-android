// CubeController - "Solve Cube": scan six faces through the glasses, check colours on the phone,
// solve, then speak one move at a time.

package com.meta.wearable.dat.externalsampleapps.cameraaccess.cube

import android.graphics.Bitmap
import com.meta.wearable.dat.externalsampleapps.cameraaccess.voice.Speaker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class CubePhase {
  SCANNING,
  REVIEW,
  SOLVING,
  GUIDING,
  DONE,
}

data class CubeUiState(
    val phase: CubePhase = CubePhase.SCANNING,
    /** Face being scanned (index into [CubeGuide.STEPS]). */
    val stepIndex: Int = 0,
    /** Seconds left before the next photo; 0 while taking it. */
    val countdown: Int = 0,
    /** The last face photo as read (square crop), so a bad aim is easy to spot. */
    val lastCrop: Bitmap? = null,
    /** Raw sticker colours per scanned face, in scan order. */
    val rawFaces: List<IntArray> = emptyList(),
    /** Colour choice per sticker: index of the scan step whose centre it matches. */
    val assigned: List<IntArray> = emptyList(),
    val moves: List<String> = emptyList(),
    val moveIndex: Int = 0,
    val message: String? = null,
)

class CubeController(
    private val scope: CoroutineScope,
    private val speaker: Speaker,
    /** Takes one photo with the glasses; null if it failed. */
    private val takePhoto: suspend () -> Bitmap?,
) {
  private val _state = MutableStateFlow<CubeUiState?>(null)
  val state: StateFlow<CubeUiState?> = _state.asStateFlow()

  private var scanJob: Job? = null

  val isActive: Boolean
    get() = _state.value != null

  fun start() {
    scope.launch(Dispatchers.Default) { CubeSolver.init() } // build tables while scanning
    _state.value = CubeUiState()
    speaker.speak(
        "Let's solve your cube. Hold it about a hand's length in front of your eyes, " +
            "filling the square on the phone. " + CubeGuide.STEPS[0].spoken
    )
    scanFrom(0, firstDelaySeconds = 8)
  }

  fun cancel() {
    scanJob?.cancel()
    _state.value = null
  }

  /** Scan the current face again. */
  fun retakeFace() {
    scanJob?.cancel()
    val s = _state.value ?: return
    val step = maxOf(0, s.rawFaces.size - 1) // the face just read
    _state.update {
      it?.let { c -> c.copy(phase = CubePhase.SCANNING, rawFaces = c.rawFaces.take(step), message = null) }
    }
    speaker.speak(CubeGuide.STEPS[step].spoken)
    scanFrom(step, firstDelaySeconds = 4)
  }

  fun rescanAll() {
    scanJob?.cancel()
    _state.value = CubeUiState()
    speaker.speak(CubeGuide.STEPS[0].spoken)
    scanFrom(0, firstDelaySeconds = 5)
  }

  private fun scanFrom(first: Int, firstDelaySeconds: Int) {
    scanJob?.cancel()
    scanJob =
        scope.launch {
          var step = first
          var wait = firstDelaySeconds
          while (step < CubeGuide.STEPS.size) {
            _state.update { it?.copy(stepIndex = step, message = null) }
            for (sec in wait downTo 1) {
              _state.update { it?.copy(countdown = sec) }
              delay(1000)
            }
            _state.update { it?.copy(countdown = 0) }
            val photo = takePhoto()
            if (photo == null) {
              speaker.speak("Couldn't take the photo. Trying again.")
              wait = 3
              continue
            }
            val crop = withContext(Dispatchers.Default) { CubeColors.cropFace(photo) }
            val stickers = withContext(Dispatchers.Default) { CubeColors.readStickers(crop) }
            _state.update { it?.let { c -> c.copy(lastCrop = crop, rawFaces = c.rawFaces + stickers) } }
            step++
            if (step < CubeGuide.STEPS.size) {
              speaker.speak("Got it. " + CubeGuide.STEPS[step].spoken)
              wait = 6
            }
          }
          val faces = _state.value?.rawFaces ?: return@launch
          val assigned = withContext(Dispatchers.Default) { CubeColors.classify(faces) }
          _state.update { it?.copy(phase = CubePhase.REVIEW, assigned = assigned) }
          speaker.speak("All six faces done. Check the colours on your phone, then tap Solve.")
        }
  }

  /** Review screen: tap a sticker to change its colour to the next one. */
  fun cycleSticker(face: Int, index: Int) {
    if (index == 4) return // centres define the colours
    _state.update { cur ->
      val s = cur ?: return@update null
      s.copy(
          assigned =
              s.assigned.mapIndexed { f, arr ->
                if (f != face) arr else arr.copyOf().also { it[index] = (it[index] + 1) % 6 }
              },
          message = null,
      )
    }
  }

  fun solve() {
    val s = _state.value ?: return
    val facelets = CharArray(54)
    CubeGuide.STEPS.forEachIndexed { f, step ->
      for (i in 0 until 9) facelets[step.offset + i] = CubeGuide.STEPS[s.assigned[f][i]].faceLetter
    }
    _state.update { it?.copy(phase = CubePhase.SOLVING, message = null) }
    scope.launch {
      val result =
          withContext(Dispatchers.Default) {
            try {
              Result.success(CubeSolver.solve(String(facelets)))
            } catch (e: CubeSolver.InvalidCubeException) {
              Result.failure(e)
            }
          }
      result
          .onSuccess { sol ->
            val moves = sol.split(" ").filter { it.isNotBlank() }
            if (moves.isEmpty()) {
              _state.update { it?.copy(phase = CubePhase.DONE, moves = moves) }
              speaker.speak("Your cube is already solved!")
            } else {
              _state.update { it?.copy(phase = CubePhase.GUIDING, moves = moves, moveIndex = 0) }
              speaker.speak(
                  "Solved in ${moves.size} moves. Hold the cube with green facing you and white " +
                      "on top, and keep it that way. Move 1. " + CubeGuide.spoken(moves[0])
              )
            }
          }
          .onFailure { e ->
            val msg =
                (e.message ?: "Colours don't make a real cube.") +
                    " Tap stickers to fix them, or rescan."
            _state.update { it?.copy(phase = CubePhase.REVIEW, message = msg) }
            speaker.speak("Some colours look wrong. Please check them on your phone.")
          }
    }
  }

  fun nextMove() {
    val s = _state.value ?: return
    if (s.phase != CubePhase.GUIDING) return
    val next = s.moveIndex + 1
    if (next >= s.moves.size) {
      _state.update { it?.copy(phase = CubePhase.DONE, moveIndex = s.moves.size) }
      speaker.speak("That's the last move. Your cube is solved. Well done!")
    } else {
      _state.update { it?.copy(moveIndex = next) }
      speaker.speak("Move ${next + 1}. " + CubeGuide.spoken(s.moves[next]))
    }
  }

  fun previousMove() {
    val s = _state.value ?: return
    if (s.phase != CubePhase.GUIDING || s.moveIndex == 0) return
    _state.update { it?.copy(moveIndex = s.moveIndex - 1) }
    speaker.speak(
        "Back to move ${s.moveIndex}. " + CubeGuide.spoken(s.moves[s.moveIndex - 1])
    )
  }

  fun repeatMove() {
    val s = _state.value ?: return
    if (s.phase != CubePhase.GUIDING) return
    speaker.speak("Move ${s.moveIndex + 1}. " + CubeGuide.spoken(s.moves[s.moveIndex]))
  }
}
