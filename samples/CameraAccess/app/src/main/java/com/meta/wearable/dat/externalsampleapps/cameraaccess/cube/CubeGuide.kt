// CubeGuide - scan order, spoken instructions, and moves in plain words.
//
// The cube is held with the green face toward you and white on top while solving. The six faces
// are scanned in the orientation the solver expects (see each step's instruction).

package com.meta.wearable.dat.externalsampleapps.cameraaccess.cube

data class ScanStep(
    val faceLetter: Char, // solver face: U R F D L B
    val offset: Int, // where its 9 stickers go in the 54-sticker string
    val title: String, // shown on the phone
    val spoken: String, // said in the glasses
)

object CubeGuide {

  /** Scan order: the four sides with white on top, then the top, then the bottom. */
  val STEPS =
      listOf(
          ScanStep('F', 18, "Front: green, white on top", "Show the green face, with white on top."),
          ScanStep('R', 9, "Right: red, white on top", "Turn the cube left. Show red, white on top."),
          ScanStep('B', 45, "Back: blue, white on top", "Turn left again. Show blue, white on top."),
          ScanStep('L', 36, "Left: orange, white on top", "Turn left again. Show orange, white on top."),
          ScanStep(
              'U', 0, "Top: white, blue on top",
              "Now green facing you, then tip the top toward you. White facing you, blue on top."),
          ScanStep(
              'D', 27, "Bottom: yellow, green on top",
              "Green facing you again, then tip the bottom toward you. Yellow facing you, green on top."),
      )

  /** Notation like "R'" -> words for the glasses. Cube held green front, white top. */
  fun spoken(move: String): String {
    val face = move[0]
    val twice = move.endsWith("2")
    val prime = move.endsWith("'")
    return when (face) {
      'U' -> if (twice) "Top row, turn twice." else if (prime) "Top row, to the right." else "Top row, to the left."
      'D' -> if (twice) "Bottom row, turn twice." else if (prime) "Bottom row, to the left." else "Bottom row, to the right."
      'R' -> if (twice) "Right side, turn twice." else if (prime) "Right side, down." else "Right side, up."
      'L' -> if (twice) "Left side, turn twice." else if (prime) "Left side, up." else "Left side, down."
      'F' -> if (twice) "Front face, turn twice." else if (prime) "Front face, anticlockwise." else "Front face, clockwise."
      'B' ->
          if (twice) "Back face, turn twice."
          else if (prime) "Back face, top moving to the right."
          else "Back face, top moving to the left."
      else -> move
    }
  }

  /** Display colour for each solver face letter on the standard scheme. */
  fun displayName(faceLetter: Char): String =
      when (faceLetter) {
        'U' -> "white"
        'D' -> "yellow"
        'F' -> "green"
        'B' -> "blue"
        'R' -> "red"
        'L' -> "orange"
        else -> "?"
      }
}
