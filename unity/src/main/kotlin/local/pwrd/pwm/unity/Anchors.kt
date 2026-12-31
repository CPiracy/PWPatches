package local.pwrd.pwm.unity

object Anchor {
    const val LEFT = 0f
    const val RIGHT = 1f
    const val BOTTOM = 0f
    const val TOP = 1f
    const val CENTER = 0.5f

    const val ON_UPDATE = 1
}

fun AnchorPoint.bind(node: GameObject, edge: Float, offset: Int) {
    target.pointTo(node.transform)
    relative = edge
    absolute = offset
}
