package com.sago.minutas.minutas.ui.form

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.sago.minutas.R
import com.sago.minutas.clientes.ui.ClienteDropdown
import com.sago.minutas.clientes.ui.ClienteListViewModel
import com.sago.minutas.core.ui.mensajeError
import com.sago.minutas.core.ui.rememberCamaraLauncher
import com.sago.minutas.core.ui.rememberGaleriaLauncher
import com.sago.minutas.minutas.domain.Minuta
import com.sago.minutas.minutas.domain.OrigenFoto
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ============================================================================
// PALETA CORPORATIVA SAGO (EXTRAÍDA DE PantallaDiseñoSAGO)
// ============================================================================
private val SagoFondo = Color(0xFFF8F9FA)
private val SagoOscuro = Color(0xFF1E2225)
private val SagoRojo = Color(0xFFE21C24)
private val SagoGuindaBoton = Color(0xFF8B141A)
private val SagoGrisPizarra = Color(0xFF5D6367)
private val SagoGrisSuave = Color(0xFF9EA3A6)
private val SagoTarjetaOperador = Color(0xFFE9ECEF)

/**
 * Formulario de creación de minutas adaptado con la interfaz visual corporativa SAGO
 * (`PantallaDiseñoSAGO`) sobre la arquitectura MVVM/Hilt y persistencia offline de Hugo.
 *
 * - **Autocaptura de fecha y hora:** Obtiene automáticamente la fecha (`yyyy-MM-dd`) y hora (`HH:mm`)
 *   del sistema al abrir y al guardar la minuta, sin requerir captura manual.
 * - **Operador Activo:** Toma automáticamente el vendedor de [vendedorSugerido] o de sesión,
 *   mostrando la tarjeta institucional `#E9ECEF` (y permitiendo editarlo si viene vacío).
 * - **Evidencia fotográfica:** Tarjeta oscura `#1E2225` con vista previa y botones gris pizarra `#5D6367`
 *   conectados al almacenamiento comprimido offline de Hugo (`OrigenFoto`).
 * - **Geolocalización manual:** Tarjeta blanca con captura GPS bajo demanda mediante botón rojo `#E21C24`
 *   conectado a [MinutaFormViewModel.capturarUbicacion].
 */
