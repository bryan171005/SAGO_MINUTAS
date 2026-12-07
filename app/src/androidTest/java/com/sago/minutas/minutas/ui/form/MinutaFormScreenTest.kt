package com.sago.minutas.minutas.ui.form

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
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
// PALETA DE COLORES CORPORATIVA SAGO
// ============================================================================

/** Gris oscuro institucional para encabezados y botones secundarios de alto contraste. */
private val SagoDark = Color(0xFF1E2225)

/** Rojo corporativo SAGO para acciones principales, acentos de enfoque y alertas. */
private val SagoRed = Color(0xFFE21C24)

/** Gris pizarra para textos secundarios, etiquetas y bordes inactivos. */
private val SagoSlate = Color(0xFF5D6367)

/** Fondo neutro claro de la pantalla para resaltar las tarjetas blancas. */
private val SagoBg = Color(0xFFF8F9FA)

/**
 * Pantalla de creación de minutas comerciales con identidad visual SAGO.
 *
 * Integra la arquitectura MVVM/Hilt existente ([MinutaFormViewModel] y [ClienteListViewModel])
 * garantizando compatibilidad total con la persistencia local en Room, sincronización offline
 * en segundo plano, carga de evidencia fotográfica y pruebas instrumentadas de UI.
 *
 * Funcionalidades principales:
 * - **Autocaptura temporal:** Inicializa automáticamente la fecha (`yyyy-MM-dd`) y la hora (`HH:mm`)
 *   del sistema al abrir el formulario, permitiendo edición manual o actualización instantánea.
 * - **Captura de GPS bajo demanda:** Solicita permisos en tiempo de ejecución y obtiene un punto
 *   único de ubicación únicamente cuando el usuario presiona el botón de captura.
 * - **Evidencia fotográfica:** Permite tomar fotografía directa con cámara o seleccionar desde galería.
 *
 * @param onMinutaCreada Callback ejecutado en cuanto la minuta se persiste en Room, recibiendo la [Minuta] creada.
 * @param onVolver Callback para regresar a la pantalla anterior (listado de minutas).
 * @param vendedorSugerido Nombre del vendedor autenticado para prellenar el campo correspondiente (opcional).
 * @param viewModel ViewModel encargado de validar, guardar en Room, adjuntar foto y capturar ubicación.
 * @param clienteViewModel ViewModel que provee el catálogo activo de clientes para [ClienteDropdown].
 */
