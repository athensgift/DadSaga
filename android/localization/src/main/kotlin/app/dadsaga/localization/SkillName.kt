package app.dadsaga.localization

import app.dadsaga.domain.Skill

/** The skill's name, e.g. "Care": iOS's `Strings.skill`, for the app's screens and the widget alike (ADR-0114 §2). */
fun skillName(skill: Skill): LocalizedText =
    when (skill) {
        Skill.CARE -> Strings.care
        Skill.PLAY -> Strings.play
        Skill.PATIENCE -> Strings.patience
        Skill.RESILIENCE -> Strings.resilience
    }
