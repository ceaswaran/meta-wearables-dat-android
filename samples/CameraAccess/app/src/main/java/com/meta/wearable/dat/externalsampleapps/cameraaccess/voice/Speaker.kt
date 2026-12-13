// Speaker - text-to-speech shared by Scan & Pay and the cube solver.
//
// Audio plays on the phone's media output, which goes to the glasses speakers while they are
// connected over Bluetooth.

package com.meta.wearable.dat.externalsampleapps.cameraaccess.voice

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

class Speaker(context: Context) {

  private var ready = false
  private var pending: String? = null

  private lateinit var tts: TextToSpeech

  init {
    tts =
        TextToSpeech(context.applicationContext) { status ->
          if (status == TextToSpeech.SUCCESS) {
            tts.language = Locale("en", "IN")
            tts.setSpeechRate(0.95f)
            ready = true
            pending?.let { speak(it) }
            pending = null
          }
        }
  }

  /** Speaks [text], replacing anything still being spoken. */
  fun speak(text: String) {
    if (ready) tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "glasses") else pending = text
  }

  fun shutdown() {
    tts.shutdown()
  }
}
