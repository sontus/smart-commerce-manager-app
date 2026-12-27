package com.example.core.notifications

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.core.datastore.AppPreferencesRepository
import com.example.core.network.ApiConfig
import com.example.core.security.DeepLinkValidator
import com.example.core.security.SecureTokenStorage
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * WorkManager job that registers the FCM device token with the Laravel 13 backend
 * once authentication and the backend push-registration endpoint are active.
 */
@HiltWorker
class FcmTokenSyncWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val preferencesRepository: AppPreferencesRepository,
    private val tokenStorage: SecureTokenStorage,
    private val apiConfig: ApiConfig,
    private val dashboardApiService: com.example.feature.dashboard.data.remote.DashboardApiService,
    private val safeApiExecutor: com.example.core.network.SafeApiExecutor,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val pendingToken = preferencesRepository.preferencesFlow.first().pendingFcmToken
        if (pendingToken.isNullOrBlank()) return Result.success()
        val authToken = tokenStorage.getToken()
        if (!apiConfig.isConfigured || authToken.isNullOrBlank() || authToken == "scm_stage1_prototype_preview_token") {
            return Result.success()
        }
        val deviceName = "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}".trim()
        val result = safeApiExecutor.execute {
            dashboardApiService.registerDeviceToken(
                com.example.feature.dashboard.data.remote.DeviceTokenRequestDto(
                    token = pendingToken,
                    platform = "android",
                    deviceName = deviceName,
                ),
            )
        }
        return when (result) {
            is com.example.core.common.AppResult.Success -> {
                preferencesRepository.setPendingFcmToken(null)
                Result.success()
            }
            is com.example.core.common.AppResult.Error -> Result.retry()
        }
    }

    companion object {
        const val UNIQUE_WORK_NAME = "scm_fcm_token_sync"

        fun enqueue(context: Context) {
            val request = OneTimeWorkRequestBuilder<FcmTokenSyncWorker>()
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build(),
                )
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                UNIQUE_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request,
            )
        }
    }
}

/**
 * Firebase Cloud Messaging receiver for backend business alerts.
 * Validates incoming deep links before routing and never logs sensitive payloads.
 */
@AndroidEntryPoint
class SmartCommerceMessagingService : FirebaseMessagingService() {

    @Inject
    lateinit var preferencesRepository: AppPreferencesRepository

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        serviceScope.launch {
            preferencesRepository.setPendingFcmToken(token)
            FcmTokenSyncWorker.enqueue(applicationContext)
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val rawLink = message.data["deep_link"]
        serviceScope.launch {
            val activeBusinessId = preferencesRepository.preferencesFlow.first().activeBusinessId
            // Strictly reject cross-tenant or invalid deep-link targets from remote pushes
            val validated = DeepLinkValidator.parseAndValidate(
                rawUri = rawLink,
                activeBusinessId = activeBusinessId,
            )
            if (validated != null) {
                // Stage 8 binds validated notification channels and NotificationManager display.
            }
        }
    }
}
