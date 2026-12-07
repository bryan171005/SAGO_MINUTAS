package com.sago.minutas.clientes.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sago.minutas.R
import com.sago.minutas.clientes.domain.Cliente

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClienteDropdown(
    onClienteSeleccionado: (clienteId: String, clienteNombre: String) -> Unit,
    clienteSeleccionado: String? = null,
    viewModel: ClienteListViewModel,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var expanded by remember { mutableStateOf(false) }
    var selected by remember(clienteSeleccionado) { mutableStateOf(clienteSeleccionado ?: "") }

    LaunchedEffect(Unit) {
        viewModel.cargarClientes()
    }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = Modifier.fillMaxWidth(),
    ) {
        OutlinedTextField(
            value = if (selected.isNotEmpty()) {
                state.items.firstOrNull { it.id == selected }?.nombre ?: stringResource(R.string.cliente_seleccionar)
            } else {
                stringResource(R.string.cliente_seleccionar)
            },
            onValueChange = {},
            readOnly = true,
            label = { Text(text = stringResource(R.string.cliente_label)) },
            trailingIcon = {
                TextButton(onClick = { expanded = !expanded }) {
                    Text(text = if (expanded) "▲" else "▼")
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
        )

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            state.items.forEach { cliente: Cliente ->
                DropdownMenuItem(
                    text = { Text(text = cliente.nombre) },
                    onClick = {
                        selected = cliente.id
                        expanded = false
                        onClienteSeleccionado(cliente.id, cliente.nombre)
                    },
                )
            }
        }
    }
}
