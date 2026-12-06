package app.dadsaga.presentation.shared

import app.dadsaga.application.GetPhotoUseCase

/** How a screen reads a stored photo, as large as it draws it: the JPEG, decoded where it is drawn (ADR-0103 §9). */
typealias PhotoLoader = GetPhotoUseCase