@Composable
fun MinutaFormScreen(
    onMinutaCreada: (Minuta) -> Unit,
    onVolver: () -> Unit,
    vendedorSugerido: String? = null,
    viewModel: MinutaFormViewModel = hiltViewModel(),
    clienteViewModel: ClienteListViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val contexto = LocalContext.current

    // Recupera el operador activo desde vendedorSugerido (Hilt/Auth) o SharedPreferences como respaldo
    val vendedorInicial = remember(vendedorSugerido) {
        if (!vendedorSugerido.isNullOrBlank()) {
            vendedorSugerido
        } else {
            val prefs = contexto.getSharedPreferences("SAGO_PREFS", Context.MODE_PRIVATE)
            prefs.getString("usuario_activo", "").orEmpty()
        }
    }

    // Autocaptura automática de fecha y hora del sistema
    val fechaAuto = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    val horaAuto = remember { SimpleDateFormat("HH:mm", Locale.US).format(Date()) }

    // Estados del formulario conectados al contrato de Hugo
    var clienteId by remember { mutableStateOf("") }
    var clienteNombre by remember { mutableStateOf("") }
    var vendedor by remember(vendedorInicial) { mutableStateOf(vendedorInicial) }
    var notasDelDia by remember { mutableStateOf("") }

    // Estados de actividades
    var actTalachear by remember { mutableStateOf(false) }
    var actSemaforear by remember { mutableStateOf(false) }
    var actRecolectarDesecho by remember { mutableStateOf(false) }
    var actRecolectarRenovado by remember { mutableStateOf(false) }

    // Evidencia fotográfica (cámara nativa de alta calidad o galería de Hugo)
    var fotoGaleria by remember { mutableStateOf<Uri?>(null) }
    var fotoCamara by remember { mutableStateOf<File?>(null) }

    val lanzarCamara = rememberCamaraLauncher { archivo ->
        fotoCamara = archivo
        fotoGaleria = null
    }
    val lanzarGaleria = rememberGaleriaLauncher { uri ->
        fotoGaleria = uri
        fotoCamara = null
    }
    val modeloFoto: Any? = fotoGaleria ?: fotoCamara

    // Gestión de permisos y captura GPS manual mediante botón
    var permisoUbicacionDenegado by remember { mutableStateOf(false) }
    val lanzarPermisoUbicacion = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { permisos ->
        val concedido = permisos[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permisos[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        permisoUbicacionDenegado = !concedido
        if (concedido) {
            viewModel.capturarUbicacion()
        } else {
            Toast.makeText(contexto, "Permiso de ubicación denegado", Toast.LENGTH_SHORT).show()
        }
    }

    val solicitarUbicacion: () -> Unit = {
        val fino = ContextCompat.checkSelfPermission(contexto, Manifest.permission.ACCESS_FINE_LOCATION)
        val grueso = ContextCompat.checkSelfPermission(contexto, Manifest.permission.ACCESS_COARSE_LOCATION)
        if (fino == PackageManager.PERMISSION_GRANTED || grueso == PackageManager.PERMISSION_GRANTED) {
            permisoUbicacionDenegado = false
            viewModel.capturarUbicacion()
        } else {
            lanzarPermisoUbicacion.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ),
            )
        }
    }

    // Notificación y navegación automática cuando Room confirma el guardado
    LaunchedEffect(state.minutaCreada) {
        state.minutaCreada?.let { minuta ->
            Toast.makeText(contexto, "Minuta enviada con éxito", Toast.LENGTH_SHORT).show()
            onMinutaCreada(minuta)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SagoFondo)
            .padding(20.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // ====================================================================
        // ENCABEZADO SAGO (TU DISEÑO ORIGINAL + BOTÓN VOLVER)
        // ====================================================================
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onVolver) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.minuta_boton_volver),
                    tint = SagoOscuro,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "SAGO",
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Black,
                    color = SagoOscuro,
                )
                Text(
                    text = "Control de Minutas de Actividades",
                    fontSize = 14.sp,
                    color = SagoGrisPizarra,
                    fontWeight = FontWeight.Medium,
                )
            }
        }

        HorizontalDivider(color = SagoGrisSuave.copy(alpha = 0.3f), thickness = 1.dp)

        // ====================================================================
        // TARJETA DE OPERADOR ACTIVO Y FECHA/HORA AUTOMÁTICA
        // ====================================================================
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = SagoTarjetaOperador),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "Operador Activo:",
                            fontSize = 12.sp,
                            color = SagoGrisPizarra,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = vendedor.ifBlank { "Sin asignar" },
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SagoOscuro,
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "Fecha y Hora (Auto)",
                            fontSize = 11.sp,
                            color = SagoGrisPizarra,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "$fechaAuto • $horaAuto",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SagoOscuro,
                        )
                    }
                }

                // Si la sesión no traía nombre de vendedor, permite capturarlo sin bloquear el flujo
                if (vendedorInicial.isBlank()) {
                    OutlinedTextField(
                        value = vendedor,
                        onValueChange = { vendedor = it },
                        label = { Text(text = stringResource(R.string.minuta_campo_vendedor)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = SagoRojo,
                            focusedLabelColor = SagoRojo,
                            unfocusedBorderColor = SagoGrisPizarra,
                        ),
                    )
                }
            }
        }

        // ====================================================================
        // SELECTOR DINÁMICO DE CLIENTES (CONECTADO AL REPOSITORIO DE HUGO)
        // ====================================================================
        ClienteDropdown(
            onClienteSeleccionado = { id, nombre ->
                clienteId = id
                clienteNombre = nombre
            },
            clienteSeleccionado = if (clienteId.isNotEmpty()) clienteId else null,
            viewModel = clienteViewModel,
        )

        // ====================================================================
        // SECCIÓN: ACTIVIDADES REALIZADAS (TU DISEÑO EN TARJETA BLANCA)
        // ====================================================================
        Text(
            text = "Actividades Realizadas",
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = SagoOscuro,
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.White, shape = MaterialTheme.shapes.small)
                .padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            FilaActividadSago(
                texto = stringResource(R.string.minuta_actividad_talachear),
                marcada = actTalachear,
                habilitado = !state.isLoading,
                onMarcar = { actTalachear = it },
            )
            FilaActividadSago(
                texto = stringResource(R.string.minuta_actividad_semaforear),
                marcada = actSemaforear,
                habilitado = !state.isLoading,
                onMarcar = { actSemaforear = it },
            )
            FilaActividadSago(
                texto = stringResource(R.string.minuta_actividad_recolectar_desecho),
                marcada = actRecolectarDesecho,
                habilitado = !state.isLoading,
                onMarcar = { actRecolectarDesecho = it },
            )
            FilaActividadSago(
                texto = stringResource(R.string.minuta_actividad_recolectar_renovado),
                marcada = actRecolectarRenovado,
                habilitado = !state.isLoading,
                onMarcar = { actRecolectarRenovado = it },
            )
        }

        // ====================================================================
        // DETALLES ADICIONALES (MINUTA)
        // ====================================================================
        OutlinedTextField(
            value = notasDelDia,
            onValueChange = { notasDelDia = it },
            label = { Text("Detalles Adicionales (Minuta)") },
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp),
            maxLines = 5,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = SagoRojo,
                focusedLabelColor = SagoRojo,
                unfocusedBorderColor = SagoGrisPizarra,
            ),
            enabled = !state.isLoading,
        )

        // ====================================================================
        // TARJETA OSCURA DE EVIDENCIA FOTOGRÁFICA (#1E2225)
        // ====================================================================
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = SagoOscuro),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "Evidencia Fotográfica",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                )
                Spacer(modifier = Modifier.height(12.dp))

                if (modeloFoto != null) {
                    AsyncImage(
                        model = modeloFoto,
                        contentDescription = stringResource(R.string.minuta_foto),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.Black),
                        contentScale = ContentScale.Crop,
                    )
                } else {
                    Text(
                        text = "Ninguna fotografía capturada",
                        color = SagoGrisSuave,
                        fontSize = 12.sp,
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = lanzarCamara,
                        colors = ButtonDefaults.buttonColors(containerColor = SagoGrisPizarra),
                        enabled = !state.isLoading,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = if (modeloFoto != null) "Cambiar Foto" else "Tomar Foto",
                            color = Color.White,
                        )
                    }
                    OutlinedButton(
                        onClick = lanzarGaleria,
                        border = BorderStroke(1.dp, SagoGrisSuave),
                        enabled = !state.isLoading,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = stringResource(R.string.minuta_elegir_galeria),
                            color = Color.White,
                        )
                    }
                }
            }
        }

        // ====================================================================
        // TARJETA BLANCA DE GEOLOCALIZACIÓN GPS (MANUAL POR BOTÓN)
        // ====================================================================
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Color.White),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "Ubicación de la Visita (GPS)",
                    color = SagoOscuro,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                )
                Spacer(modifier = Modifier.height(6.dp))

                val ubicacion = state.ubicacion
                Text(
                    text = if (ubicacion != null) {
                        val dir = ubicacion.texto?.takeIf { it.isNotBlank() } ?: "Ubicación registrada"
                        "📍 $dir\n(${String.format(Locale.US, "%.5f", ubicacion.latitud)}, ${String.format(Locale.US, "%.5f", ubicacion.longitud)})"
                    } else {
                        "Sin ubicación capturada"
                    },
                    color = if (ubicacion != null) SagoOscuro else SagoGrisPizarra,
                    fontSize = 13.sp,
                )

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedButton(
                    onClick = solicitarUbicacion,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !state.isLoading && !state.capturandoUbicacion,
                ) {
                    if (state.capturandoUbicacion) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = SagoRojo,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Obteniendo GPS...", color = SagoOscuro)
                    } else {
                        Text(
                            text = if (ubicacion != null) "Actualizar Ubicación" else "Capturar Ubicación Actual",
                            color = SagoRojo,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                if (ubicacion != null && !state.capturandoUbicacion) {
                    TextButton(onClick = { viewModel.limpiarUbicacion() }) {
                        Text(
                            text = stringResource(R.string.minuta_ubicacion_quitar),
                            color = SagoGrisPizarra,
                            fontSize = 12.sp,
                        )
                    }
                }

                if (permisoUbicacionDenegado || state.errorUbicacion != null) {
                    Text(
                        text = stringResource(R.string.minuta_ubicacion_error),
                        color = SagoRojo,
                        fontSize = 12.sp,
                    )
                }
            }
        }

        // Mensaje de error de guardado en Room si llegara a ocurrir
        state.error?.let { errorKey ->
            Text(
                text = stringResource(R.string.error_al_crear_minuta, mensajeError(errorKey)),
                style = MaterialTheme.typography.bodyMedium,
                color = SagoRojo,
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        // ====================================================================
        // BOTÓN PRINCIPAL GUINDA SAGO (#8B141A) CONECTADO AL BACKEND DE HUGO
        // ====================================================================
        Button(
            onClick = {
                if (clienteId.isBlank()) {
                    Toast.makeText(contexto, "Por favor selecciona el Cliente", Toast.LENGTH_SHORT).show()
                    return@Button
                }
                if (vendedor.isBlank()) {
                    Toast.makeText(contexto, "Por favor ingresa el nombre del vendedor", Toast.LENGTH_SHORT).show()
                    return@Button
                }

                // Captura el instante exacto de envío para fecha y hora
                val ahora = Date()
                val fechaEnvio = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(ahora)
                val horaEnvio = SimpleDateFormat("HH:mm", Locale.US).format(ahora)

                viewModel.crearMinuta(
                    cliente = clienteNombre,
                    clienteId = clienteId.takeIf { it.isNotBlank() },
                    vendedor = vendedor.trim(),
                    fecha = fechaEnvio,
                    hora = horaEnvio,
                    detalles = notasDelDia.trim(),
                    talachear = actTalachear,
                    semaforear = actSemaforear,
                    recolectarDesecho = actRecolectarDesecho,
                    recolectarRenovado = actRecolectarRenovado,
                    foto = fotoGaleria?.let(OrigenFoto::Galeria)
                        ?: fotoCamara?.let(OrigenFoto::Archivo),
                    ubicacion = state.ubicacion,
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            colors = ButtonDefaults.buttonColors(containerColor = SagoGuindaBoton),
            enabled = !state.isLoading,
        ) {
            if (state.isLoading) {
                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
            } else {
                Text(
                    text = "Guardar y Enviar Minuta",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
            }
        }
    }
}

/**
 * Fila seleccionable para cada actividad con el estilo visual SAGO (`#E21C24` y `#1E2225`).
 */
@Composable
private fun FilaActividadSago(
    texto: String,
    marcada: Boolean,
    habilitado: Boolean,
    onMarcar: (Boolean) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(
                value = marcada,
                enabled = habilitado,
                onValueChange = onMarcar,
                role = Role.Checkbox,
            ),
    ) {
        Checkbox(
            checked = marcada,
            onCheckedChange = null,
            colors = CheckboxDefaults.colors(checkedColor = SagoRojo),
        )
        Text(
            text = texto,
            color = SagoOscuro,
            fontSize = 15.sp,
        )
    }
}
