# ConnectPatternView for Android

[![Maven Central](https://img.shields.io/maven-central/v/com.alimuzaffar.lib/connectpattern?label=Maven%20Central)](https://central.sonatype.com/artifact/com.alimuzaffar.lib/connectpattern)

Dots that the user connects by dragging, like the pattern of a lock screen, to confirm an action,
unlock a screen and so on. For Jetpack Compose and for XML layouts.

![Connecting dots slowly, then with a fast swipe](docs/demo.gif)

- 2, 3, 5 or 9 dots, drawn as circles or as any image.
- Dots animate in and out, from the middle or from the bottom.
- Fast swipes do not skip dots, and a scrolling parent does not take over the gesture.
- Screen reader users connect the dots one by one.
- Works on Android 6.0 (API 23) and later.

## Setup

Add the one that fits your app:

```kotlin
dependencies {
    // For Jetpack Compose
    implementation("com.alimuzaffar.lib:connectpattern-compose:1.0.1")

    // Or for XML layouts
    implementation("com.alimuzaffar.lib:connectpattern:1.0.1")
}
```

AndroidX, Compose and Kotlin are not part of these libraries, they are only listed as dependencies.

## Compose

```kotlin
import com.alimuzaffar.lib.widgets.compose.ConnectPattern
import com.alimuzaffar.lib.widgets.compose.rememberConnectPatternState
import com.alimuzaffar.lib.widgets.connectpattern.core.ConnectPatternAnimation
import com.alimuzaffar.lib.widgets.connectpattern.core.ConnectPatternDots

val state = rememberConnectPatternState(
    dots = ConnectPatternDots.NINE,
    animation = ConnectPatternAnimation.MIDDLE,
    initiallyVisible = false,
)
val scope = rememberCoroutineScope()
LaunchedEffect(state) { state.animateIn() }

ConnectPattern(
    onPatternEntered = { pattern ->
        if (pattern == listOf(0, 1, 2, 5, 8)) scope.launch { state.animateOut() }
    },
    modifier = Modifier.padding(32.dp).size(280.dp),
    state = state,
)
```

`animateIn` and `animateOut` return when the animation has ended. Colors, sizes and an image for the
dots are parameters of `ConnectPattern`.

## XML

```xml
<com.alimuzaffar.lib.widgets.ConnectPatternView
    android:id="@+id/connect"
    android:layout_width="350dp"
    android:layout_height="350dp"
    android:padding="32dp"
    app:connectPatternNumber="nine"
    app:connectPatternAnimationType="middle" />
```

| Attribute | Values | Default |
| --- | --- | --- |
| `connectPatternNumber` | `two`, `three`, `five`, `nine` | `nine` |
| `connectPatternAnimationType` | `none`, `middle`, `bottom` | `middle` |
| `connectPatternCircleColor` | color of the dots | black |
| `connectPatternCircleRadius` | radius of the dots | `14dp` |
| `connectPatternDrawable` | image to draw instead of circles | |
| `connectPatternLineColor` | color of the lines | light gray |
| `connectPatternLineWidth` | width of the lines | `7dp` |

Show and hide the dots with `animateIn()` and `animateOut()`, which also take a delay. Set an
`OnConnectPatternListener` for the results:

```kotlin
view.setOnConnectPatternListener(object : ConnectPatternView.OnConnectPatternListener {
    override fun onPatternEntered(result: ArrayList<Int>) { /* at least two dots */ }
    override fun onPatternAbandoned() { /* one dot, or the gesture was interrupted */ }
    override fun animateInStart() {}
    override fun animateInEnd() {}
    override fun animateOutStart() {}
    override fun animateOutEnd() {}
})
```

## Patterns

A pattern is the list of dots in the order they were connected. Dots have these numbers:

```
0 1 2
3 4 5
6 7 8
```

Two dots are 0 and 2, three are 0, 2 and 4, and five are 0, 2, 4, 6 and 8. The grid is not mirrored
in right to left languages, so that a stored pattern stays the same shape in every language.

If the pattern is a secret:

- The libraries do not log it or put it in the saved state. An unfinished one is lost on rotation.
- They do not store or check it either. Store a salted hash rather than the pattern, and limit the
  number of attempts, as there are few patterns.
- Screen readers say which dot is connected, which others may hear.

With a screen reader, double tapping connects a dot, and double tapping the last one again finishes
the pattern. The texts are the `connect_pattern_*` strings, in English. Define strings with the same
names in your app to translate them. Hardware keyboards are not supported.

## Upgrading from 0.3

- The Maven group and the package have changed: use
  `com.alimuzaffar.lib:connectpattern` and `com.alimuzaffar.lib.widgets.ConnectPatternView`.
- The minimum is now API 23, it was 15. AppCompat is no longer needed.
- Dots that a fast swipe passes are connected, in the order it passes them. The area that connects a
  dot is round, it was square.
- `onPatternAbandoned` is also called when the system or a parent cancels the gesture, when the view
  is disabled during it, or when an animation starts. The view used to keep the unfinished pattern.
- Only the first finger draws. Lifting it ends the pattern.
- The list passed to `onPatternEntered` is yours to keep. It used to be emptied after the call.
- The view no longer changes `isEnabled` itself. It still ignores touches while it animates and
  shortly after a pattern, and `animateIn` and `animateOut` now also work on a disabled view.
- `animateIn` hides the dots until the animation starts. They used to be visible during the delay.
- After `animateOut` the dots stay hidden until `animateIn`, or until you set the visibility to
  `VISIBLE`. They used to come back with the next redraw.
- An `animateIn` or `animateOut` replaces an earlier one that is still waiting for its delay. Delays
  are no longer affected by the animation speed set in the developer options.
- Nothing is called after the view is removed from its window, and a running animation ends there.

## Building

`./gradlew :app:installDebug` installs the demo app, which shows the Compose and the XML version.

`./gradlew test` also saves the frames of each animation to `build/frames` in the modules.
`./gradlew publishToMavenLocal` publishes to your machine, and
`./gradlew publishToMavenCentral` to Maven Central, which needs
[credentials and a signing key](https://vanniktech.github.io/gradle-maven-publish-plugin/central/).

The geometry and motion are in `connectpattern-core`, which both libraries share.

## More widgets

These share a Maven group and can be used together in one app.

- [AnimatedEditText](https://github.com/alphamu/AnimatedEditText): text fields that animate the text as you type.
- [PinEntryEditText](https://github.com/alphamu/PinEntryEditText): a field for PINs and one-time codes.
- [TickTock](https://github.com/alphamu/android-widget-ticktock): a ring that counts down or up.
- [FanMenu](https://github.com/alphamu/android-widget-fanmenu): a menu that opens like a fan.

## License

Created by Magda Myka, maintained by Ali Muzaffar.

Licensed under the [Apache License, Version 2.0](LICENSE).
