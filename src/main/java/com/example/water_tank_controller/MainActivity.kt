
package com.example.water_tank_controller

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.*
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.*
import androidx.compose.foundation.Image

private const val DEVICE = "http://192.168.4.1"

private val Navy = Color(0xFF071525)
private val Panel = Color(0xFF102941)
private val Panel2 = Color(0xFF173750)
private val Cyan = Color(0xFF32D9E8)
private val Blue = Color(0xFF168BEA)
private val Green = Color(0xFF39D69B)
private val Red = Color(0xFFFF6577)
private val White = Color(0xFFF3FAFF)
private val Muted = Color(0xFF91AABD)

data class TankData(
    val mode: String = "Connecting",
    val sensorOK: Boolean = false,
    val level: Double = 0.0,
    val distance: Double = 0.0,
    val pump: Boolean = false,
    val height: Double = 0.0,
    val onLevel: Int = 30,
    val offLevel: Int = 90
)

private fun request(
    path: String,
    method: String = "GET",
    body: String? = null
): String {
    val c = URL("$DEVICE$path").openConnection() as HttpURLConnection
    c.requestMethod = method
    c.connectTimeout = 4000
    c.readTimeout = 4000

    if (body != null) {
        c.doOutput = true
        c.setRequestProperty(
            "Content-Type",
            "application/x-www-form-urlencoded"
        )
        c.outputStream.use {
            it.write(body.toByteArray(Charsets.UTF_8))
        }
    }

    return try {
        val stream = if (c.responseCode in 200..299) {
            c.inputStream
        } else {
            c.errorStream ?: throw Exception("HTTP ${c.responseCode}")
        }
        stream.bufferedReader().use { it.readText() }
    } finally {
        c.disconnect()
    }
}

private suspend fun getTankData(): TankData =
    withContext(Dispatchers.IO) {
        val j = JSONObject(request("/api"))
        TankData(
            mode = j.optString("mode", "Unknown"),
            sensorOK = j.optBoolean("sensorOK", false),
            level = j.optDouble("level", 0.0),
            distance = j.optDouble("distance", 0.0),
            pump = j.optBoolean("pump", false),
            height = j.optDouble("height", 0.0),
            onLevel = j.optInt("onLevel", 30),
            offLevel = j.optInt("offLevel", 90)
        )
    }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            TankTheme {
                TankApp()
            }
        }
    }
}

@Composable
fun TankTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Cyan,
            secondary = Green,
            background = Navy,
            surface = Panel,
            onBackground = White,
            onSurface = White
        ),
        content = content
    )
}

