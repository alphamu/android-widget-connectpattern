package com.alimuzaffar.lib.widgets.connectpattern.core

/** How the dots come in and go out. */
public enum class ConnectPatternAnimation {
    /** Dots appear and disappear without animating. */
    NONE,

    /** Dots spread out from the middle, and go back there one after the other. */
    MIDDLE,

    /** Dots slide in from the bottom edge, and back out. */
    BOTTOM,
}
