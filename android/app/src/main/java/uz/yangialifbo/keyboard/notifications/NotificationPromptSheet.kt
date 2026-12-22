package uz.yangialifbo.keyboard.notifications

import android.content.Context
import android.view.LayoutInflater
import com.google.android.material.bottomsheet.BottomSheetDialog
import uz.yangialifbo.keyboard.databinding.SheetNotificationPromptBinding

/** Our own explanation, shown before the system permission dialog. */
object NotificationPromptSheet {

    fun show(context: Context, onEnable: () -> Unit) {
        val binding = SheetNotificationPromptBinding.inflate(LayoutInflater.from(context))
        val dialog = BottomSheetDialog(context)
        dialog.setContentView(binding.root)
        binding.enableButton.setOnClickListener {
            dialog.dismiss()
            onEnable()
        }
        binding.laterButton.setOnClickListener { dialog.dismiss() }
        dialog.show()
    }
}
