package ocorrencias.grupo2.pda.estga.presentation.contas

internal object AccountValidation {
    private val EMAIL_REGEX =
        Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    const val MAX_NAME_LENGTH = 100
    const val MAX_EMAIL_LENGTH = 254
    const val MIN_PASSWORD_LENGTH = 8
    const val MAX_PASSWORD_BYTES = 72

    fun validateName(name: String): String? {
        if (name.isEmpty()) return "O nome é obrigatório."
        if (name.length > MAX_NAME_LENGTH) {
            return "O nome não pode exceder $MAX_NAME_LENGTH caracteres."
        }
        return null
    }

    fun validateEmail(email: String): String? {
        if (email.isEmpty()) return "O email é obrigatório."
        if (email.length > MAX_EMAIL_LENGTH || !EMAIL_REGEX.matches(email)) {
            return "Introduz um endereço de email válido."
        }
        return null
    }

    fun validateNewPassword(password: String): String? {
        if (password.isEmpty()) return "A password é obrigatória."
        if (password.length < MIN_PASSWORD_LENGTH) {
            return "A password deve ter pelo menos $MIN_PASSWORD_LENGTH caracteres."
        }
        if (password.encodeToByteArray().size > MAX_PASSWORD_BYTES) {
            return "A password não pode exceder $MAX_PASSWORD_BYTES bytes."
        }
        return null
    }

    fun validatePasswordConfirmation(password: String, confirmPassword: String): String? {
        if (confirmPassword.isEmpty()) return "Confirma a password."
        if (password != confirmPassword) {
            return "A confirmação da password não coincide."
        }
        return null
    }

    fun validateProfile(name: String, email: String): String? {
        if (name.isEmpty()) return "O nome é obrigatório."
        if (name.length > MAX_NAME_LENGTH) {
            return "O nome não pode exceder $MAX_NAME_LENGTH caracteres."
        }
        if (email.isEmpty() || email.length > MAX_EMAIL_LENGTH || !EMAIL_REGEX.matches(email)) {
            return "Introduz um endereço de email válido."
        }
        return null
    }

    fun validatePasswordChange(
        currentPassword: String,
        newPassword: String,
        confirmPassword: String,
    ): String? {
        if (currentPassword.isEmpty()) {
            return "Indica a password atual para alterar a password."
        }
        if (newPassword.isEmpty()) {
            return "Indica a nova password."
        }
        if (newPassword.length < MIN_PASSWORD_LENGTH) {
            return "A nova password deve ter pelo menos $MIN_PASSWORD_LENGTH caracteres."
        }
        if (newPassword.encodeToByteArray().size > MAX_PASSWORD_BYTES) {
            return "A nova password não pode exceder $MAX_PASSWORD_BYTES bytes."
        }
        if (newPassword != confirmPassword) {
            return "A confirmação da password não coincide."
        }
        return null
    }
}
