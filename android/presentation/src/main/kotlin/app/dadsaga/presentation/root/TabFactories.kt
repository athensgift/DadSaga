package app.dadsaga.presentation.root

import androidx.lifecycle.ViewModelProvider

/**
 * The view models' factories of the four tabs, each made in the root's tabs session (ADR-0098 §2, ADR-0108 §7): one
 * value, so a tab added doesn't add a parameter to [RootRoute].
 *
 * @property home home's (ADR-0098 §2).
 * @property timeline the timeline's (ADR-0105 §5).
 * @property map the map's (ADR-0106 §4).
 * @property settings Settings' (ADR-0108 §7).
 */
class TabFactories(
    val home: ViewModelProvider.Factory,
    val timeline: ViewModelProvider.Factory,
    val map: ViewModelProvider.Factory,
    val settings: ViewModelProvider.Factory,
)
