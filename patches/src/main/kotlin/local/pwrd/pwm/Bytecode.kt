package local.pwrd.pwm

import app.morphe.patcher.Match
import app.morphe.patcher.Fingerprint
import app.morphe.patcher.util.returnEarly
import app.morphe.patcher.extensions.InstructionExtensions.removeInstructions

internal fun Match.removeMatchedInstructions() {
    val instructions = instructionMatches

    method.removeInstructions(
        instructions.first().index,
        instructions.size,
    )
}

internal fun disableVoidMethods(
    owner: String,
    names: Set<String>,
) {
    val matches = Fingerprint(
        definingClass = owner,
        returnType = "V",
        custom = { method, _ -> method.name in names },
    ).matchAll()

    check(matches.map { it.method.name }.toSet() == names)
    matches.forEach { it.method.returnEarly() }
}
