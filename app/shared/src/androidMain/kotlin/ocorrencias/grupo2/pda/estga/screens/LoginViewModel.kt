package ocorrencias.grupo2.pda.estga.screens

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class LoginViewModel : ViewModel(){
    private val _email = MutableStateFlow<String>("")
    val email: StateFlow<String> = _email.asStateFlow()

    private val _password = MutableStateFlow<String>("")
    val password: StateFlow<String> = _password.asStateFlow()

    fun onEmailChanged(newEmail: String){
        _email.value = newEmail
    }

    fun onPasswordChanged(newPassword: String){
        _password.value = newPassword
    }

    //Logica the tentativa de ligação
    fun onLoginClicked(){
        //Aqui vai ter de fazer ligação ao server que vai verificar na base de dados
    }

    fun onCriarContaClicked(){


    }



    //falta criar os metodos para as outros botoes :)



}