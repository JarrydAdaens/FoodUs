package com.maksimowiczm.foodyou.app.ui.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.maksimowiczm.foodyou.notification.domain.AppNotificationRepository
import kotlinx.coroutines.launch

internal class NotificationsViewModel(private val repository: AppNotificationRepository) :
    ViewModel() {

    fun notifications(includeDismissed: Boolean) = repository.observe(includeDismissed)

    fun onDismiss(id: Long) {
        viewModelScope.launch { repository.dismiss(id) }
    }

    fun onDismissAll() {
        viewModelScope.launch { repository.dismissAll() }
    }
}
