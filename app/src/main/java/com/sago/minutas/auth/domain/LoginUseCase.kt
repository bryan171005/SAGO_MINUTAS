package com.sago.minutas.auth.domain

import android.app.Activity
import com.sago.minutas.auth.data.FirebaseAuthDataSource
import com.sago.minutas.auth.data.GoogleSignInCancelledException
import com.sago.minutas.auth.data.GoogleSignInConfigException
import com.sago.minutas.auth.data.GoogleSignInDataSource
import com.sago.minutas.core.network.ApiResult
import javax.inject.Inject

class LoginUseCase @Inject constructor(
    private val googleSignInDataSource: GoogleSignInDataSource,
    private val firebaseAuthDataSource: FirebaseAuthDataSource,
    private val authRepository: AuthRepository,
) {
    suspend operator fun invoke(actividad: Activity): LoginResult {
        val googleCredential = try {
            googleSignInDataSource.signIn(actividad)
        } catch (_: GoogleSignInCancelledException) {
            return LoginResult.Cancelled
        } catch (error: GoogleSignInConfigException) {
            return LoginResult.Error(
                code = "CONFIG_GOOGLE",
                message = error.message.orEmpty(),
            )
        } catch (error: Exception) {
            return LoginResult.Error(
                code = "GOOGLE_ERROR",
                message = error.message.orEmpty(),
            )
        }

        val firebaseIdToken = try {
            firebaseAuthDataSource.signInWithGoogle(googleCredential.idToken)
        } catch (error: Exception) {
            return LoginResult.Error(
                code = "FIREBASE_ERROR",
                message = error.message.orEmpty(),
            )
        }

        return when (val result = authRepository.login(firebaseIdToken)) {
            is ApiResult.Success -> LoginResult.Success(result.data)
            ApiResult.NetworkError -> LoginResult.NetworkError
            is ApiResult.HttpError -> LoginResult.Error(result.code, result.message)
            is ApiResult.UnknownError -> LoginResult.Error(
                code = "UNKNOWN",
                message = result.throwable.message.orEmpty(),
            )
        }
    }
}
