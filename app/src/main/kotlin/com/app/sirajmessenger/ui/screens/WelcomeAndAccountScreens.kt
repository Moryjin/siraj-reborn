package com.app.sirajmessenger.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MarkEmailRead
import androidx.compose.material.icons.rounded.MarkEmailUnread
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.sirajmessenger.SirajViewModel
import com.app.sirajmessenger.data.cloud.CloudAuthResult
import com.app.sirajmessenger.data.model.isValidSirajId
import com.app.sirajmessenger.ui.components.LanternBrandEmblem
import com.app.sirajmessenger.ui.components.SirajTopBar
import com.app.sirajmessenger.ui.components.StatusChip
import com.app.sirajmessenger.ui.theme.LocalSirajPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun WelcomeScreen(
    vm: SirajViewModel,
    onGoAccount: () -> Unit,
    onContinueStandalone: () -> Unit,
) {
    val palette = LocalSirajPalette.current
    var showQuickSetup by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var handle by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(palette.background, palette.surface, palette.background),
                ),
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(26.dp))
        LanternBrandEmblem(size = 86.dp)
        Spacer(Modifier.height(18.dp))
        StatusChip(text = "سراج ريبورن · تواصل بلا حدود", mint = true)
        Spacer(Modifier.height(14.dp))
        Text(
            text = "تجربة مسنجر عربية\nأجمل، أسرع، ومتصلة بسراج",
            style = MaterialTheme.typography.headlineLarge,
            color = palette.text,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = "تواصل فوري وسلس مع أصدقائك على سراج، مع ثيمات دردشة متجددة، استطلاعات رأي، قصص يومية، وفقاعات محادثة سريعة.",
            style = MaterialTheme.typography.bodyMedium,
            color = palette.muted,
            textAlign = TextAlign.Center,
        )

        Spacer(Modifier.height(24.dp))

        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            listOf(
                Triple(Icons.Rounded.CloudDone, "حساب سحابي وتأكيد برمز البريد", "سجّل ببريدك الإلكتروني واستمتع بمراسلة فورية ومكالمات آمنة مع أصدقائك."),
                Triple(Icons.Rounded.WifiTethering, "مراسلة قريبة بدون إنترنت", "تواصل مباشرة مع الأجهزة القريبة عبر Wi-Fi أو البلوتوث بضغطة واحدة."),
                Triple(Icons.Rounded.Lock, "خصوصية محلية ونسخ احتياطي مشفّر", "مساحة خاصة مقفلة برمز سري، حظر فوري، ونسخ احتياطي آمن لبياناتك."),
            ).forEach { (icon, title, sub) ->
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = palette.surface,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(palette.primarySoft),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(icon, contentDescription = null, tint = palette.primary, modifier = Modifier.size(20.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(title, style = MaterialTheme.typography.titleMedium, color = palette.text)
                            Text(sub, style = MaterialTheme.typography.bodySmall, color = palette.muted)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))

        if (showQuickSetup) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = palette.surface,
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("إعداد سريع محلي (بدون بريد)", style = MaterialTheme.typography.titleMedium, color = palette.text)
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("الاسم الظاهر") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                    )
                    OutlinedTextField(
                        value = handle,
                        onValueChange = { handle = it },
                        label = { Text("معرّف إنجليزي (اختياري مثل ahmed)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                    )
                    Button(
                        onClick = {
                            vm.completeOnboardingStandalone(name, handle)
                            onContinueStandalone()
                        },
                        shape = RoundedCornerShape(15.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primary,
                            contentColor = palette.primaryInk,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                    ) {
                        Text("دخول إلى مساحتي الآن", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        } else {
            Button(
                onClick = onGoAccount,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.primary,
                    contentColor = palette.primaryInk,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
            ) {
                Icon(Icons.Rounded.MarkEmailRead, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("إنشاء حساب بالبريد الإلكتروني", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = { showQuickSetup = true },
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
            ) {
                Text("الاستخدام المستقل على جهازي فقط", color = palette.text, style = MaterialTheme.typography.labelLarge)
            }
        }
        Spacer(Modifier.height(18.dp))
    }
}

@Composable
fun AccountScreen(
    vm: SirajViewModel,
    onBack: () -> Unit,
    onSignedIn: () -> Unit,
) {
    val palette = LocalSirajPalette.current
    val state by vm.state.collectAsState()
    val isSignedIn by vm.cloudSignedIn.collectAsState()
    val scope = rememberCoroutineScope()

    var createMode by remember { mutableStateOf(state.profile.email.isBlank()) }
    var useOtpLogin by remember { mutableStateOf(false) }
    var verifyStep by remember { mutableStateOf(false) }
    var otpType by remember { mutableStateOf("signup") }

    var name by remember { mutableStateOf(state.profile.name) }
    var sirajId by remember { mutableStateOf(state.profile.sirajId) }
    var email by remember { mutableStateOf(state.profile.email) }
    var password by remember { mutableStateOf("") }
    var otpCode by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf("") }
    var infoMsg by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var cooldown by remember { mutableIntStateOf(0) }

    LaunchedEffect(cooldown) {
        if (cooldown > 0) {
            delay(1000)
            cooldown -= 1
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = palette.primary,
        unfocusedBorderColor = palette.border,
        focusedTextColor = palette.text,
        unfocusedTextColor = palette.text,
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(if (palette.isLiquidGlass) androidx.compose.ui.graphics.Color.Transparent else palette.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        SirajTopBar(
            title = if (verifyStep) "تأكيد البريد الإلكتروني" else "الحساب السحابي",
            onBack = {
                if (verifyStep) {
                    verifyStep = false
                    errorMsg = ""
                } else {
                    onBack()
                }
            },
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = palette.nightCard,
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(RoundedCornerShape(17.dp))
                            .background(palette.primarySoft),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (verifyStep) Icons.Rounded.MarkEmailUnread else Icons.Rounded.CloudDone,
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    StatusChip(text = "حساب سحابي آمن · تأكيد بالبريد", mint = true)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = if (verifyStep) "أدخل رمز التأكيد المرسل لبريدك" else "حساب سراج بالبريد الإلكتروني",
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.nightText,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (verifyStep) {
                            "أرسلنا رسالة تأكيد إلى ${email.trim().lowercase()}. أدخل الرمز الرقمي إن ظهر في الرسالة، أو اضغط رابط التفعيل داخل بريدك ثم اضغط «أكّدت بريدي عبر الرابط»."
                        } else {
                            "افتح حسابك وتلقّ التأكيد عبر البريد الإلكتروني لتتراسل فوراً مع أصدقائك عبر الإنترنت — بدون الحاجة لرقم هاتف."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.nightMuted,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            if (isSignedIn && !verifyStep) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = palette.surface,
                    border = BorderStroke(1.dp, palette.mint),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = palette.mint)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("حسابك السحابي متصل الآن", style = MaterialTheme.typography.titleMedium, color = palette.text)
                            Text(
                                "${state.profile.email} · @${state.profile.sirajId}",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.muted,
                            )
                        }
                        OutlinedButton(
                            onClick = { vm.signOutCloud() },
                            border = BorderStroke(1.dp, palette.danger),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text("خروج", color = palette.danger, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            if (verifyStep) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = palette.surface,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("رمز التأكيد (6 – 8 أرقام)", style = MaterialTheme.typography.labelLarge, color = palette.text)
                        OutlinedTextField(
                            value = otpCode,
                            onValueChange = {
                                otpCode = it.filter { ch -> ch.isDigit() }.take(8)
                                errorMsg = ""
                            },
                            placeholder = {
                                Text(
                                    "000000",
                                    modifier = Modifier.fillMaxWidth(),
                                    textAlign = TextAlign.Center,
                                )
                            },
                            textStyle = MaterialTheme.typography.headlineMedium.copy(
                                textAlign = TextAlign.Center,
                                letterSpacing = 8.sp,
                            ),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            colors = fieldColors,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (infoMsg.isNotBlank()) {
                            Text(infoMsg, color = palette.mint, style = MaterialTheme.typography.bodySmall)
                        }
                        if (errorMsg.isNotBlank()) {
                            Text(errorMsg, color = palette.danger, style = MaterialTheme.typography.bodySmall)
                        }
                        Button(
                            enabled = !busy && otpCode.length >= 6,
                            onClick = {
                                scope.launch {
                                    busy = true
                                    errorMsg = ""
                                    when (
                                        val res = vm.cloud.verifyEmailOtp(
                                            email = email,
                                            token = otpCode,
                                            otpType = otpType,
                                            displayName = if (createMode) name else null,
                                            sirajId = if (createMode) sirajId else null,
                                        )
                                    ) {
                                        is CloudAuthResult.SignedIn -> {
                                            vm.applyCloudSignedIn(
                                                email = res.email,
                                                displayName = res.profile?.displayName ?: name,
                                                sirajId = res.profile?.sirajId ?: sirajId,
                                            )
                                            onSignedIn()
                                        }
                                        is CloudAuthResult.Error -> errorMsg = res.message
                                        is CloudAuthResult.NeedsVerification -> errorMsg = "أدخل الرمز الصحيح من البريد."
                                    }
                                    busy = false
                                }
                            },
                            shape = RoundedCornerShape(15.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.primary,
                                contentColor = palette.primaryInk,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp),
                        ) {
                            if (busy) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), color = palette.primaryInk, strokeWidth = 2.dp)
                            } else {
                                Text("تأكيد الرمز وتفعيل الحساب", style = MaterialTheme.typography.titleMedium)
                            }
                        }

                        if (password.length >= 6) {
                            OutlinedButton(
                                enabled = !busy,
                                onClick = {
                                    scope.launch {
                                        busy = true
                                        errorMsg = ""
                                        when (
                                            val res = vm.cloud.signInWithPassword(
                                                email = email,
                                                password = password,
                                                displayName = if (createMode) name.trim() else null,
                                                sirajId = if (createMode) sirajId.trim() else null,
                                            )
                                        ) {
                                            is CloudAuthResult.SignedIn -> {
                                                vm.applyCloudSignedIn(
                                                    email = res.email,
                                                    displayName = res.profile?.displayName ?: name,
                                                    sirajId = res.profile?.sirajId ?: sirajId,
                                                )
                                                onSignedIn()
                                            }
                                            is CloudAuthResult.NeedsVerification -> {
                                                errorMsg = "لم يُؤكَّد البريد بعد — افتح رسالة سراج في بريدك واضغط رابط التأكيد أولاً ثم حاول مجدداً."
                                            }
                                            is CloudAuthResult.Error -> errorMsg = res.message
                                        }
                                        busy = false
                                    }
                                },
                                border = BorderStroke(1.dp, palette.mint),
                                shape = RoundedCornerShape(15.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.MarkEmailRead,
                                    contentDescription = null,
                                    tint = palette.mint,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "أكّدت بريدي عبر الرابط في الرسالة — دخول الآن",
                                    color = palette.mint,
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                        }

                        TextButton(
                            enabled = !busy && cooldown == 0,
                            onClick = {
                                scope.launch {
                                    busy = true
                                    errorMsg = ""
                                    val r = if (otpType == "signup") vm.cloud.resendSignupOtp(email) else vm.cloud.sendLoginOtp(email)
                                    r.onSuccess {
                                        cooldown = 60
                                        infoMsg = "أعدنا إرسال رمز جديد إلى بريدك الإلكتروني."
                                    }.onFailure {
                                        errorMsg = it.message ?: "تعذر إعادة الإرسال."
                                    }
                                    busy = false
                                }
                            },
                            modifier = Modifier.align(Alignment.CenterHorizontally),
                        ) {
                            Text(
                                text = if (cooldown > 0) "إعادة الإرسال بعد $cooldown ثانية" else "إعادة إرسال رمز التأكيد",
                                color = if (cooldown > 0) palette.muted else palette.primary,
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(15.dp))
                        .background(palette.elevated)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    listOf(true to "إنشاء حساب", false to "تسجيل الدخول").forEach { (isCreate, lbl) ->
                        val active = createMode == isCreate
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (active) palette.surface else androidx.compose.ui.graphics.Color.Transparent)
                                .clickable {
                                    createMode = isCreate
                                    errorMsg = ""
                                    infoMsg = ""
                                }
                                .padding(vertical = 11.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = lbl,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (active) palette.primary else palette.muted,
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = palette.surface,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (createMode) {
                            OutlinedTextField(
                                value = name,
                                onValueChange = { name = it; errorMsg = "" },
                                label = { Text("الاسم الظاهر") },
                                singleLine = true,
                                colors = fieldColors,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = sirajId,
                                onValueChange = { sirajId = it.lowercase().filter { c -> c.isLetterOrDigit() || c in "._-" }; errorMsg = "" },
                                label = { Text("معرّف سراج الإنجليزي (مثل ahmed.ly)") },
                                prefix = { Text("@", color = palette.primary, fontWeight = FontWeight.Bold) },
                                singleLine = true,
                                colors = fieldColors,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                listOf(false to "بكلمة المرور", true to "برمز عبر البريد (OTP)").forEach { (otpOpt, lbl) ->
                                    val active = useOtpLogin == otpOpt
                                    Surface(
                                        onClick = { useOtpLogin = otpOpt; errorMsg = "" },
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (active) palette.primarySoft else palette.elevated,
                                        border = BorderStroke(1.dp, if (active) palette.primary else palette.border),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Text(
                                            text = lbl,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (active) palette.primary else palette.muted,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(vertical = 10.dp),
                                        )
                                    }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = email,
                            onValueChange = { email = it; errorMsg = "" },
                            label = { Text("البريد الإلكتروني") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            singleLine = true,
                            colors = fieldColors,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )

                        if (createMode || !useOtpLogin) {
                            OutlinedTextField(
                                value = password,
                                onValueChange = { password = it; errorMsg = "" },
                                label = { Text("كلمة المرور (6 أحرف على الأقل)") },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                colors = fieldColors,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        if (errorMsg.isNotBlank()) {
                            Text(errorMsg, color = palette.danger, style = MaterialTheme.typography.bodySmall)
                        }
                        if (infoMsg.isNotBlank()) {
                            Text(infoMsg, color = palette.mint, style = MaterialTheme.typography.bodySmall)
                        }

                        Button(
                            enabled = !busy,
                            onClick = {
                                val cleanEmail = email.trim().lowercase()
                                if (!Regex("^\\S+@\\S+\\.\\S+$").matches(cleanEmail)) {
                                    errorMsg = "أدخل بريداً إلكترونياً صحيحاً."
                                    return@Button
                                }
                                if ((createMode || !useOtpLogin) && password.length < 6) {
                                    errorMsg = "كلمة المرور يجب أن تكون 6 أحرف على الأقل."
                                    return@Button
                                }
                                if (createMode && name.trim().length < 2) {
                                    errorMsg = "أدخل اسماً ظاهراً لا يقل عن حرفين."
                                    return@Button
                                }
                                if (createMode && !isValidSirajId(sirajId)) {
                                    errorMsg = "اختر معرّفاً إنجليزياً صحيحاً (أحرف إنجليزية وأرقام فقط، حرفان على الأقل)."
                                    return@Button
                                }

                                scope.launch {
                                    busy = true
                                    errorMsg = ""
                                    if (!createMode && useOtpLogin) {
                                        vm.cloud.sendLoginOtp(cleanEmail)
                                            .onSuccess {
                                                otpType = "email"
                                                otpCode = ""
                                                cooldown = 60
                                                infoMsg = "أرسلنا رمز الدخول إلى بريدك الإلكتروني."
                                                verifyStep = true
                                            }
                                            .onFailure { errorMsg = it.message ?: "تعذر إرسال الرمز." }
                                    } else {
                                        val res = if (createMode) {
                                            vm.cloud.signUp(cleanEmail, password, name.trim(), sirajId.trim())
                                        } else {
                                            vm.cloud.signInWithPassword(cleanEmail, password)
                                        }
                                        when (res) {
                                            is CloudAuthResult.SignedIn -> {
                                                vm.applyCloudSignedIn(
                                                    email = res.email,
                                                    displayName = res.profile?.displayName ?: name,
                                                    sirajId = res.profile?.sirajId ?: sirajId,
                                                )
                                                onSignedIn()
                                            }
                                            is CloudAuthResult.NeedsVerification -> {
                                                otpType = res.otpType
                                                otpCode = ""
                                                cooldown = 60
                                                infoMsg = "أرسلنا رمز تأكيد إلى $cleanEmail."
                                                verifyStep = true
                                            }
                                            is CloudAuthResult.Error -> errorMsg = res.message
                                        }
                                    }
                                    busy = false
                                }
                            },
                            shape = RoundedCornerShape(15.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.primary,
                                contentColor = palette.primaryInk,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp),
                        ) {
                            if (busy) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), color = palette.primaryInk, strokeWidth = 2.dp)
                            } else {
                                Text(
                                    text = when {
                                        createMode -> "إنشاء الحساب وإرسال رمز التأكيد"
                                        useOtpLogin -> "إرسال رمز الدخول لبريدي"
                                        else -> "تسجيل الدخول"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                )
                            }
                        }
                        if (!createMode && !useOtpLogin) {
                            TextButton(
                                enabled = !busy,
                                onClick = {
                                    val cleanEmail = email.trim().lowercase()
                                    if (!Regex("^\\S+@\\S+\\.\\S+$").matches(cleanEmail)) {
                                        errorMsg = "أدخل بريدك الإلكتروني أولاً لإرسال رابط استعادة كلمة المرور."
                                        return@TextButton
                                    }
                                    scope.launch {
                                        busy = true
                                        errorMsg = ""
                                        vm.cloud.requestPasswordRecovery(cleanEmail)
                                            .onSuccess {
                                                infoMsg = "أرسلنا رابط إعادة تعيين كلمة المرور إلى $cleanEmail."
                                            }
                                            .onFailure {
                                                errorMsg = it.message ?: "تعذر إرسال رابط الاستعادة."
                                            }
                                        busy = false
                                    }
                                },
                                modifier = Modifier.align(Alignment.CenterHorizontally),
                            ) {
                                Text(
                                    "نسيت كلمة المرور؟ استعادة عبر البريد",
                                    color = palette.primary,
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}
