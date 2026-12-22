package uz.yangialifbo.keyboard.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.transition.AutoTransition
import androidx.transition.TransitionManager
import uz.yangialifbo.keyboard.R
import uz.yangialifbo.keyboard.databinding.ItemSetupStepBinding
import uz.yangialifbo.keyboard.databinding.ViewStatusBinding

/**
 * The card at the top of the screen. It answers one question — "can I type with this
 * yet?" — and shows the steps only while the answer is no.
 */
object SetupStatusBinder {

    /**
     * @param ready true when the keyboard is both enabled and selected; the steps then
     *   collapse behind a single confirmation line.
     */
    fun bind(binding: ViewStatusBinding, ready: Boolean, steps: List<SetupStep>) {
        TransitionManager.beginDelayedTransition(binding.root as ViewGroup, AutoTransition())
        binding.statusIcon.visibility = if (ready) View.VISIBLE else View.GONE
        binding.statusTitle.setText(if (ready) R.string.status_ready_title else R.string.status_setup_title)
        binding.statusBody.setText(if (ready) R.string.status_ready_body else R.string.home_subtitle)
        binding.statusBody.visibility = if (ready) View.VISIBLE else View.GONE
        binding.stepContainer.visibility = if (ready) View.GONE else View.VISIBLE
        if (ready) {
            binding.stepContainer.removeAllViews()
            return
        }
        renderSteps(binding, steps)
    }

    private fun renderSteps(binding: ViewStatusBinding, steps: List<SetupStep>) {
        binding.stepContainer.removeAllViews()
        val inflater = LayoutInflater.from(binding.root.context)
        steps.forEachIndexed { index, step ->
            val row = ItemSetupStepBinding.inflate(inflater, binding.stepContainer, false)
            row.stepNumber.text = (index + 1).toString()
            row.stepNumber.visibility = if (step.isDone) View.INVISIBLE else View.VISIBLE
            row.stepDone.visibility = if (step.isDone) View.VISIBLE else View.GONE
            row.stepTitle.setText(step.titleRes)
            row.stepBody.setText(step.bodyRes)
            row.stepAction.setText(step.actionRes)
            row.stepAction.isEnabled = !step.isDone
            row.stepAction.setOnClickListener { step.action() }
            binding.stepContainer.addView(row.root)
        }
    }
}
