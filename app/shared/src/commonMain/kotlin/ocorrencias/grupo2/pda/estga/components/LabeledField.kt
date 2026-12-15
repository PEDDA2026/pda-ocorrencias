package ocorrencias.grupo2.pda.estga.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ocorrencias.grupo2.pda.estga.theme.AppTheme
import ocorrencias.grupo2.pda.estga.theme.cor_borda_input
import ocorrencias.grupo2.pda.estga.theme.cor_light_red
import ocorrencias.grupo2.pda.estga.theme.cor_preto
import ocorrencias.grupo2.pda.estga.theme.cor_primaria
import ocorrencias.grupo2.pda.estga.theme.cor_texto_secundario

class LabeledFieldComponent(
    val label: String,
    val value: String,
    val onValueChange: (String) -> Unit,
    override val error: String? = null,
    val placeholder: String? = null,
    val enabled: Boolean = true,
    val readOnly: Boolean = false,
    val singleLine: Boolean = true,
    val maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    val visualTransformation: VisualTransformation = VisualTransformation.None,
    val keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    val trailingIcon: (@Composable () -> Unit)? = null,
    val rotuloInterno: Boolean = false,
) : ValidatableComponent() {

    @Composable
    override fun Render(modifier: Modifier) {
        Column(modifier = modifier.fillMaxWidth()) {
            if (label.isNotBlank() && !rotuloInterno) {
                Text(
                    text = label,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (hasError) cor_light_red else cor_preto,
                )
                Spacer(modifier = Modifier.height(6.dp))
            }

            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.fillMaxWidth(),
                enabled = enabled,
                readOnly = readOnly,
                isError = hasError,
                singleLine = singleLine,
                maxLines = maxLines,
                visualTransformation = visualTransformation,
                keyboardOptions = keyboardOptions,
                trailingIcon = trailingIcon,
                label = if (rotuloInterno && label.isNotBlank()) ({ Text(label) }) else null,
                placeholder = placeholder?.let {
                    {
                        Text(
                            text = it,
                            color = cor_texto_secundario,
                        )
                    }
                },
                shape = if (rotuloInterno) OutlinedTextFieldDefaults.shape else RoundedCornerShape(8.dp),
                colors = if (rotuloInterno) OutlinedTextFieldDefaults.colors() else OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = cor_primaria,
                    unfocusedBorderColor = cor_borda_input,
                    errorBorderColor = cor_light_red,
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White,
                    errorContainerColor = Color.White,
                ),
            )

            RenderError()
        }
    }
}

@Composable
fun LabeledField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    error: String? = null,
    placeholder: String? = null,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    singleLine: Boolean = true,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    trailingIcon: (@Composable () -> Unit)? = null,
    rotuloInterno: Boolean = false,
) = LabeledFieldComponent(
    label = label,
    value = value,
    onValueChange = onValueChange,
    error = error,
    placeholder = placeholder,
    enabled = enabled,
    readOnly = readOnly,
    singleLine = singleLine,
    maxLines = maxLines,
    visualTransformation = visualTransformation,
    keyboardOptions = keyboardOptions,
    trailingIcon = trailingIcon,
    rotuloInterno = rotuloInterno,
).Render(modifier)

@Preview
@Composable
private fun LabeledFieldEmptyPreview() {
    AppTheme {
        Surface(modifier = Modifier.padding(16.dp)) {
            LabeledField(
                label = "Email",
                value = "",
                placeholder = "exemplo@pda.pt",
                onValueChange = {},
            )
        }
    }
}

@Preview
@Composable
private fun LabeledFieldNormalPreview() {
    AppTheme {
        Surface(modifier = Modifier.padding(16.dp)) {
            LabeledField(
                label = "Email",
                value = "cidadao1@pda.pt",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                onValueChange = {},
            )
        }
    }
}

@Preview
@Composable
private fun LabeledFieldErrorPreview() {
    AppTheme {
        Surface(modifier = Modifier.padding(16.dp)) {
            LabeledField(
                label = "Email",
                value = "email-invalido",
                error = "O endereço de email não é válido.",
                onValueChange = {},
            )
        }
    }
}
