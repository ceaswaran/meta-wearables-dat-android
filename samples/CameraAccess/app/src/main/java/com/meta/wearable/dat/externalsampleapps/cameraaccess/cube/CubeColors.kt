// CubeColors - read the 9 sticker colours of one cube face from a glasses photo, and sort all
// 54 stickers into the six centre colours.

package com.meta.wearable.dat.externalsampleapps.cameraaccess.cube

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.cbrt
import kotlin.math.min
import kotlin.math.pow

object CubeColors {

  /** Side of the centred square read from the photo, as a fraction of the photo's short side. */
  const val CROP_FRACTION = 0.5f

  private const val GRID = 90 // crop is scaled to GRID x GRID; each sticker cell is GRID / 3

  /** The centred square the face should fill, scaled down for display and sampling. */
  fun cropFace(photo: Bitmap): Bitmap {
    val side = (min(photo.width, photo.height) * CROP_FRACTION).toInt().coerceAtLeast(3)
    val x = (photo.width - side) / 2
    val y = (photo.height - side) / 2
    val crop = Bitmap.createBitmap(photo, x, y, side, side)
    return Bitmap.createScaledBitmap(crop, GRID, GRID, true)
  }

  /** Nine sticker colours (row by row, as seen) from a cropped face. */
  fun readStickers(face: Bitmap): IntArray {
    val cell = GRID / 3
    val inset = cell / 4 // ignore the black borders between stickers
    val out = IntArray(9)
    for (row in 0 until 3) {
      for (col in 0 until 3) {
        val rs = ArrayList<Int>()
        val gs = ArrayList<Int>()
        val bs = ArrayList<Int>()
        for (y in row * cell + inset until (row + 1) * cell - inset) {
          for (x in col * cell + inset until (col + 1) * cell - inset) {
            val p = face.getPixel(x, y)
            rs += Color.red(p)
            gs += Color.green(p)
            bs += Color.blue(p)
          }
        }
        out[row * 3 + col] = Color.rgb(median(rs), median(gs), median(bs))
      }
    }
    return out
  }

  private fun median(v: MutableList<Int>): Int {
    v.sort()
    return v[v.size / 2]
  }

  /**
   * Assigns every sticker to one of the six centre colours, nine stickers per colour.
   *
   * [faces] holds the 9 colours of each scanned face; sticker 4 of each face is its centre. Returns
   * for each face the index (0-5) of the face whose centre colour each sticker matches.
   *
   * Colours are brightness-normalised first (so a shaded face still matches), matched closest
   * first with at most nine per colour, then each colour's reference is re-estimated from its
   * stickers and the matching repeated.
   */
  fun classify(faces: List<IntArray>): List<IntArray> {
    val feats = faces.map { face -> Array(9) { normalisedLab(face[it]) } }
    val refs = Array(6) { feats[it][4].copyOf() }
    var result = faces.map { IntArray(9) { -1 } }
    data class Match(val face: Int, val idx: Int, val colour: Int, val dist: Double)
    repeat(4) {
      result = faces.map { IntArray(9) { -1 } }
      val count = IntArray(6)
      val matches = ArrayList<Match>()
      for (f in faces.indices) {
        result[f][4] = f
        count[f]++
        for (i in 0 until 9) {
          if (i == 4) continue
          for (c in 0 until 6) matches += Match(f, i, c, dist(feats[f][i], refs[c]))
        }
      }
      matches.sortBy { it.dist }
      for (m in matches) {
        if (result[m.face][m.idx] < 0 && count[m.colour] < 9) {
          result[m.face][m.idx] = m.colour
          count[m.colour]++
        }
      }
      for (c in 0 until 6) {
        val mean = DoubleArray(3)
        var n = 0
        for (f in faces.indices) for (i in 0 until 9) if (result[f][i] == c) {
          for (k in 0 until 3) mean[k] += feats[f][i][k]
          n++
        }
        if (n > 0) refs[c] = DoubleArray(3) { mean[it] / n }
      }
    }
    return result
  }

  /** Lab of the colour after scaling its brightest channel to a fixed level. */
  private fun normalisedLab(rgb: Int): DoubleArray {
    val m = maxOf(Color.red(rgb), Color.green(rgb), Color.blue(rgb)).coerceAtLeast(1)
    val s = 200.0 / m
    fun ch(v: Int) = (v * s).toInt().coerceIn(0, 255)
    return lab(Color.rgb(ch(Color.red(rgb)), ch(Color.green(rgb)), ch(Color.blue(rgb))))
  }

  private fun dist(a: DoubleArray, b: DoubleArray): Double {
    val dl = (a[0] - b[0]) * 0.6
    val da = a[1] - b[1]
    val db = a[2] - b[2]
    return dl * dl + da * da + db * db
  }

  /** sRGB -> CIE Lab (D65). */
  fun lab(rgb: Int): DoubleArray {
    fun lin(c: Int): Double {
      val v = c / 255.0
      return if (v <= 0.04045) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
    }
    val r = lin(Color.red(rgb))
    val g = lin(Color.green(rgb))
    val b = lin(Color.blue(rgb))
    val x = (0.4124 * r + 0.3576 * g + 0.1805 * b) / 0.95047
    val y = 0.2126 * r + 0.7152 * g + 0.0722 * b
    val z = (0.0193 * r + 0.1192 * g + 0.9505 * b) / 1.08883
    fun f(t: Double) = if (t > 0.008856) cbrt(t) else 7.787 * t + 16.0 / 116.0
    val fx = f(x)
    val fy = f(y)
    val fz = f(z)
    return doubleArrayOf(116 * fy - 16, 500 * (fx - fy), 200 * (fy - fz))
  }
}
