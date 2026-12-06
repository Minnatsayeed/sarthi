package com.sarthi.app.ui.actions

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun ActionConfirmationScreen(
    intent: String,
    recipient: String,
    messageContent: String? = null,
    onConfirm: () -> Unit,
    onCancel: () -> Unit
) {
    val isCall = intent == "MAKE_CALL"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF8F4FC))
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = if (isCall) "📞" else "💬",
            fontSize = 58.sp
        )

        Spacer(modifier = Modifier.height(22.dp))

        Text(
            text = if (isCall) "Confirm Phone Call" else "Confirm Message",
            fontSize = 25.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF30263B),
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(24.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Color.White,
                    RoundedCornerShape(18.dp)
                )
                .padding(20.dp)
        ) {
            Text(
                text = if (isCall) "You are about to call:" else "Send message to:",
                fontSize = 16.sp,
                color = Color(0xFF82778C)
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = recipient,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF30263B)
            )

            if (!isCall && !messageContent.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(18.dp))

                Text(
                    text = "Message:",
                    fontSize = 16.sp,
                    color = Color(0xFF82778C)
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = messageContent,
                    fontSize = 17.sp,
                    color = Color(0xFF30263B)
                )
            }
        }

        Spacer(modifier = Modifier.height(30.dp))

        Text(
            text = "Please check the details carefully before proceeding.",
            fontSize = 15.sp,
            color = Color(0xFF665477),
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = onConfirm,
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp),
            shape = RoundedCornerShape(30.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF8548C9)
            )
        ) {
            Text(
                text = if (isCall) "Confirm & Call" else "Confirm & Send",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        OutlinedButton(
            onClick = onCancel,
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp),
            shape = RoundedCornerShape(30.dp)
        ) {
            Text(
                text = "Cancel",
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF7043AD)
            )
        }
    }
}