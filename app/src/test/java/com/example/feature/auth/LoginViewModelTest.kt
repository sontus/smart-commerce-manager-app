package com.example.feature.auth

import com.example.core.common.ApiError
import com.example.core.common.AppResult
import com.example.feature.auth.domain.AuthRepository
import com.example.feature.auth.domain.AuthSessionState
import com.example.feature.auth.domain.EmailValidationError
import com.example.feature.auth.domain.UserProfile
import com.example.feature.auth.presentation.LoginViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LoginViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `invalid form prevents submission and reports field validation errors`() = runTest {
        val fakeRepo = FakeAuthRepository()
        val viewModel = LoginViewModel(fakeRepo)

        viewModel.onEmailChanged("bad-email")
        viewModel.onPasswordChanged("123456")
        viewModel.onSignInClicked()

        assertEquals(EmailValidationError.INVALID_FORMAT, viewModel.uiState.value.emailError)
        assertEquals(0, fakeRepo.signInCalls)
    }

    @Test
    fun `server 422 errors bind directly to field errors and clear when edited`() = runTest {
        val fakeRepo = FakeAuthRepository(
            nextSignInResult = AppResult.Error(
                ApiError.Validation(
                    message = "The given data was invalid.",
                    fieldErrors = mapOf("email" to listOf("These credentials do not match our records.")),
                ),
            ),
        )
        val viewModel = LoginViewModel(fakeRepo)

        viewModel.onEmailChanged("owner@shop.com")
        viewModel.onPasswordChanged("password123")
        viewModel.onSignInClicked()
        advanceUntilIdle()

        assertEquals(1, fakeRepo.signInCalls)
        assertEquals(
            listOf("These credentials do not match our records."),
            viewModel.uiState.value.serverFieldErrors["email"],
        )

        viewModel.onEmailChanged("owner2@shop.com")
        assertNull(viewModel.uiState.value.serverFieldErrors["email"])
    }

    @Test
    fun `entering prototype mode invokes repository inspection flow`() = runTest {
        val fakeRepo = FakeAuthRepository()
        val viewModel = LoginViewModel(fakeRepo)

        viewModel.onEnterPrototypeMode()
        advanceUntilIdle()

        assertTrue(fakeRepo.prototypeEntered)
    }

    private class FakeAuthRepository(
        private val nextSignInResult: AppResult<UserProfile> = AppResult.Error(ApiError.BackendNotConfigured()),
    ) : AuthRepository {
        private val _session = MutableStateFlow<AuthSessionState>(AuthSessionState.Unauthenticated())
        override val sessionState: StateFlow<AuthSessionState> = _session
        override val isBackendConfigured: Boolean = false
        var signInCalls = 0
        var prototypeEntered = false

        override suspend fun restoreSession() = Unit

        override suspend fun signIn(email: String, password: String): AppResult<UserProfile> {
            signInCalls++
            return nextSignInResult
        }

        override suspend fun enterPrototypeInspectionSession() {
            prototypeEntered = true
        }

        override suspend fun signOut() = Unit
        override suspend fun handleSessionExpired() = Unit
        override suspend fun refreshProfile(): AppResult<UserProfile> =
            AppResult.Error(ApiError.BackendNotConfigured())
    }
}
