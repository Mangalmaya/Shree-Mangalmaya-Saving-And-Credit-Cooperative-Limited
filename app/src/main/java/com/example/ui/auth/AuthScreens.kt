package com.example.ui.auth

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.FirebaseManager
import com.example.ui.MainViewModel
import com.example.ui.components.GoldGradientButton
import com.example.ui.components.GoldTextField
import com.example.ui.components.PremiumCard
import com.example.ui.components.isValidNepaliMobileNumber
import com.example.ui.theme.*

@Composable
fun LoginScreen(
    viewModel: MainViewModel,
    onLoginSuccess: () -> Unit,
    onNavigateToRegister: () -> Unit,
    onNavigateToForgotPassword: () -> Unit
) {
    var emailOrPhone by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }
    
    val isLoading by viewModel.isLoading.collectAsState()
    val globalError by viewModel.errorMsg.collectAsState()
    
    val scrollState = rememberScrollState()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkEspresso)
            .padding(24.dp)
            .verticalScroll(scrollState),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            Spacer(modifier = Modifier.height(30.dp))
            
            // App Logo Icon
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Brush.verticalGradient(listOf(GoldAmber, GoldAccent)))
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "BH",
                    style = MaterialTheme.typography.headlineLarge.copy(
                        color = DarkEspresso,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Serif
                    )
                )
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Text(
                text = "BEVERAGE HUB",
                style = MaterialTheme.typography.headlineMedium.copy(
                    color = TextLight,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp,
                    fontFamily = FontFamily.Serif
                )
            )
            
            Text(
                text = "Specialty Espresso & Gourmet Elixirs",
                style = MaterialTheme.typography.bodyMedium.copy(color = TextMuted)
            )

            Spacer(modifier = Modifier.height(32.dp))

            PremiumCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(24.dp)) {
                    Text(
                        text = "Sign In",
                        style = MaterialTheme.typography.titleLarge.copy(
                            color = TextGold,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Spacer(modifier = Modifier.height(18.dp))

                    GoldTextField(
                        value = emailOrPhone,
                        onValueChange = { emailOrPhone = it; localError = null; viewModel.clearError() },
                        label = "Email or Phone Number",
                        leadingIcon = Icons.Default.Person,
                        tag = "email_input"
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    GoldTextField(
                        value = password,
                        onValueChange = { password = it; localError = null; viewModel.clearError() },
                        label = "Password",
                        leadingIcon = Icons.Default.Lock,
                        visualTransformation = PasswordVisualTransformation(),
                        tag = "password_input"
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "Forgot Password?",
                        color = GoldAmber,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier
                            .align(Alignment.End)
                            .clickable { onNavigateToForgotPassword() }
                    )

                    val activeError = localError ?: globalError
                    if (activeError != null) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Info, contentDescription = null, tint = ErrorRed, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(text = activeError, color = ErrorRed, style = MaterialTheme.typography.bodySmall)
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    if (isLoading) {
                        CircularProgressIndicator(
                            color = GoldAmber,
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        )
                    } else {
                        GoldGradientButton(
                            text = "LOGIN",
                            onClick = {
                                if (emailOrPhone.isBlank() || password.isBlank()) {
                                    localError = "Please fill in all fields"
                                    return@GoldGradientButton
                                }
                                viewModel.login(emailOrPhone.trim(), password, onLoginSuccess, { localError = it })
                            },
                            modifier = Modifier.fillMaxWidth(),
                            tag = "login_button"
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Row(
                modifier = Modifier.padding(bottom = 24.dp),
                horizontalArrangement = Arrangement.Center
            ) {
                Text(text = "Don't have an account? ", color = TextMuted)
                Text(
                    text = "Sign Up",
                    color = GoldAmber,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable { onNavigateToRegister() }
                )
            }
        }
    }
}

@Composable
fun RegisterScreen(
    viewModel: MainViewModel,
    onRegisterSuccess: () -> Unit,
    onNavigateToLogin: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var confirmPasswordVisible by remember { mutableStateOf(false) }
    var verifyEmailOption by remember { mutableStateOf(false) }
    var showSuccessDialog by remember { mutableStateOf(false) }
    var isAdminRole by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }
    
    val isLoading by viewModel.isLoading.collectAsState()
    val globalError by viewModel.errorMsg.collectAsState()
    
    val scrollState = rememberScrollState()

    if (showSuccessDialog) {
        AlertDialog(
            onDismissRequest = { /* Don't dismiss by clicking outside */ },
            containerColor = SurfaceStone,
            title = {
                Text(
                    text = if (FirebaseManager.isAvailable) "Verify Your Email" else "Mock Verification",
                    color = TextGold,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column {
                    Text(
                        text = "Registration successful!",
                        color = TextLight,
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    if (FirebaseManager.isAvailable) {
                        Text(
                            text = "A verification email has been sent to $email. Please check your inbox and verify your email before logging in.",
                            color = TextMuted,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    } else {
                        Text(
                            text = "An offline mock user has been created for $email with password verification. To satisfy the email verification requirement, click below to simulate verifying this email!",
                            color = TextMuted,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            },
            confirmButton = {
                if (!FirebaseManager.isAvailable) {
                    Button(
                        colors = ButtonDefaults.buttonColors(containerColor = GoldAmber),
                        onClick = {
                            viewModel.verifyEmailLocally(email) {
                                showSuccessDialog = false
                                onNavigateToLogin()
                            }
                        }
                    ) {
                        Text("Verify Instantly", color = DarkEspresso, fontWeight = FontWeight.Bold)
                    }
                } else {
                    Button(
                        colors = ButtonDefaults.buttonColors(containerColor = GoldAmber),
                        onClick = {
                            showSuccessDialog = false
                            onNavigateToLogin()
                        }
                    ) {
                        Text("OK, Go to Login", color = DarkEspresso, fontWeight = FontWeight.Bold)
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showSuccessDialog = false
                        onNavigateToLogin()
                    }
                ) {
                    Text("Go to Login", color = TextMuted)
                }
            }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkEspresso)
            .padding(24.dp)
            .verticalScroll(scrollState),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            Spacer(modifier = Modifier.height(20.dp))
            
            Text(
                text = "Join Beverage Hub",
                style = MaterialTheme.typography.headlineMedium.copy(
                    color = TextLight,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Serif
                )
            )
            Text(
                text = "Unlock exclusive reserve coffees & sparkling sodas",
                style = MaterialTheme.typography.bodySmall.copy(color = TextMuted)
            )

            Spacer(modifier = Modifier.height(24.dp))

            PremiumCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(24.dp)) {
                    Text(
                        text = "Create Account",
                        style = MaterialTheme.typography.titleLarge.copy(
                            color = TextGold,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Spacer(modifier = Modifier.height(18.dp))

                    GoldTextField(
                        value = name,
                        onValueChange = { name = it; localError = null; viewModel.clearError() },
                        label = "Full Name",
                        leadingIcon = Icons.Default.Person,
                        tag = "reg_name_input"
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    GoldTextField(
                        value = email,
                        onValueChange = { email = it; localError = null; viewModel.clearError() },
                        label = "Email Address",
                        leadingIcon = Icons.Default.Email,
                        tag = "reg_email_input"
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    GoldTextField(
                        value = phone,
                        onValueChange = { phone = it; localError = null; viewModel.clearError() },
                        label = "Phone Number",
                        leadingIcon = Icons.Default.Phone,
                        tag = "reg_phone_input"
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    GoldTextField(
                        value = password,
                        onValueChange = { password = it; localError = null; viewModel.clearError() },
                        label = "Password (min 6 characters)",
                        leadingIcon = Icons.Default.Lock,
                        trailingIcon = {
                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                Text(
                                    text = if (passwordVisible) "🙈" else "👁️",
                                    fontSize = 18.sp
                                )
                            }
                        },
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        tag = "reg_password_input"
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    GoldTextField(
                        value = confirmPassword,
                        onValueChange = { confirmPassword = it; localError = null; viewModel.clearError() },
                        label = "Confirm Password",
                        leadingIcon = Icons.Default.Lock,
                        trailingIcon = {
                            IconButton(onClick = { confirmPasswordVisible = !confirmPasswordVisible }) {
                                Text(
                                    text = if (confirmPasswordVisible) "🙈" else "👁️",
                                    fontSize = 18.sp
                                )
                            }
                        },
                        visualTransformation = if (confirmPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        tag = "reg_confirm_password_input"
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // Role Picker Selection Row (Exclusive simulation/setup)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Register as Business Admin?", color = TextLight, style = MaterialTheme.typography.bodyMedium)
                        Spacer(modifier = Modifier.weight(1f))
                        Switch(
                            checked = isAdminRole,
                            onCheckedChange = { isAdminRole = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = GoldAmber,
                                checkedTrackColor = SurfaceStoneElevated,
                                uncheckedThumbColor = TextMuted,
                                uncheckedTrackColor = SurfaceStone
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Email Verification Switch
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Require Email Verification?", color = TextLight, style = MaterialTheme.typography.bodyMedium)
                        Spacer(modifier = Modifier.weight(1f))
                        Switch(
                            checked = verifyEmailOption,
                            onCheckedChange = { verifyEmailOption = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = GoldAmber,
                                checkedTrackColor = SurfaceStoneElevated,
                                uncheckedThumbColor = TextMuted,
                                uncheckedTrackColor = SurfaceStone
                            )
                        )
                    }

                    val activeError = localError ?: globalError
                    if (activeError != null) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Info, contentDescription = null, tint = ErrorRed, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(text = activeError, color = ErrorRed, style = MaterialTheme.typography.bodySmall)
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    if (isLoading) {
                        CircularProgressIndicator(
                            color = GoldAmber,
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        )
                    } else {
                        GoldGradientButton(
                            text = "REGISTER NOW",
                            onClick = {
                                if (name.isBlank() || email.isBlank() || phone.isBlank() || password.isBlank() || confirmPassword.isBlank()) {
                                    localError = "Please fill in all fields"
                                    return@GoldGradientButton
                                }
                                if (!email.contains("@")) {
                                    localError = "Please enter a valid email address"
                                    return@GoldGradientButton
                                }
                                if (password.length < 6) {
                                    localError = "Password must be at least 6 characters long"
                                    return@GoldGradientButton
                                }
                                if (password != confirmPassword) {
                                    localError = "Passwords do not match"
                                    return@GoldGradientButton
                                }
                                if (!isValidNepaliMobileNumber(phone)) {
                                    localError = "Please enter a valid Nepali mobile number (starts with 98, 97, or 96 and has 10 digits)"
                                    return@GoldGradientButton
                                }
                                val role = if (isAdminRole) "admin" else "customer"
                                viewModel.register(
                                    name = name.trim(),
                                    email = email.trim(),
                                    phone = phone.trim(),
                                    role = role,
                                    password = password,
                                    verifyEmail = verifyEmailOption,
                                    onSuccess = {
                                        if (verifyEmailOption) {
                                            showSuccessDialog = true
                                        } else {
                                            onRegisterSuccess()
                                        }
                                    },
                                    onFailure = { localError = it }
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                            tag = "register_button"
                        )

                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Row(
                modifier = Modifier.padding(bottom = 24.dp),
                horizontalArrangement = Arrangement.Center
            ) {
                Text(text = "Already have an account? ", color = TextMuted)
                Text(
                    text = "Sign In",
                    color = GoldAmber,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable { onNavigateToLogin() }
                )
            }
        }
    }
}

@Composable
fun ForgotPasswordScreen(
    viewModel: MainViewModel,
    onNavigateBack: () -> Unit
) {
    var email by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }
    var showSuccess by remember { mutableStateOf(false) }
    
    val isLoading by viewModel.isLoading.collectAsState()
    val globalError by viewModel.errorMsg.collectAsState()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkEspresso)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Reset Password",
                style = MaterialTheme.typography.headlineMedium.copy(
                    color = TextLight,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Serif
                )
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "We'll send you a link to reset your account password",
                style = MaterialTheme.typography.bodySmall.copy(color = TextMuted),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(32.dp))

            PremiumCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(24.dp)) {
                    if (showSuccess) {
                        Text(
                            text = "Password Reset Sent!",
                            color = SuccessGreen,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Check your email inbox for instructions to set your new password.",
                            color = TextLight,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(modifier = Modifier.height(24.dp))
                        GoldGradientButton(
                            text = "BACK TO SIGN IN",
                            onClick = onNavigateBack,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        GoldTextField(
                            value = email,
                            onValueChange = { email = it; localError = null; viewModel.clearError() },
                            label = "Enter Your Email",
                            leadingIcon = Icons.Default.Email
                        )

                        val activeError = localError ?: globalError
                        if (activeError != null) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(text = activeError, color = ErrorRed, style = MaterialTheme.typography.bodySmall)
                        }

                        Spacer(modifier = Modifier.height(24.dp))

                        if (isLoading) {
                            CircularProgressIndicator(
                                color = GoldAmber,
                                modifier = Modifier.align(Alignment.CenterHorizontally)
                            )
                        } else {
                            GoldGradientButton(
                                text = "SEND RESET LINK",
                                onClick = {
                                    if (email.isBlank()) {
                                        localError = "Please enter your email"
                                        return@GoldGradientButton
                                    }
                                    viewModel.forgotPassword(email.trim(), { showSuccess = true }, { localError = it })
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = "Cancel and Go Back",
                color = TextMuted,
                modifier = Modifier
                    .clickable { onNavigateBack() }
                    .padding(8.dp)
            )
        }
    }
}

@Composable
fun EmailVerificationScreen(
    viewModel: MainViewModel,
    onVerified: () -> Unit,
    onNavigateBack: () -> Unit
) {
    var localError by remember { mutableStateOf<String?>(null) }
    var infoMessage by remember { mutableStateOf<String?>(null) }
    
    val isLoading by viewModel.isLoading.collectAsState()
    val userProfile by viewModel.currentUserProfile.collectAsState()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkEspresso)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Verify Email Address",
                style = MaterialTheme.typography.headlineMedium.copy(
                    color = TextLight,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Serif
                )
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "We have sent a verification code to ${userProfile?.email ?: "your email"}",
                style = MaterialTheme.typography.bodySmall.copy(color = TextMuted),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(32.dp))

            PremiumCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        Icons.Default.Email,
                        contentDescription = null,
                        tint = GoldAmber,
                        modifier = Modifier.size(64.dp)
                    )
                    Spacer(modifier = Modifier.height(24.dp))

                    Text(
                        text = "Verify your email to explore the hub features.",
                        style = MaterialTheme.typography.bodyMedium.copy(color = TextLight),
                        textAlign = TextAlign.Center
                    )

                    if (infoMessage != null) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(text = infoMessage!!, color = SuccessGreen, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
                    }

                    if (localError != null) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(text = localError!!, color = ErrorRed, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    if (isLoading) {
                        CircularProgressIndicator(color = GoldAmber)
                    } else {
                        GoldGradientButton(
                            text = "I HAVE VERIFIED",
                            onClick = onVerified,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Resend Code",
                            color = GoldAmber,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clickable {
                                    viewModel.sendEmailVerification(
                                        onSuccess = { infoMessage = "Verification email resent successfully!" },
                                        onFailure = { localError = it }
                                    )
                                }
                                .padding(8.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = "Log Out & Exit",
                color = TextMuted,
                modifier = Modifier
                    .clickable { viewModel.logout(onNavigateBack) }
                    .padding(8.dp)
            )
        }
    }
}

// Convenient state helper for Compose
private fun <T> mutableStateOfNullable(value: T) = mutableStateOf<T>(value)
