package com.example.antimotionsicknessapp

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.ContactsContract
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.antimotionsicknessapp.ui.theme.AntiMotionSicknessAppTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {

    private lateinit var sensorHelper: SensorManagerHelper
    private lateinit var audioManager: AudioRelajanteManager
    private lateinit var emergenciaManager: EmergenciaManager

    private val permisosRequeridos = mutableListOf(
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.SEND_SMS,
        Manifest.permission.READ_CONTACTS
    ).apply {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            add(Manifest.permission.POST_NOTIFICATIONS)
        }
    }.toTypedArray()

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        iniciarServicioFrenado()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        sensorHelper = SensorManagerHelper(this)
        audioManager = AudioRelajanteManager(this)
        emergenciaManager = EmergenciaManager(this)

        verificarYPedirPermisos()

        setContent {
            AntiMotionSicknessAppTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    PantallaPrincipalConMenu(
                        sensorHelper = sensorHelper,
                        audioManager = audioManager,
                        emergenciaManager = emergenciaManager,
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }

    private fun verificarYPedirPermisos() {
        val faltantes = permisosRequeridos.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (faltantes.isNotEmpty()) {
            requestPermissionLauncher.launch(faltantes.toTypedArray())
        } else {
            iniciarServicioFrenado()
        }
    }

    private fun iniciarServicioFrenado() {
        val intent = Intent(this, FrenadoService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
    }

    override fun onResume() {
        super.onResume()
        sensorHelper.iniciar()
    }

    override fun onPause() {
        super.onPause()
        sensorHelper.detener()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaPrincipalConMenu(
    sensorHelper: SensorManagerHelper,
    audioManager: AudioRelajanteManager,
    emergenciaManager: EmergenciaManager,
    modifier: Modifier = Modifier
) {
    var modoAntimareoActivo by remember { mutableStateOf(true) }
    var horizonteArtificialActivo by remember { mutableStateOf(true) }
    var sensibilidadSlider by remember { mutableFloatStateOf(20f) }
    var seccionSeleccionada by remember { mutableIntStateOf(0) }
    var contadorEventosBruscos by remember { mutableIntStateOf(0) }
    var audioActivo by remember { mutableStateOf(false) }

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    sensorHelper.sensibilidad = sensibilidadSlider

    val shiftX = if (modoAntimareoActivo) sensorHelper.offsetX.floatValue else 0f
    val shiftY = if (modoAntimareoActivo) sensorHelper.offsetY.floatValue else 0f

    val gX = sensorHelper.rawGForceX.floatValue
    val gY = sensorHelper.rawGForceY.floatValue
    val lux = sensorHelper.luxLuz.floatValue
    val fuerzaExcesiva = sensorHelper.fuerzaGExcesiva.value

    LaunchedEffect(fuerzaExcesiva) {
        if (fuerzaExcesiva) {
            contadorEventosBruscos++
        }
    }

    val esModoTunel = lux < 40f
    val colorFondo = if (esModoTunel) Color(0xFF030712) else Color(0xFF0F172A)
    val colorTarjeta = if (esModoTunel) Color(0xFF111827) else Color(0xFF1E293B)

    val colorRadar by animateColorAsState(
        targetValue = if (fuerzaExcesiva) Color(0xFFEF4444) else Color(0xFF38BDF8),
        label = "colorRadar"
    )

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = Color(0xFF1E293B),
                drawerContentColor = Color.White
            ) {
                Spacer(modifier = Modifier.height(24.dp))
                Text(
                    text = "Menú Principal",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF38BDF8),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
                HorizontalDivider(color = Color(0xFF334155))
                Spacer(modifier = Modifier.height(12.dp))

                NavigationDrawerItem(
                    label = { Text("Lector AntiMareo", fontSize = 16.sp) },
                    selected = seccionSeleccionada == 0,
                    onClick = {
                        seccionSeleccionada = 0
                        scope.launch { drawerState.close() }
                    },
                    modifier = Modifier.padding(horizontal = 12.dp)
                )

                Spacer(modifier = Modifier.height(8.dp))

                NavigationDrawerItem(
                    label = { Text("Estadísticas del Viaje", fontSize = 16.sp) },
                    selected = seccionSeleccionada == 1,
                    onClick = {
                        seccionSeleccionada = 1
                        scope.launch { drawerState.close() }
                    },
                    modifier = Modifier.padding(horizontal = 12.dp)
                )

                Spacer(modifier = Modifier.height(8.dp))

                NavigationDrawerItem(
                    label = { Text("Configuración SOS", fontSize = 16.sp) },
                    selected = seccionSeleccionada == 2,
                    onClick = {
                        seccionSeleccionada = 2
                        scope.launch { drawerState.close() }
                    },
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
            }
        }
    ) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(colorFondo)
        ) {
            if (modoAntimareoActivo) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val pX = shiftX * 0.9f
                    val pY = shiftY * 0.9f

                    val puntos = listOf(
                        Offset(50f + pX, 180f + pY),
                        Offset(size.width - 50f + pX, 180f + pY),
                        Offset(50f + pX, size.height / 2 + pY),
                        Offset(size.width - 50f + pX, size.height / 2 + pY),
                        Offset(50f + pX, size.height - 220f + pY),
                        Offset(size.width - 50f + pX, size.height - 220f + pY)
                    )

                    puntos.forEach { pos ->
                        drawCircle(color = Color(0xCC38BDF8), radius = 12f, center = pos)
                    }

                    if (horizonteArtificialActivo) {
                        val centerY = size.height / 2 + pY
                        drawLine(
                            color = Color(0x8038BDF8),
                            start = Offset(40f, centerY),
                            end = Offset(size.width - 40f, centerY),
                            strokeWidth = 4f
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colorTarjeta, RoundedCornerShape(16.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = { scope.launch { drawerState.open() } }) {
                        Canvas(modifier = Modifier.size(24.dp)) {
                            val barHeight = 4f
                            val barWidth = size.width
                            val color = Color(0xFF38BDF8)
                            drawRoundRect(color, Offset(0f, 2f), Size(barWidth, barHeight), CornerRadius(2f))
                            drawRoundRect(color, Offset(0f, size.height / 2 - barHeight / 2), Size(barWidth, barHeight), CornerRadius(2f))
                            drawRoundRect(color, Offset(0f, size.height - barHeight - 2f), Size(barWidth, barHeight), CornerRadius(2f))
                        }
                    }

                    Column(modifier = Modifier.weight(1f).padding(start = 8.dp)) {
                        Text(
                            text = when(seccionSeleccionada) {
                                0 -> "Lector AntiMareo"
                                1 -> "Estadísticas del Viaje"
                                else -> "Configuración SOS"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (fuerzaExcesiva) "¡Frenada/Curva Brusca!"
                            else if (esModoTunel) "Modo Noche Automático"
                            else "Estabilizador Activo",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (fuerzaExcesiva) Color(0xFFEF4444)
                            else if (esModoTunel) Color(0xFFF59E0B)
                            else Color(0xFF4ADE80)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .background(Color(0xFF0F172A), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val center = Offset(size.width / 2, size.height / 2)
                            drawCircle(color = Color(0xFF334155), radius = size.width / 2 - 4, style = Stroke(width = 3f))
                            val ballX = center.x - (gX * 2.2f).coerceIn(-16f, 16f)
                            val ballY = center.y + (gY * 2.2f).coerceIn(-16f, 16f)
                            drawCircle(color = colorRadar, radius = 6f, center = Offset(ballX, ballY))
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Card(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .offset { IntOffset(shiftX.roundToInt(), shiftY.roundToInt()) },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = colorTarjeta),
                    elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
                ) {
                    Box(modifier = Modifier.padding(12.dp)) {
                        when (seccionSeleccionada) {
                            0 -> VistaLectorPro()
                            1 -> VistaEstadisticas(gX, gY, lux, shiftX, shiftY, contadorEventosBruscos)
                            2 -> VistaSOS(emergenciaManager)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = colorTarjeta)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Estabilización de Pantalla", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Switch(checked = modoAntimareoActivo, onCheckedChange = { modoAntimareoActivo = it })
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Audio Relajante Vestibular", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Switch(
                                checked = audioActivo,
                                onCheckedChange = {
                                    audioActivo = it
                                    if (it) audioManager.reproducirRuidoBlanco() else audioManager.detenerAudio()
                                }
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Horizonte Artificial Visual", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Switch(checked = horizonteArtificialActivo, onCheckedChange = { horizonteArtificialActivo = it })
                        }

                        Slider(
                            value = sensibilidadSlider,
                            onValueChange = { sensibilidadSlider = it },
                            valueRange = 10f..40f
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun VistaLectorPro() {
    var tamanoLetra by remember { mutableFloatStateOf(22f) }
    var temaColorLectura by remember { mutableIntStateOf(0) }
    var libroSeleccionado by remember { mutableIntStateOf(0) }
    var autoScrollActivo by remember { mutableStateOf(false) }
    var velocidadScroll by remember { mutableFloatStateOf(1.5f) }

    val scrollState = rememberScrollState()

    LaunchedEffect(libroSeleccionado) {
        scrollState.scrollTo(0)
        autoScrollActivo = false
    }

    val progresoLectura = if (scrollState.maxValue > 0) {
        ((scrollState.value.toFloat() / scrollState.maxValue.toFloat()) * 100).toInt()
    } else 0

    LaunchedEffect(autoScrollActivo, velocidadScroll) {
        if (autoScrollActivo) {
            while (isActive && autoScrollActivo) {
                scrollState.scrollBy(velocidadScroll)
                delay(16L)
            }
        }
    }

    val (fondoTexto, colorTexto) = when (temaColorLectura) {
        1 -> Color(0xFFFBF0D9) to Color(0xFF332211)
        2 -> Color(0xFFFFFFFF) to Color(0xFF000000)
        else -> Color(0xFF0F172A) to Color(0xFFE2E8F0)
    }

    val libros = listOf(
        "1. ¿Cómo funciona esta app?" to "El mareo por movimiento (cinetosis) ocurre cuando tus ojos ven una pantalla estática mientras tus oídos internos sienten las curvas, frenadas y aceleraciones del vehículo. Esta falta de concordancia confunde al cerebro.\n\nEsta aplicación utiliza el giroscopio y acelerómetro de tu teléfono para desplazar suavemente la pantalla en la dirección opuesta al movimiento del auto. Al sincronizar lo que ves con lo que tu cuerpo siente, se neutraliza el conflicto sensorial y puedes leer tranquilamente durante todo el trayecto.",
        "2. Manual del Viajero en Carretera" to "1. Mantén la vista elevada: Evita doblar excesivamente el cuello hacia abajo mientras sostienes tu smartphone.\n\n2. Ventilación constante: Permitir una entrada suave de aire fresco ayuda al cuerpo a regular las respuestas fisiológicas del mareo.\n\n3. Parpadeo guiado: Levanta los ojos hacia el horizonte de vez en cuando para relajar el enfoque focal.\n\n4. Hidratación: Evita bebidas carbonatadas o muy azucaradas antes de trayectos largos con muchas curvas.\n\n5. Utiliza el estabilizador activo de esta app para absorber el impacto de los virajes inesperados.",
        "3. El Experimento de la Sincronización" to "Durante décadas, los pilotos de aviación han utilizado horizontes artificiales para no perder la orientación dentro de nubes densas.\n\nEsta app aplica exactamente el mismo principio: al proyectar puntos guía periféricos e inclinar ligeramente la tarjeta de texto en respuesta a la gravedad, tu cerebro percibe inconscientemente el plano de equilibrio. De este modo, la lectura deja de ser una carga para el sistema vestibular.",
        "4. La Física de las Curvas y Fuerzas G" to "Cuando un automóvil toma una curva a la derecha, la fuerza centrífuga empuja todos los objetos hacia la izquierda. El acelerómetro dentro de tu teléfono registra esta aceleración lateral en metros por segundo al cuadrado (m/s²).\n\nNuestra aplicación convierte de inmediato esos vectores de fuerza en píxeles de desplazamiento inverso, logrando que el texto permanezca 'flotando' en un punto neutro ante tu mirada.",
        "5. Bitácora del Explorador" to "Capítulo I: El mapa estelar mostraba rutas a través de sectores inexplorados. La nave avanzaba sin turbulencias gracias a los propulsores de estabilización inercial.\n\nDesde la cabina, los monitores proyectaban información táctica mientras el equipo de exploración preparaba el descenso. Saber que los instrumentos corregían automáticamente cada desviación de trayectoria brindaba una calma absoluta a toda la tripulación."
    )

    val palabras = libros[libroSeleccionado].second.split("\\s+".toRegex()).size
    val tiempoEstimadoMin = (palabras / 120).coerceAtLeast(1)

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = {
                        if (libroSeleccionado > 0) libroSeleccionado--
                        else libroSeleccionado = libros.size - 1
                    },
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.size(32.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF334155))
                ) { Text("<", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold) }

                Spacer(modifier = Modifier.width(6.dp))

                Text(
                    text = "${libroSeleccionado + 1}/${libros.size}",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.width(6.dp))

                Button(
                    onClick = { libroSeleccionado = (libroSeleccionado + 1) % libros.size },
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.size(32.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF334155))
                ) { Text(">", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold) }
            }

            Button(
                onClick = { temaColorLectura = (temaColorLectura + 1) % 3 },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF334155))
            ) {
                Text(when (temaColorLectura) { 1 -> "Sepia" 2 -> "Blanco" else -> "Oscuro" }, fontSize = 12.sp, color = Color.White)
            }

            Row {
                Button(
                    onClick = { if (tamanoLetra > 16f) tamanoLetra -= 2f },
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.size(32.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF334155))
                ) { Text("-", color = Color.White, fontSize = 18.sp) }
                Spacer(modifier = Modifier.width(4.dp))
                Button(
                    onClick = { if (tamanoLetra < 36f) tamanoLetra += 2f },
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.size(32.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF334155))
                ) { Text("+", color = Color.White, fontSize = 18.sp) }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF0F172A), RoundedCornerShape(8.dp))
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = { autoScrollActivo = !autoScrollActivo },
                colors = ButtonDefaults.buttonColors(containerColor = if (autoScrollActivo) Color(0xFFEF4444) else Color(0xFF38BDF8)),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
            ) {
                Text(if (autoScrollActivo) "PAUSAR" else "AUTO-LECTURA", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }

            Text("Tiempo: $tiempoEstimadoMin min • $progresoLectura%", color = Color(0xFF38BDF8), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)

            Row(verticalAlignment = Alignment.CenterVertically) {
                FilterChip(
                    selected = velocidadScroll == 1.0f,
                    onClick = { velocidadScroll = 1.0f },
                    label = { Text("Lenta", fontSize = 10.sp) }
                )
                Spacer(modifier = Modifier.width(4.dp))
                FilterChip(
                    selected = velocidadScroll == 2.2f,
                    onClick = { velocidadScroll = 2.2f },
                    label = { Text("Rápida", fontSize = 10.sp) }
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(fondoTexto, RoundedCornerShape(12.dp))
                .padding(16.dp)
        ) {
            Column(modifier = Modifier.verticalScroll(scrollState)) {
                Text(
                    text = libros[libroSeleccionado].first,
                    fontSize = (tamanoLetra + 4).sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.SansSerif,
                    color = colorTexto,
                    lineHeight = (tamanoLetra + 8).sp
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = libros[libroSeleccionado].second,
                    fontSize = tamanoLetra.sp,
                    fontFamily = FontFamily.SansSerif,
                    color = colorTexto,
                    lineHeight = (tamanoLetra * 1.5f).sp
                )
            }
        }
    }
}

