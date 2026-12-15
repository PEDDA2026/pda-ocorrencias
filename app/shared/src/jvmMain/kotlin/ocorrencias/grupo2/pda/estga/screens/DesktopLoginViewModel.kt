package ocorrencias.grupo2.pda.estga.screens

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class DesktopLoginViewModel(
    private val onLoginSuccess: () -> Unit = {}
) : ViewModel(){
    private val _email = MutableStateFlow("")
    val email: StateFlow<String> = _email.asStateFlow()

    private val _password = MutableStateFlow("")
    val password: StateFlow<String> = _password.asStateFlow()

    fun onEmailChanged(newEmail: String){
        _email.value = newEmail
    }

    fun onPasswordChanged(newPassword: String){
        _password.value = newPassword
    }

    fun onLoginClicked(){
        onLoginSuccess.invoke()
    }

    fun onLogoutClicked(){
        //falta implementar a logica ;)
    }
}