@Composable
fun TankApp() {
    var page by remember { mutableIntStateOf(0) }
    var data by remember { mutableStateOf(TankData()) }
    var connected by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("Connecting to WaterTank...") }

    var height by remember { mutableStateOf("10") }
    var onLevel by remember { mutableStateOf("30") }
    var offLevel by remember { mutableStateOf("90") }
    var password by remember { mutableStateOf("") }
    var settingsLoaded by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        while (true) {
            try {
                val result = getTankData()
                data = result
                connected = true

                if (!settingsLoaded) {
                    height = String.format(
                        Locale.US,
                        "%.2f",
                        result.height / 30.48
                    )
                    onLevel = result.onLevel.toString()
                    offLevel = result.offLevel.toString()
                    settingsLoaded = true
                }

                if (!busy) {
                    message = "Device connected"
                }
            } catch (e: Exception) {
                connected = false
                if (!busy) message = "Device disconnected"
            }

            delay(1000)
        }
    }

    fun command(action: suspend () -> Unit) {
        if (busy) return

        scope.launch {
            busy = true
            try {
                action()
                delay(350)

                val updated = getTankData()
                data = updated
                connected = true

                message = when {
                    updated.pump -> "Pump is running"
                    else -> "Pump is stopped"
                }
            } catch (e: Exception) {
                message = "Command failed: ${e.message ?: "Connection error"}"
            }
            busy = false
        }
    }

    Scaffold(
        containerColor = Navy,
        bottomBar = {
            NavigationBar(
                containerColor = Panel,
                contentColor = White
            ) {
                NavigationBarItem(
                    selected = page == 0,
                    onClick = { page = 0 },
                    icon = { Text("⌂", fontSize = 22.sp) },
                    label = { Text("Home") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Cyan,
                        selectedTextColor = Cyan,
                        indicatorColor = Panel2,
                        unselectedIconColor = Muted,
                        unselectedTextColor = Muted
                    )
                )

                NavigationBarItem(
                    selected = page == 1,
                    onClick = { page = 1 },
                    icon = { Text("⚙", fontSize = 20.sp) },
                    label = { Text("Settings") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Cyan,
                        selectedTextColor = Cyan,
                        indicatorColor = Panel2,
                        unselectedIconColor = Muted,
                        unselectedTextColor = Muted
                    )
                )
            }
        }
    ) { padding ->

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {

            if (page == 0) {

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BrandLogo()

                    Spacer(Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "TekzoBD",
                            color = White,
                            fontSize = 21.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            "SMART PUMP CONTROLLER",
                            color = Cyan,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                    }

                    ConnectionBadge(connected)
                }

                TankCard(data)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    InfoCard(
                        "SYSTEM MODE",
                        data.mode,
                        if (data.mode == "AUTO") Cyan else Green,
                        Modifier.weight(1f)
                    )
                    InfoCard(
                        "PUMP STATUS",
                        if (data.pump) "RUNNING" else "STOPPED",
                        if (data.pump) Green else Red,
                        Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    InfoCard(
                        "SENSOR",
                        if (data.sensorOK) "NORMAL" else "ERROR",
                        if (data.sensorOK) Green else Red,
                        Modifier.weight(1f)
                    )
                    InfoCard(
                        "DISTANCE",
                        "${"%.1f".format(Locale.US, data.distance)} cm",
                        Cyan,
                        Modifier.weight(1f)
                    )
                }

                Text(
                    "PUMP CONTROL",
                    color = White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )

                // Actual pump state LED
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(15.dp))
                        .background(Panel)
                        .border(
                            1.dp,
                            if (data.pump) Green.copy(alpha = 0.5f)
                            else Red.copy(alpha = 0.35f),
                            RoundedCornerShape(15.dp)
                        )
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(15.dp)
                            .clip(CircleShape)
                            .background(if (data.pump) Green else Red)
                    )

                    Spacer(Modifier.width(13.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            if (data.pump) "PUMP IS RUNNING"
                            else "PUMP IS STOPPED",
                            color = if (data.pump) Green else Red,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp
                        )

                        Text(
                            if (data.pump) "Motor is currently ON"
                            else "Motor is currently OFF",
                            color = Muted,
                            fontSize = 11.sp
                        )
                    }

                    Text(
                        if (data.pump) "ON" else "OFF",
                        color = if (data.pump) Green else Red,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = {
                            message = "Sending PUMP ON command..."
                            command {
                                withContext(Dispatchers.IO) {
                                    request("/pump?state=1")
                                }
                            }
                        },
                        enabled = connected && data.sensorOK &&
                                data.mode != "SWITCH ERROR" &&
                                !busy && !data.pump,
                        modifier = Modifier
                            .weight(1f)
                            .height(60.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Green,
                            contentColor = Navy,
                            disabledContainerColor =
                                if (data.pump) Green.copy(alpha = 0.8f)
                                else Panel2,
                            disabledContentColor =
                                if (data.pump) Navy else Muted
                        ),
                        shape = RoundedCornerShape(15.dp)
                    ) {
                        Text(
                            if (busy) "WAIT..."
                            else if (data.pump) "✓ PUMP ON"
                            else "PUMP ON",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp
                        )
                    }

                    Button(
                        onClick = {
                            message = "Sending PUMP OFF command..."
                            command {
                                withContext(Dispatchers.IO) {
                                    request("/pump?state=0")
                                }
                            }
                        },
                        enabled = connected &&
                                data.mode != "SWITCH ERROR" &&
                                !busy && data.pump,
                        modifier = Modifier
                            .weight(1f)
                            .height(60.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Red,
                            contentColor = White,
                            disabledContainerColor =
                                if (!data.pump) Red.copy(alpha = 0.8f)
                                else Panel2,
                            disabledContentColor =
                                if (!data.pump) White else Muted
                        ),
                        shape = RoundedCornerShape(15.dp)
                    ) {
                        Text(
                            if (busy) "WAIT..."
                            else if (!data.pump) "✓ PUMP OFF"
                            else "PUMP OFF",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp
                        )
                    }
                }

                Text(
                    message,
                    color = if (message.contains("failed", true))
                        Red else Muted,
                    fontSize = 12.sp
                )

            } else {

                Text(
                    "SETTINGS",
                    color = Cyan,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp
                )

                Text(
                    "Device Configuration",
                    color = White,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(Panel)
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        "Tank Configuration",
                        color = White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )

                    AppInput(
                        height,
                        { height = it },
                        "Tank Height (Feet)",
                        KeyboardType.Decimal
                    )

                    AppInput(
                        onLevel,
                        { onLevel = it },
                        "Pump ON Level (%)",
                        KeyboardType.Number
                    )

                    AppInput(
                        offLevel,
                        { offLevel = it },
                        "Pump OFF Level (%)",
                        KeyboardType.Number
                    )

                    Button(
                        onClick = {
                            val h = height.trim().toDoubleOrNull()
                            val on = onLevel.trim().toIntOrNull()
                            val off = offLevel.trim().toIntOrNull()

                            if (h == null || on == null || off == null ||
                                h <= 0 || on !in 0..100 ||
                                off !in 0..100 || on >= off
                            ) {
                                message =
                                    "Please check your settings values"
                            } else {
                                command {
                                    val eh = URLEncoder.encode(
                                        h.toString(), "UTF-8"
                                    )
                                    withContext(Dispatchers.IO) {
                                        request(
                                            "/set?height=$eh&on=$on&off=$off"
                                        )
                                    }
                                }
                            }
                        },
                        enabled = connected && !busy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Cyan,
                            contentColor = Navy
                        ),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(
                            "SAVE CONFIGURATION",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(Panel)
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        "Wi-Fi Security",
                        color = White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        "Change your device Wi-Fi password",
                        color = Muted,
                        fontSize = 12.sp
                    )

                    AppInput(
                        password,
                        { password = it },
                        "New Wi-Fi Password",
                        KeyboardType.Password,
                        true
                    )

                    Button(
                        onClick = {
                            val newPassword = password

                            command {
                                val encoded = URLEncoder.encode(
                                    newPassword, "UTF-8"
                                )
                                withContext(Dispatchers.IO) {
                                    request(
                                        "/wifi-password",
                                        "POST",
                                        "password=$encoded"
                                    )
                                }
                                password = ""
                                message =
                                    "Password updated. Device restarting."
                            }
                        },
                        enabled = connected && !busy &&
                                password.length in 8..63,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Blue,
                            contentColor = White
                        ),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(
                            "UPDATE PASSWORD",
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Text(
                        "The controller will restart after changing its password. Reconnect using the new password.",
                        color = Muted,
                        fontSize = 12.sp
                    )
                }

                Text(message, color = Muted, fontSize = 12.sp)
            }

            AppFooter()
        }
    }
}

