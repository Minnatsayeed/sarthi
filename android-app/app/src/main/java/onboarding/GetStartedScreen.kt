
package com.sarthi.app.ui.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun GetStartedScreen(
    onGetStartedClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFFE8E0FF),
                        Color(0xFFEAF0FF),
                        Color(0xFFF8EAF5)
                    )
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {

            // Large glossy orb
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.TopCenter
            ) {
                Box(
                    modifier = Modifier
                        .offset(y = 35.dp)
                        .size(340.dp)
                ) {
                    // Soft outer glow
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        Color(0x88B78AFF),
                                        Color(0x33C7B0FF),
                                        Color.Transparent
                                    )
                                ),
                                CircleShape
                            )
                    )

                    // Main glossy orb
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        Color(0xFFFFFFFF),
                                        Color(0xFFEADFFF),
                                        Color(0xFFD0A5FF),
                                        Color(0xFF9A4DFA),
                                        Color(0xFF7929D8),
                                        Color(0xFFC8B5FF)
                                    ),
                                    center = Offset(115f, 100f),
                                    radius = 520f
                                ),
                                CircleShape
                            )
                    )

                    // Glossy highlight
                    Box(
                        modifier = Modifier
                            .offset(x = 25.dp, y = 28.dp)
                            .size(width = 225.dp, height = 150.dp)
                            .graphicsLayer {
                                rotationZ = -32f
                            }
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        Color(0xCCFFFFFF),
                                        Color(0x66F6E9FF),
                                        Color.Transparent
                                    )
                                ),
                                CircleShape
                            )
                    )

                    // Soft flowing reflection
                    Box(
                        modifier = Modifier
                            .offset(x = 105.dp, y = 145.dp)
                            .size(width = 180.dp, height = 65.dp)
                            .graphicsLayer {
                                rotationZ = -38f
                            }
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color(0x66FFFFFF),
                                        Color(0x22FFFFFF),
                                        Color.Transparent
                                    )
                                ),
                                RoundedCornerShape(50)
                            )
                    )
                }
            }

            // Welcome text and button
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Speak Freely, Capture\nEvery Thought.",
                    fontSize = 27.sp,
                    lineHeight = 36.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF29243B),
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Your ideas, questions and thoughts.\nJust speak — Sarathi is here to listen.",
                    fontSize = 15.sp,
                    lineHeight = 23.sp,
                    color = Color(0xFF777087),
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(30.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(62.dp)
                        .clip(RoundedCornerShape(50.dp))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    Color(0xFFCB8AF0),
                                    Color(0xFFAA62DF),
                                    Color(0xFF8548C9)
                                )
                            )
                        )
                        .clickable {
                            onGetStartedClick()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Get Started",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}
