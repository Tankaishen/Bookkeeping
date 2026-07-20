package com.bookkeeping.app.domain.usecase

import com.bookkeeping.app.domain.model.AppError
import com.bookkeeping.app.domain.model.Result
import com.bookkeeping.app.domain.repository.AuthRepository
import com.bookkeeping.app.domain.usecase.auth.LoginUseCase
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class LoginUseCaseTest {

    private lateinit var authRepository: AuthRepository
    private lateinit var loginUseCase: LoginUseCase

    @BeforeEach
    fun setup() {
        authRepository = mockk()
        loginUseCase = LoginUseCase(authRepository)
    }

    @Test
    fun `login with blank username returns error`() = runTest {
        val result = loginUseCase("", "password")
        assertTrue(result is Result.Error)
        val error = (result as Result.Error).error
        assertTrue(error is AppError.ApiError)
        assertEquals("用户名不能为空", (error as AppError.ApiError).message)
    }

    @Test
    fun `login with blank password returns error`() = runTest {
        val result = loginUseCase("user", "")
        assertTrue(result is Result.Error)
    }

    @Test
    fun `login success returns Success`() = runTest {
        coEvery { authRepository.login("user", "pass") } returns Result.Success(Unit)
        val result = loginUseCase("user", "pass")
        assertTrue(result is Result.Success)
    }

    @Test
    fun `login failure propagates error`() = runTest {
        coEvery { authRepository.login("user", "wrong") } returns
            Result.Error(AppError.ApiError(400, "用户名或密码错误"))
        val result = loginUseCase("user", "wrong")
        assertTrue(result is Result.Error)
    }
}
