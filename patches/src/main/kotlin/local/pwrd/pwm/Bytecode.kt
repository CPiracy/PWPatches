package local.pwrd.pwm

import app.morphe.patcher.Match
import app.morphe.patcher.extensions.InstructionExtensions.removeInstructions

internal fun Match.removeMatchedInstructions() {
    val instructions = instructionMatches

    method.removeInstructions(
        instructions.first().index,
        instructions.size,
    )
}