@Composable
fun MinutaFormScreen(
    onMinutaCreada: (Minuta) -> Unit,
    onVolver: () -> Unit,
    vendedorSugerido: String? = null,
    viewModel: MinutaFormViewModel = hiltViewModel(),
    clienteViewModel: ClienteListViewModel = hiltViewModel(),
) {
    // Observa el estado reactivo del formulario (carga, errores, ubicación y minuta creada)
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    // ------------------------------------------------------------------------
    // 1. AUTOCAPTURA INICIAL DE FECHA Y HORA DEL SISTEMA
    // Se calculan una sola vez al montar el Composable en formato ISO/24h
    // compatible con el contrato del backend y las pruebas de UI.
    // ------------------------------------------------------------------------
    val fechaActual = remember {
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }
    val horaActual = remember {
        SimpleDateFormat("HH:mm", Locale.US).format(Date())
    }

    // ------------------------------------------------------------------------
    // 2. ESTADOS LOCALES DEL FORMULARIO
    // ------------------------------------------------------------------------
    var clienteId by remember { mutableStateOf("") }
    var clienteNombre by remember { mutableStateOf("") }
    var vendedor by remember(vendedorSugerido) { mutableStateOf(vendedorSugerido.orEmpty()) }
    var fecha by remember { mutableStateOf(fechaActual) }
    var hora by remember { mutableStateOf(horaActual) }
    var detalles by remember { mutableStateOf("") }

    // Banderas booleanas de las actividades operativas realizadas en la visita
    var talachear by remember { mutableStateOf(false) }
    var semaforear by remember { mutableStateOf(false) }
    var recolectarDesecho by remember { mutableStateOf(false) }
    var recolectarRenovado by remember { mutableStateOf(false) }

    // Estado mutuamente excluyente para la evidencia fotográfica (cámara o galería)
    var fotoGaleria by remember { mutableStateOf<Uri?>(null) }
    var fotoCamara by remember { mutableStateOf<File?>(null) }

    // Launchers nativos encapsulados para captura con cámara y selección de galería
    val lanzarCamara = rememberCamaraLauncher { archivo ->
        fotoCamara = archivo
        fotoGaleria = null
    }
    val lanzarGaleria = rememberGaleriaLauncher { uri ->
        fotoGaleria = uri
        fotoCamara = null
    }
    val modeloFoto: Any? = fotoGaleria ?: fotoCamara

    // ------------------------------------------------------------------------
    // 3. GESTIÓN DE PERMISOS Y CAPTURA MANUAL DE UBICACIÓN GPS
    // ------------------------------------------------------------------------
    val contexto = LocalContext.current
    var permisoUbicacionDenegado by remember { mutableStateOf(false) }

    val lanzarPermisoUbicacion = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { permisos ->
        val concedido = permisos[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permisos[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        permisoUbicacionDenegado = !concedido
        if (concedido) viewModel.capturarUbicacion()
    }

    /**
     * Verifica si la aplicación cuenta con permisos de ubicación fina o aproximada.
     * Si ya están concedidos, dispara la lectura GPS en [viewModel]; de lo contrario,
     * solicita los permisos al usuario mediante el diálogo del sistema.
     */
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

    // Navega automáticamente en cuanto Room confirma el guardado local de la minuta
    LaunchedEffect(state.minutaCreada) {
        state.minutaCreada?.let(onMinutaCreada)
    }

    // Estilo unificado para todos los campos de texto con acento corporativo SAGO
    val campoColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = SagoRed,
        focusedLabelColor = SagoRed,
        unfocusedBorderColor = SagoSlate.copy(alpha = 0.5f),
        cursorColor = SagoRed,
    )

    // ------------------------------------------------------------------------
    // 4. ESTRUCTURA VISUAL PRINCIPAL
    // ------------------------------------------------------------------------
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SagoBg),
    ) {
        // ENCABEZADO SUPERIOR CORPORATIVO SAGO
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(SagoDark)
                .padding(horizontal = 12.dp, vertical = 14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                IconButton(onClick = onVolver) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.minuta_boton_volver),
                        tint = Color.White,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.minuta_formulario_titulo),
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "SAGO • Registro de Visita Comercial",
                        color = Color(0xFFB0B5B9),
                        fontSize = 12.sp,
                    )
                }
            }
        }

        // CONTENIDO DESPLAZABLE DEL FORMULARIO
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // SECCIÓN 1: DATOS GENERALES, FECHA/HORA AUTOMÁTICA Y DETALLES
            SagoSectionCard(titulo = "Datos de la Visita") {
                ClienteDropdown(
                    onClienteSeleccionado = { id, nombre ->
                        clienteId = id
                        clienteNombre = nombre
                    },
                    clienteSeleccionado = if (clienteId.isNotEmpty()) clienteId else null,
                    viewModel = clienteViewModel,
                )

                OutlinedTextField(
                    value = vendedor,
                    onValueChange = { vendedor = it },
                    label = { Text(text = stringResource(R.string.minuta_campo_vendedor)) },
                    singleLine = true,
                    colors = campoColors,
                    modifier = Modifier.fillMaxWidth(),
                )

                // Fila con fecha y hora precargadas automáticamente (editables)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = fecha,
                        onValueChange = { fecha = it },
                        label = { Text(text = stringResource(R.string.minuta_campo_fecha)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.CalendarToday,
                                contentDescription = null,
                                tint = SagoRed,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        singleLine = true,
                        colors = campoColors,
                        modifier = Modifier.weight(1f),
                    )

                    OutlinedTextField(
                        value = hora,
                        onValueChange = { hora = it },
                        label = { Text(text = stringResource(R.string.minuta_campo_hora)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.AccessTime,
                                contentDescription = null,
                                tint = SagoRed,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        singleLine = true,
                        colors = campoColors,
                        modifier = Modifier.weight(1f),
                    )
                }

                // Acción rápida para sincronizar fecha y hora con el reloj actual del dispositivo
                TextButton(
                    onClick = {
                        fecha = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                        hora = SimpleDateFormat("HH:mm", Locale.US).format(Date())
                    },
                    modifier = Modifier.align(Alignment.End),
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = null,
                        tint = SagoRed,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Actualizar fecha y hora actual",
                        color = SagoRed,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                OutlinedTextField(
                    value = detalles,
                    onValueChange = { detalles = it },
                    label = { Text(text = stringResource(R.string.minuta_campo_detalles)) },
                    minLines = 3,
                    colors = campoColors,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // SECCIÓN 2: CHECKLIST DE ACTIVIDADES EN CAMPO
            SagoSectionCard(titulo = stringResource(R.string.minuta_campo_actividades)) {
                FilaActividad(
                    texto = stringResource(R.string.minuta_actividad_talachear),
                    marcada = talachear,
                    onMarcar = { talachear = it },
                )
                FilaActividad(
                    texto = stringResource(R.string.minuta_actividad_semaforear),
                    marcada = semaforear,
                    onMarcar = { semaforear = it },
                )
                FilaActividad(
                    texto = stringResource(R.string.minuta_actividad_recolectar_desecho),
                    marcada = recolectarDesecho,
                    onMarcar = { recolectarDesecho = it },
                )
                FilaActividad(
                    texto = stringResource(R.string.minuta_actividad_recolectar_renovado),
                    marcada = recolectarRenovado,
                    onMarcar = { recolectarRenovado = it },
                )
            }

            // SECCIÓN 3: EVIDENCIA FOTOGRÁFICA OPCIONAL (COMPRESIÓN Y SUBIDA OFFLINE)
            SagoSectionCard(
                titulo = "${stringResource(R.string.minuta_foto)} (${stringResource(R.string.minuta_foto_opcional)})",
            ) {
                if (modeloFoto != null) {
                    AsyncImage(
                        model = modeloFoto,
                        contentDescription = stringResource(R.string.minuta_foto),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                            .clip(RoundedCornerShape(8.dp)),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = lanzarCamara,
                        colors = ButtonDefaults.buttonColors(containerColor = SagoDark),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Default.CameraAlt,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = stringResource(R.string.minuta_capturar_foto))
                    }
                    OutlinedButton(
                        onClick = lanzarGaleria,
                        border = BorderStroke(1.dp, SagoDark),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Default.PhotoLibrary,
                            contentDescription = null,
                            tint = SagoDark,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.minuta_elegir_galeria),
                            color = SagoDark,
                        )
                    }
                }
            }

            // SECCIÓN 4: GEOLOCALIZACIÓN MANUAL MEDIANTE BOTÓN DEDICADO
            SagoSectionCard(titulo = stringResource(R.string.minuta_ubicacion)) {
                val ubicacion = state.ubicacion
                if (ubicacion == null) {
                    Text(
                        text = stringResource(R.string.minuta_ubicacion_sin),
                        style = MaterialTheme.typography.bodyMedium,
                        color = SagoSlate,
                    )
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = Color(0xFF16A34A),
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Column {
                            ubicacion.texto?.takeIf { it.isNotBlank() }?.let { texto ->
                                Text(
                                    text = texto,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = SagoDark,
                                )
                            }
                            Text(
                                text = String.format(Locale.US, "%.5f, %.5f", ubicacion.latitud, ubicacion.longitud),
                                style = MaterialTheme.typography.labelSmall,
                                color = SagoSlate,
                            )
                        }
                    }
                }

                // Botón dedicado para solicitar permisos y registrar coordenadas GPS
                Button(
                    onClick = solicitarUbicacion,
                    enabled = !state.capturandoUbicacion,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SagoDark,
                        contentColor = Color.White,
                    ),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (state.capturandoUbicacion) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = Color.White,
                            strokeWidth = 2.dp,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = stringResource(R.string.minuta_ubicacion_capturando))
                    } else {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = null,
                            tint = SagoRed,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(
                                if (ubicacion == null) {
                                    R.string.minuta_ubicacion_capturar
                                } else {
                                    R.string.minuta_ubicacion_actualizar
                                },
                            ),
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                if (ubicacion != null && !state.capturandoUbicacion) {
                    TextButton(
                        onClick = { viewModel.limpiarUbicacion() },
                        modifier = Modifier.align(Alignment.End),
                    ) {
                        Text(
                            text = stringResource(R.string.minuta_ubicacion_quitar),
                            color = SagoRed,
                        )
                    }
                }

                if (permisoUbicacionDenegado || state.errorUbicacion != null) {
                    Text(
                        text = stringResource(R.string.minuta_ubicacion_error),
                        style = MaterialTheme.typography.bodyMedium,
                        color = SagoRed,
                    )
                }
            }

            // MENSAJE DE ERROR GENERAL AL GUARDAR EN ROOM
            state.error?.let { errorKey ->
                Text(
                    text = stringResource(R.string.error_al_crear_minuta, mensajeError(errorKey)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = SagoRed,
                )
            }

            if (state.isLoading) {
                CircularProgressIndicator(
                    color = SagoRed,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
            }

            // BOTÓN DE ENVÍO: PERSISTE EN ROOM Y ENCOLA SINCRONIZACIÓN REMOTA
            Button(
                onClick = {
                    viewModel.crearMinuta(
                        cliente = clienteNombre,
                        clienteId = clienteId.takeIf { it.isNotBlank() },
                        vendedor = vendedor,
                        fecha = fecha,
                        hora = hora,
                        detalles = detalles,
                        talachear = talachear,
                        semaforear = semaforear,
                        recolectarDesecho = recolectarDesecho,
                        recolectarRenovado = recolectarRenovado,
                        foto = fotoGaleria?.let(OrigenFoto::Galeria)
                            ?: fotoCamara?.let(OrigenFoto::Archivo),
                        ubicacion = state.ubicacion,
                    )
                },
                enabled = !state.isLoading &&
                    clienteId.isNotBlank() &&
                    vendedor.isNotBlank() &&
                    fecha.isNotBlank() &&
                    hora.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SagoRed,
                    contentColor = Color.White,
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
            ) {
                Text(
                    text = stringResource(R.string.minuta_boton_crear),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                )
            }

            TextButton(
                onClick = onVolver,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) {
                Text(
                    text = stringResource(R.string.minuta_boton_volver),
                    color = SagoSlate,
                )
            }
        }
    }
}

