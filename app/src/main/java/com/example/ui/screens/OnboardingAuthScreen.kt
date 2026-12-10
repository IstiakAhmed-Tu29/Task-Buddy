package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.auth.onGoogleSignInClicked
import com.example.i18n.AppLanguage
import com.example.i18n.LocalAppLanguage
import com.example.i18n.localizedString
import com.example.i18n.tr
import com.example.ui.components.FittedSingleLineText
import com.example.ui.theme.LocalExtendedColors
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

private data class OnboardingPillarSlide(
    val stepIndex: String,
    val badgeRes: Int,
    val titleRes: Int,
    val descRes: Int,
    val icon: ImageVector,
    val accentColor: Color
)

@Composable
fun OnboardingAuthScreen(
    onAuthSuccess: () -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit = {}
) {
    val ext = LocalExtendedColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lazyCredentialManager = remember(context) {
        lazy(LazyThreadSafetyMode.NONE) { CredentialManager.create(context) }
    }
    val currentLanguage = LocalAppLanguage.current

    var activeButtonTag by remember { mutableStateOf<String?>(null) }
    var statusBannerError by remember { mutableStateOf<String?>(null) }
    val isLoading = activeButtonTag != null

    val slides = remember(ext) {
        listOf(
            OnboardingPillarSlide(
                stepIndex = "01",
                badgeRes = R.string.auth_pill_tasks,
                titleRes = R.string.auth_slide_1_title,
                descRes = R.string.auth_slide_1_desc,
                icon = Icons.Rounded.TaskAlt,
                accentColor = ext.primaryAccent
            ),
            OnboardingPillarSlide(
                stepIndex = "02",
                badgeRes = R.string.auth_pill_milestones,
                titleRes = R.string.auth_slide_2_title,
                descRes = R.string.auth_slide_2_desc,
                icon = Icons.Rounded.Flag,
                accentColor = ext.secondaryAccent
            ),
            OnboardingPillarSlide(
                stepIndex = "03",
                badgeRes = R.string.auth_pill_cloud,
                titleRes = R.string.auth_slide_3_title,
                descRes = R.string.auth_slide_3_desc,
                icon = Icons.Rounded.CloudDone,
                accentColor = ext.success
            )
        )
    }
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { slides.size })

    fun launchGoogleAuth(buttonKey: String) {
        if (isLoading) return
        statusBannerError = null
        activeButtonTag = buttonKey
        onGoogleSignInClicked(
            context = context,
            credentialManager = lazyCredentialManager.value,
            rememberMe = true,
            onAuthSuccess = {
                activeButtonTag = null
                onAuthSuccess()
            },
            onAuthError = { msg ->
                activeButtonTag = null
                statusBannerError = msg
            },
            scope = scope,
            onAuthCancelled = {
                activeButtonTag = null
                statusBannerError = context.localizedString(R.string.auth_cancelled)
            }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF050710),
                        ext.primaryBackground,
                        Color(0xFF0B1124)
                    )
                )
            )
            .drawBehind {
                // Stationary architectural upper-right light wash
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            ext.primaryAccent.copy(alpha = 0.22f),
                            ext.secondaryAccent.copy(alpha = 0.08f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.85f, size.height * 0.14f),
                        radius = size.minDimension * 0.80f
                    ),
                    center = Offset(size.width * 0.85f, size.height * 0.14f),
                    radius = size.minDimension * 0.80f
                )
                // Soft lower ambient wash framing the auth card
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            ext.secondaryAccent.copy(alpha = 0.12f),
                            ext.primaryAccent.copy(alpha = 0.05f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.50f, size.height * 0.82f),
                        radius = size.minDimension * 0.72f
                    ),
                    center = Offset(size.width * 0.50f, size.height * 0.82f),
                    radius = size.minDimension * 0.72f
                )
                // Crisp subtle geometric horizon ring in top-left quadrant
                drawCircle(
                    color = Color.White.copy(alpha = 0.03f),
                    radius = size.minDimension * 0.48f,
                    center = Offset(size.width * 0.12f, size.height * 0.22f),
                    style = Stroke(width = 1.dp.toPx())
                )
            },
        contentAlignment = Alignment.TopCenter
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            val extraSpace = (maxHeight - 600.dp).coerceAtLeast(0.dp)
            val gapAfterBrand = (extraSpace * 0.26f).coerceIn(22.dp, 68.dp)
            val gapAfterTagline = (extraSpace * 0.18f).coerceIn(18.dp, 46.dp)
            val gapAfterPager = (extraSpace * 0.22f).coerceIn(20.dp, 58.dp)
            val bottomBreathing = (extraSpace * 0.16f).coerceIn(18.dp, 44.dp)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(top = 14.dp, bottom = bottomBreathing),
                verticalArrangement = Arrangement.Top
            ) {
                // Top Editorial Canvas
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.Top
                ) {
                // Top Brand Lockup + Language Switcher
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(ext.primaryAccent, ext.secondaryAccent)
                                    )
                                )
                                .border(
                                    width = 1.dp,
                                    color = Color.White.copy(alpha = 0.30f),
                                    shape = RoundedCornerShape(12.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = tr(R.string.onboarding_hero_desc),
                                tint = Color.White,
                                modifier = Modifier.size(21.dp)
                            )
                        }

                        val brandParts = tr(R.string.app_name).split(" ", limit = 2)
                        Text(
                            text = buildAnnotatedString {
                                withStyle(SpanStyle(color = ext.primaryText)) {
                                    append(brandParts.firstOrNull().orEmpty())
                                }
                                if (brandParts.size > 1) {
                                    append(" ")
                                    withStyle(SpanStyle(color = ext.primaryAccent)) {
                                        append(brandParts[1])
                                    }
                                }
                            },
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = 21.sp,
                                letterSpacing = (-0.4).sp
                            ),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            modifier = Modifier.testTag("auth_app_name")
                        )
                    }

                    val nextLang = if (currentLanguage == AppLanguage.ENGLISH) AppLanguage.BANGLA else AppLanguage.ENGLISH
                    val langInteraction = remember { MutableInteractionSource() }
                    val langPressed by langInteraction.collectIsPressedAsState()
                    val langScale by animateFloatAsState(
                        targetValue = if (langPressed) 0.95f else 1f,
                        animationSpec = spring(stiffness = Spring.StiffnessMedium),
                        label = "langScale"
                    )
                    Surface(
                        color = ext.cardBackground.copy(alpha = 0.86f),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, ext.borderSubtle),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .graphicsLayer {
                                scaleX = langScale
                                scaleY = langScale
                            }
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(
                                interactionSource = langInteraction,
                                indication = ripple(),
                                role = Role.Button
                            ) { onSelectLanguage(nextLang) }
                            .testTag("auth_language_toggle")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Translate,
                                contentDescription = tr(R.string.settings_language),
                                tint = ext.primaryAccent,
                                modifier = Modifier.size(15.dp)
                            )
                            FittedSingleLineText(
                                text = if (currentLanguage == AppLanguage.ENGLISH) "বাংলা" else "English",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = ext.primaryText
                            )
                        }
                    }
                }

                Spacer(Modifier.height(gapAfterBrand))

                // Editorial Left-Aligned Headline + Tagline
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = tr(R.string.auth_headline_editorial),
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontSize = 32.sp,
                            lineHeight = 38.sp,
                            letterSpacing = (-0.7).sp
                        ),
                        fontWeight = FontWeight.Bold,
                        color = ext.primaryText
                    )
                    Text(
                        text = tr(R.string.app_tagline),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 14.5.sp,
                            lineHeight = 20.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = ext.secondaryText,
                        modifier = Modifier.testTag("auth_app_tagline")
                    )
                }

                Spacer(Modifier.height(gapAfterTagline))

                // Interactive Swipeable Product Pillar Carousel + Tappable Tabs/Indicators
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalPager(
                        state = pagerState,
                        contentPadding = PaddingValues(horizontal = 22.dp),
                        pageSpacing = 12.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_feature_pager")
                    ) { pageIndex ->
                        val slide = slides[pageIndex]
                        val pageOffset = (
                            (pagerState.currentPage - pageIndex) + pagerState.currentPageOffsetFraction
                            ).absoluteValue.coerceIn(0f, 1f)
                        val cardScale = 1f - (0.04f * pageOffset)
                        val cardAlpha = 1f - (0.35f * pageOffset)

                        Surface(
                            color = ext.cardBackground.copy(alpha = 0.90f),
                            shape = RoundedCornerShape(24.dp),
                            border = BorderStroke(
                                width = 1.dp,
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        slide.accentColor.copy(alpha = 0.45f),
                                        ext.borderSubtle.copy(alpha = 0.8f)
                                    )
                                )
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .graphicsLayer {
                                    scaleX = cardScale
                                    scaleY = cardScale
                                    alpha = cardAlpha
                                }
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        Brush.linearGradient(
                                            colors = listOf(
                                                slide.accentColor.copy(alpha = 0.12f),
                                                Color.Transparent
                                            )
                                        )
                                    )
                                    .padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(slide.accentColor.copy(alpha = 0.18f))
                                                .border(
                                                    width = 1.dp,
                                                    color = slide.accentColor.copy(alpha = 0.36f),
                                                    shape = RoundedCornerShape(12.dp)
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = slide.icon,
                                                contentDescription = null,
                                                tint = slide.accentColor,
                                                modifier = Modifier.size(21.dp)
                                            )
                                        }
                                        Surface(
                                            color = slide.accentColor.copy(alpha = 0.14f),
                                            shape = RoundedCornerShape(999.dp)
                                        ) {
                                            FittedSingleLineText(
                                                text = tr(slide.badgeRes),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = slide.accentColor,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                            )
                                        }
                                    }

                                    Text(
                                        text = slide.stepIndex,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ext.secondaryText.copy(alpha = 0.65f)
                                    )
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Text(
                                        text = tr(slide.titleRes),
                                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp),
                                        fontWeight = FontWeight.Bold,
                                        color = ext.primaryText
                                    )
                                    Text(
                                        text = tr(slide.descRes),
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontSize = 13.sp,
                                            lineHeight = 18.5.sp
                                        ),
                                        color = ext.secondaryText,
                                        maxLines = 3
                                    )
                                }
                            }
                        }
                    }

                    // Tappable Animated Pager Pill Indicators
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 22.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        slides.forEachIndexed { index, slide ->
                            val selected = pagerState.currentPage == index
                            val pillWidth by animateDpAsState(
                                targetValue = if (selected) 26.dp else 8.dp,
                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                label = "pillW"
                            )
                            val pillColor by animateColorAsState(
                                targetValue = if (selected) slide.accentColor else ext.borderSubtle,
                                label = "pillColor"
                            )
                            Box(
                                modifier = Modifier
                                    .height(7.dp)
                                    .width(pillWidth)
                                    .clip(CircleShape)
                                    .background(pillColor)
                                    .clickable {
                                        scope.launch { pagerState.animateScrollToPage(index) }
                                    }
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(gapAfterPager))

            // Elevated Glass Auth Card positioned cleanly in the lower section
            Surface(
                color = Color(0xFF0D1426),
                shape = RoundedCornerShape(28.dp),
                border = BorderStroke(
                    width = 1.dp,
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            ext.borderSubtle.copy(alpha = 0.50f),
                            ext.primaryAccent.copy(alpha = 0.45f),
                            ext.secondaryAccent.copy(alpha = 0.45f),
                            ext.borderSubtle.copy(alpha = 0.50f)
                        )
                    )
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {

                    Text(
                        text = tr(R.string.auth_sheet_prompt),
                        style = MaterialTheme.typography.labelLarge,
                        color = ext.secondaryText,
                        textAlign = TextAlign.Center
                    )

                    AnimatedVisibility(
                        visible = statusBannerError != null,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        Surface(
                            color = ext.danger.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, ext.danger.copy(alpha = 0.40f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = statusBannerError ?: "",
                                color = ext.danger,
                                style = MaterialTheme.typography.bodySmall,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    IdenticalGoogleGradientButton(
                        label = tr(R.string.auth_sign_up_google),
                        isBusy = activeButtonTag == "signup",
                        enabled = !isLoading,
                        onClick = { launchGoogleAuth("signup") },
                        testTagName = "google_signup_button"
                    )

                    IdenticalGoogleGradientButton(
                        label = tr(R.string.auth_existing_login),
                        isBusy = activeButtonTag == "login",
                        enabled = !isLoading,
                        onClick = { launchGoogleAuth("login") },
                        testTagName = "google_login_button"
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = ext.success,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        FittedSingleLineText(
                            text = tr(R.string.auth_sync_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.secondaryText,
                            minFontSize = 8.sp
                        )
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun IdenticalGoogleGradientButton(
    label: String,
    isBusy: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    testTagName: String
) {
    val ext = LocalExtendedColors.current
    val shape = RoundedCornerShape(16.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.978f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium),
        label = "btnScale"
    )

    val gradientBrush = remember(ext.primaryAccent, ext.secondaryAccent) {
        Brush.horizontalGradient(
            colors = listOf(
                ext.primaryAccent,
                Color(0xFF6B6BFF),
                ext.secondaryAccent
            )
        )
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(shape)
            .background(
                brush = gradientBrush,
                alpha = if (enabled || isBusy) 1f else 0.55f
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.34f),
                        Color.White.copy(alpha = 0.08f)
                    )
                ),
                shape = shape
            )
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = Color.White),
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            )
            .testTag(testTagName),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            if (isBusy) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = Color.White,
                        strokeWidth = 2.5.dp
                    )
                    Spacer(Modifier.width(12.dp))
                    FittedSingleLineText(
                        text = tr(R.string.auth_signing_in),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                }
            } else {
                Surface(
                    color = Color.White,
                    shape = CircleShape,
                    modifier = Modifier.size(30.dp)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        GoogleGIcon(modifier = Modifier.size(17.dp))
                    }
                }
                Spacer(Modifier.width(12.dp))
                FittedSingleLineText(
                    text = label,
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    minFontSize = 10.5.sp,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun GoogleGIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = size.minDimension * 0.20f
        val inset = stroke / 2f
        val arcSize = Size(size.width - stroke, size.height - stroke)
        val topLeft = Offset(inset, inset)

        drawArc(
            color = Color(0xFFEA4335),
            startAngle = -145f,
            sweepAngle = 105f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Butt)
        )
        drawArc(
            color = Color(0xFFFBBC05),
            startAngle = 145f,
            sweepAngle = 70f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Butt)
        )
        drawArc(
            color = Color(0xFF34A853),
            startAngle = 45f,
            sweepAngle = 100f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Butt)
        )
        drawArc(
            color = Color(0xFF4285F4),
            startAngle = -5f,
            sweepAngle = 55f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Butt)
        )
        drawLine(
            color = Color(0xFF4285F4),
            start = Offset(size.width * 0.52f, size.height * 0.5f),
            end = Offset(size.width * 0.94f, size.height * 0.5f),
            strokeWidth = stroke,
            cap = StrokeCap.Butt
        )
    }
}