@Composable
fun BrandLogo() {
    Image(
        painter = painterResource(
            id = R.drawable.tekzobd_logo
        ),
        contentDescription = "TekzoBD Logo",
        modifier = Modifier.size(62.dp),
        contentScale = ContentScale.Fit
    )
}

@Composable
fun ConnectionBadge(connected: Boolean) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(30.dp))
            .background(Panel)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(if (connected) Green else Red)
        )
        Spacer(Modifier.width(7.dp))
        Text(
            if (connected) "ONLINE" else "OFFLINE",
            color = if (connected) Green else Red,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun TankCard(data: TankData) {
    val infinite = rememberInfiniteTransition(label = "tank")

    val wave by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 2 * PI.toFloat(),
        animationSpec = infiniteRepeatable(
            tween(2600, easing = LinearEasing),
            RepeatMode.Restart
        ),
        label = "wave"
    )

    val flow by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(1100, easing = LinearEasing),
            RepeatMode.Restart
        ),
        label = "flow"
    )

    val level = data.level.toFloat().coerceIn(0f, 100f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF143C59),
                        Color(0xFF102941),
                        Color(0xFF0D233A)
                    )
                )
            )
            .border(
                1.dp,
                Color(0xFF24516D),
                RoundedCornerShape(24.dp)
            )
            .padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                "WATER LEVEL",
                color = Muted,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
            Text(
                if (data.sensorOK) "SENSOR OK" else "SENSOR ERROR",
                color = if (data.sensorOK) Green else Red,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(Modifier.height(10.dp))

        Text(
            "${level.toInt()}%",
            color = White,
            fontSize = 38.sp,
            fontWeight = FontWeight.ExtraBold
        )

        Spacer(Modifier.height(10.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(235.dp)
        ) {
            val tankW = size.width * 0.46f
            val tankH = size.height * 0.78f
            val left = (size.width - tankW) / 2f
            val top = 20f
            val bottom = top + tankH

            drawRoundRect(
                brush = Brush.verticalGradient(
                    listOf(
                        Color(0xFFBCD6E5),
                        Color(0xFF557E98),
                        Color(0xFF294C67)
                    )
                ),
                topLeft = Offset(left, top),
                size = Size(tankW, tankH),
                cornerRadius =
                    androidx.compose.ui.geometry.CornerRadius(22f)
            )

            drawRoundRect(
                color = Color(0xFF071A2E),
                topLeft = Offset(left + 8f, top + 8f),
                size = Size(tankW - 16f, tankH - 16f),
                cornerRadius =
                    androidx.compose.ui.geometry.CornerRadius(16f)
            )

            val innerLeft = left + 9f
            val innerRight = left + tankW - 9f
            val innerTop = top + 9f
            val innerBottom = bottom - 9f
            val innerH = innerBottom - innerTop
            val waterTop = innerBottom - innerH * level / 100f

            val waterPath = Path().apply {
                moveTo(innerLeft, waterTop)
                for (i in 0..40) {
                    val x = innerLeft +
                            (innerRight - innerLeft) * i / 40f
                    val y = waterTop +
                            sin(i / 40f * 2 * PI + wave) * 4f
                    lineTo(x, y.toFloat())
                }
                lineTo(innerRight, innerBottom)
                lineTo(innerLeft, innerBottom)
                close()
            }

            drawPath(
                waterPath,
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF51E5F4),
                        Color(0xFF159CD8),
                        Color(0xFF0870B6)
                    ),
                    startY = waterTop,
                    endY = innerBottom
                )
            )

            drawPath(
                Path().apply {
                    moveTo(innerLeft, waterTop)
                    for (i in 0..40) {
                        val x = innerLeft +
                                (innerRight - innerLeft) * i / 40f
                        val y = waterTop +
                                sin(i / 40f * 2 * PI + wave) * 4f
                        lineTo(x, y.toFloat())
                    }
                },
                Color(0xFFB5F8FF),
                style = androidx.compose.ui.graphics.drawscope.Stroke(
                    width = 2.5f
                )
            )

            drawRoundRect(
                color = Color.White.copy(alpha = 0.18f),
                topLeft = Offset(left + 15f, top + 18f),
                size = Size(5f, tankH * 0.42f),
                cornerRadius =
                    androidx.compose.ui.geometry.CornerRadius(5f)
            )

            drawRoundRect(
                color = Color(0xFFB6D4E5),
                topLeft = Offset(left - 8f, top - 7f),
                size = Size(tankW + 16f, 12f),
                cornerRadius =
                    androidx.compose.ui.geometry.CornerRadius(5f)
            )

            val pipeX = left + tankW + 10f

            drawLine(
                Color(0xFF789EB5),
                Offset(pipeX, bottom - 3f),
                Offset(size.width * 0.86f, bottom - 3f),
                strokeWidth = 9f,
                cap = StrokeCap.Round
            )

            drawLine(
                Color(0xFF789EB5),
                Offset(size.width * 0.86f, bottom - 3f),
                Offset(size.width * 0.86f, bottom + 13f),
                strokeWidth = 9f,
                cap = StrokeCap.Round
            )

            if (data.pump) {
                for (i in 0..4) {
                    val x = pipeX +
                            (size.width * 0.86f - pipeX) *
                            ((flow + i * 0.2f) % 1f)

                    drawCircle(
                        Cyan,
                        radius = 3.5f,
                        center = Offset(x, bottom - 3f)
                    )
                }
            }

            drawCircle(
                if (data.pump) Green else Red,
                radius = 8f,
                center = Offset(size.width * 0.86f, bottom + 25f)
            )
        }

        Text(
            "Tank Water Level",
            color = Muted,
            fontSize = 12.sp
        )

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            LevelLabel("0%", Muted)
            LevelLabel("ON ${data.onLevel}%", Cyan)
            LevelLabel("OFF ${data.offLevel}%", Green)
            LevelLabel("100%", Muted)
        }
    }
}

