package com.trackguard.karoo

import io.hammerhead.karooext.models.PlayBeepPattern

object Sounds {
    // Three distinct short warning beeps, approximately 0.75 seconds total.
    val warning = PlayBeepPattern(listOf(
        PlayBeepPattern.Tone(2700, 160), PlayBeepPattern.Tone(null, 100),
        PlayBeepPattern.Tone(2700, 160), PlayBeepPattern.Tone(null, 100),
        PlayBeepPattern.Tone(3300, 230)
    ))
    val returned = PlayBeepPattern(listOf(
        PlayBeepPattern.Tone(1800, 130), PlayBeepPattern.Tone(null, 80),
        PlayBeepPattern.Tone(2400, 160)
    ))
}
