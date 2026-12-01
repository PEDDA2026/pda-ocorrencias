package ocorrencias.grupo2.pda.estga.screens

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class CreateAccountViewModel : ViewModel(){
    private val _nome = MutableStateFlow<String>("")
    val nome: StateFlow<String> = _nome.asStateFlow()
    private val _email = MutableStateFlow<String>("")
    val email: StateFlow<String> = _email.asStateFlow()
    private val _password = MutableStateFlow<String>("")
    val password: StateFlow<String> = _password.asStateFlow()
    private val _confirmaPassword = MutableStateFlow<String>("")
    val confirmaPassword: StateFlow<String> = _confirmaPassword.asStateFlow()

    fun onNomeChanged(newNome: String){
        _nome.value = newNome
    }

    fun onEmailChanged(newEmail: String){
        _email.value = newEmail
    }

    fun onPasswordChanged(newPassword: String){
        _password.value = newPassword
    }

    fun onConfirmaPasswordChanged(newConfirmaPassword: String){
        _confirmaPassword.value = newConfirmaPassword
    }

    //Logica the tentativa de ligação
    fun onCriarContaClicked(){
        //;)
    }

    fun onEntrarClicked(){
        //para implementar
    }

    fun onContinuarVisitanteClicked(){
        //para implementar ;)
    }

}