@Composable
fun LevelLabel(text: String, color: Color) {
    Text(
        text,
        color = color,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold
    )
}

@Composable
fun InfoCard(
    title: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(17.dp))
            .background(Panel)
            .padding(15.dp)
    ) {
        Text(
            title,
            color = Muted,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(Modifier.height(8.dp))

        Text(
            value,
            color = color,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun AppInput(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    type: KeyboardType,
    password: Boolean = false
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = type),
        visualTransformation = if (password)
            PasswordVisualTransformation()
        else androidx.compose.ui.text.input.VisualTransformation.None,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Cyan,
            unfocusedBorderColor = Color(0xFF34536A),
            focusedLabelColor = Cyan,
            unfocusedLabelColor = Muted,
            focusedTextColor = White,
            unfocusedTextColor = White,
            cursorColor = Cyan
        ),
        shape = RoundedCornerShape(13.dp)
    )
}

@Composable
fun AppFooter() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        HorizontalDivider(color = Color(0xFF29445A))

        Spacer(Modifier.height(16.dp))

        Text(
            "WATER TANK CONTROLLER",
            color = Muted,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.5.sp
        )

        Spacer(Modifier.height(5.dp))

        Text(
            "Developed by Shah Alom",
            color = Cyan,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )

        Spacer(Modifier.height(4.dp))

        Text(
            "© 2026 All Rights Reserved",
            color = Muted,
            fontSize = 10.sp
        )
    }
}
