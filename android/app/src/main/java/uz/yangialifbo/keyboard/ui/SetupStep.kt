package uz.yangialifbo.keyboard.ui

import androidx.annotation.StringRes

/**
 * One row of the setup guide. Plain data so the card can be rebuilt from the current
 * system state on every `onResume` without the view knowing what a step means.
 */
data class SetupStep(
    @param:StringRes val titleRes: Int,
    @param:StringRes val bodyRes: Int,
    @param:StringRes val actionRes: Int,
    val isDone: Boolean,
    val action: () -> Unit,
)