/**
 * Contenedor tipo tarjeta blanca con bordes redondeados y elevación sutil
 * para agrupar secciones lógicas del formulario con estética corporativa SAGO.
 *
 * @param titulo Encabezado de la sección mostrado en la parte superior de la tarjeta.
 * @param content Contenido Composable interno de la tarjeta.
 */
@Composable
private fun SagoSectionCard(
    titulo: String,
    content: @Composable () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = titulo,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = SagoDark,
            )
            content()
        }
    }
}

/**
 * Fila seleccionable accesible (`Role.Checkbox`) para marcar actividades de campo.
 *
 * Resalta suavemente el fondo en tono rojo SAGO cuando la actividad está activa.
 *
 * @param texto Etiqueta descriptiva de la actividad (desde recursos `R.string`).
 * @param marcada Estado actual de selección de la actividad.
 * @param onMarcar Callback invocado al alternar el estado del checkbox.
 */
@Composable
private fun FilaActividad(
    texto: String,
    marcada: Boolean,
    onMarcar: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (marcada) SagoRed.copy(alpha = 0.08f) else Color.Transparent)
            .toggleable(
                value = marcada,
                onValueChange = onMarcar,
                role = Role.Checkbox,
            )
            .padding(vertical = 4.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = marcada,
            onCheckedChange = null,
            colors = CheckboxDefaults.colors(
                checkedColor = SagoRed,
                uncheckedColor = SagoSlate,
            ),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = texto,
            color = SagoDark,
            fontWeight = if (marcada) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}