@Composable
fun VistaEstadisticas(gX: Float, gY: Float, lux: Float, shiftX: Float, shiftY: Float, contadorEventos: Int) {
    val confort = (100 - (contadorEventos * 4)).coerceIn(15, 100)

    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = "Datos del Trayecto",
            style = MaterialTheme.typography.titleMedium,
            color = Color.White,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(14.dp))

        ItemEstadistica("Nivel de Confort del Viaje", "$confort%")
        ItemEstadistica("Inclinación Lateral (Curvas)", "${(gX * 10).roundToInt() / 10.0} m/s²")
        ItemEstadistica("Aceleración / Frenado", "${(gY * 10).roundToInt() / 10.0} m/s²")
        ItemEstadistica("Luz del Entorno", "${lux.toInt()} Lux")
        ItemEstadistica("Movimiento Corrector Horizontal", "${shiftX.roundToInt()} px")
        ItemEstadistica("Movimiento Corrector Vertical", "${shiftY.roundToInt()} px")
        ItemEstadistica("Movimientos Bruscos Detectados", "$contadorEventos veces")
    }
}

@Composable
fun VistaSOS(emergenciaManager: EmergenciaManager) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("AntiMareoPrefs", Context.MODE_PRIVATE) }
    var numeroContacto by remember { mutableStateOf(prefs.getString("numero_sos", "") ?: "") }

    // Launcher para abrir la agenda de contactos y seleccionar el teléfono
    val contactPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickContact()
    ) { uri: Uri? ->
        uri?.let { contactUri ->
            val cursor = context.contentResolver.query(
                contactUri,
                arrayOf(ContactsContract.Contacts._ID, ContactsContract.Contacts.HAS_PHONE_NUMBER),
                null, null, null
            )
            cursor?.use {
                if (it.moveToFirst()) {
                    val idIndex = it.getColumnIndex(ContactsContract.Contacts._ID)
                    val hasPhoneIndex = it.getColumnIndex(ContactsContract.Contacts.HAS_PHONE_NUMBER)

                    if (idIndex != -1 && hasPhoneIndex != -1) {
                        val contactId = it.getString(idIndex)
                        val hasPhone = it.getString(hasPhoneIndex)

                        if (hasPhone == "1") {
                            val phoneCursor = context.contentResolver.query(
                                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                                arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
                                "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID} = ?",
                                arrayOf(contactId), null
                            )
                            phoneCursor?.use { pCursor ->
                                if (pCursor.moveToFirst()) {
                                    val numIndex = pCursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                                    if (numIndex != -1) {
                                        val rawPhone = pCursor.getString(numIndex)
                                        val cleanPhone = rawPhone.replace("[^0-9+]".toRegex(), "")
                                        numeroContacto = cleanPhone
                                        prefs.edit().putString("numero_sos", cleanPhone).apply()
                                        Toast.makeText(context, "Contacto cargado: $cleanPhone", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        } else {
                            Toast.makeText(context, "Este contacto no tiene un número guardado", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Top
    ) {
        Text("Configuración de Auxilio SOS", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            "Al presionar el botón de auxilio desde la barra de menú/notificaciones o al detectarse un frenado brusco, se enviará un SMS automático con tu posición GPS a este número.",
            color = Color(0xFF94A3B8),
            fontSize = 13.sp
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Opción 1: Botón para seleccionar contacto de la agenda
        Button(
            onClick = { contactPickerLauncher.launch(null) },
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF334155)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("📇 ELEGIR DE MIS CONTACTOS", color = Color(0xFF38BDF8), fontWeight = FontWeight.Bold)
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Opción 2: Campo de texto con teclado EXCLUSIVO de números de teléfono
        OutlinedTextField(
            value = numeroContacto,
            onValueChange = { input ->
                val filtrado = input.filter { it.isDigit() || it == '+' }
                numeroContacto = filtrado
                prefs.edit().putString("numero_sos", filtrado).apply()
            },
            label = { Text("Teléfono de Emergencia") },
            placeholder = { Text("Ej. +525512345678", color = Color.Gray) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Color(0xFF38BDF8),
                unfocusedBorderColor = Color(0xFF334155),
                focusedLabelColor = Color(0xFF38BDF8),
                unfocusedLabelColor = Color(0xFF94A3B8),
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White
            ),
            modifier = Modifier.fillMaxWidth()
        )

        if (numeroContacto.isNotBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text("✓ Número guardado para la barra de menú: $numeroContacto", color = Color(0xFF4ADE80), fontSize = 12.sp)
        }

        Spacer(modifier = Modifier.height(20.dp))

        Button(
            onClick = {
                if (numeroContacto.isNotBlank()) {
                    emergenciaManager.enviarAlertaSOS(numeroContacto)
                    Toast.makeText(context, "Enviando SMS de prueba...", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Ingresa un número primero", Toast.LENGTH_SHORT).show()
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("PROBAR ENVÍO DE AUXILIO SOS AHORA", color = Color.White, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun ItemEstadistica(etiqueta: String, valor: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(etiqueta, color = Color(0xFF94A3B8), style = MaterialTheme.typography.bodyMedium)
        Text(valor, color = Color(0xFF4ADE80), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
    }
}