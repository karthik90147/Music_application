package com.karthik.glassmusic.ui.auth

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.karthik.glassmusic.ui.glass.Accent
import com.karthik.glassmusic.ui.glass.Muted
import com.karthik.glassmusic.ui.glass.frosted
import com.karthik.glassmusic.ui.glass.glass
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

@Composable
fun AuthScreen(
    onLogin: (String, String) -> Unit,
    onRegister: (String, String, String) -> Unit,
    isLoading: Boolean = false,
    errorMessage: String? = null
) {
    var isRegisterMode by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    val haze = rememberHazeState()
    val drift by rememberInfiniteTransition(label = "orbs").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(7000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "drift"
    )

    val canSubmit = !isLoading && email.isNotBlank() && password.isNotBlank() &&
            (!isRegisterMode || name.isNotBlank())

    Box(Modifier.fillMaxSize()) {
        // Moving colour behind the card gives the glass something to blur.
        Box(Modifier.fillMaxSize().hazeSource(haze).background(Color(0xFF0B0B12))) {
            Orb(Color(0xFFFF4F87), 300.dp, Modifier.align(Alignment.TopStart).offset((-90).dp, (60 + 80 * drift).dp))
            Orb(Color(0xFF6C5CFF), 340.dp, Modifier.align(Alignment.CenterEnd).offset(110.dp, (40 - 90 * drift).dp))
            Orb(Color(0xFF00C2D1), 280.dp, Modifier.align(Alignment.BottomStart).offset((-30 + 70 * drift).dp, 40.dp))
        }

        Column(
            Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                Modifier.size(84.dp).glass(RoundedCornerShape(26.dp), 0.18f),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.MusicNote, null, Modifier.size(44.dp), tint = Color.White)
            }
            Spacer(Modifier.height(16.dp))
            Text("GlassMusic", fontSize = 34.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
            Text(if (isRegisterMode) "Create your account" else "Your music. Your world.", color = Muted)
            Spacer(Modifier.height(28.dp))

            Column(
                Modifier
                    .fillMaxWidth()
                    .frosted(haze, RoundedCornerShape(32.dp))
                    .animateContentSize()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (isRegisterMode) {
                    GlassField(name, { name = it }, "Full name", Icons.Filled.Person)
                }
                GlassField(email, { email = it }, "Email address", Icons.Filled.Email, KeyboardType.Email)
                GlassField(
                    password, { password = it }, "Password", Icons.Filled.Lock, KeyboardType.Password,
                    transformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation()
                ) {
                    IconButton(onClick = { showPassword = !showPassword }) {
                        Icon(
                            if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            "Show or hide password",
                            tint = Muted
                        )
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    Text(errorMessage, color = Color(0xFFFFB4B4), fontSize = 12.sp)
                }

                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(listOf(Accent, Color(0xFF8B6CFF))),
                            alpha = if (canSubmit) 1f else 0.4f
                        )
                        .clickable(enabled = canSubmit) {
                            if (isRegisterMode) onRegister(name.trim(), email.trim(), password)
                            else onLogin(email.trim(), password)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
                    } else {
                        Text(
                            if (isRegisterMode) "Create Account" else "Log In",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                    }
                }
            }

            TextButton(onClick = { isRegisterMode = !isRegisterMode }, enabled = !isLoading) {
                Text(
                    if (isRegisterMode) "Already have an account? Log in" else "New to GlassMusic? Create account",
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun Orb(color: Color, size: Dp, modifier: Modifier) {
    Box(
        modifier
            .size(size)
            .background(Brush.radialGradient(listOf(color, color.copy(alpha = 0.55f), Color.Transparent)))
    )
}

@Composable
private fun GlassField(
    value: String,
    onChange: (String) -> Unit,
    hint: String,
    icon: ImageVector,
    keyboard: KeyboardType = KeyboardType.Text,
    transformation: VisualTransformation = VisualTransformation.None,
    trailing: @Composable (() -> Unit)? = null
) {
    TextField(
        value = value,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth().glass(RoundedCornerShape(18.dp)),
        placeholder = { Text(hint, color = Muted) },
        leadingIcon = { Icon(icon, null, tint = Muted) },
        trailingIcon = trailing,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        visualTransformation = transformation,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Color.Transparent,
            unfocusedContainerColor = Color.Transparent,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White,
            cursorColor = Color.White
        )
    )
}
