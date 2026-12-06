
package com.sarthi.app.ui.contacts

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.sarthi.app.ContactHelper
import com.sarthi.app.ContactInfo
import androidx.compose.ui.graphics.Color

@Composable
fun ContactSelectionScreen(
    onContactSelected: (ContactInfo) -> Unit,
    onBackClick: () -> Unit
) {
    val context = LocalContext.current

    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_CONTACTS
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    var contacts by remember { mutableStateOf(emptyList<ContactInfo>()) }
    var searchQuery by remember { mutableStateOf("") }
    var permissionDenied by remember { mutableStateOf(false) }

    fun loadContacts() {
        contacts = ContactHelper.getContacts(context)
    }

    val permissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            hasPermission = granted
            permissionDenied = !granted

            if (granted) {
                loadContacts()
            }
        }

    LaunchedEffect(Unit) {
        if (hasPermission) {
            loadContacts()
        }
    }

    val filteredContacts = if (searchQuery.any { it.isDigit() }) {
        contacts.filter {
            it.phoneNumber.contains(searchQuery, ignoreCase = true)
        }
    } else {
        ContactHelper.findMatchingContacts(
            contacts = contacts,
            recipientName = searchQuery
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        TextButton(onClick = onBackClick) {
            Text(
                text = "Back",
                color = Color(0xFF30263B)
            )
        }
        Text(
            text = "Select a Contact",
            style = MaterialTheme.typography.headlineSmall
        )

        Spacer(modifier = Modifier.height(16.dp))

        if (!hasPermission) {
            Text(
                text = if (permissionDenied) {
                    "Contact permission was denied. Allow access to select a contact."
                } else {
                    "Allow Sarathi to access your contacts so you can choose a person."
                }
            )

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = {
                    permissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                }
            ) {
                Text("Allow Contact Access")
            }
        } else {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = {
                    Text("Search name or phone number")
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color(0xFF30263B),
                    unfocusedTextColor = Color(0xFF30263B),
                    focusedLabelColor = Color(0xFF7043AD),
                    unfocusedLabelColor = Color(0xFF554866),
                    cursorColor = Color(0xFF7043AD),
                    focusedBorderColor = Color(0xFF7043AD),
                    unfocusedBorderColor = Color(0xFF82778C)
                )
            )

            Spacer(modifier = Modifier.height(12.dp))

            if (filteredContacts.isEmpty()) {
                Text(
                    if (contacts.isEmpty()) {
                        "No contacts found."
                    } else {
                        "No matching contacts."
                    }
                )
            } else {
                LazyColumn {
                    items(filteredContacts) { contact ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onContactSelected(contact)
                                }
                                .padding(vertical = 12.dp)
                        ) {
                            Text(
                                text = contact.name,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = contact.phoneNumber,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }

                        HorizontalDivider()
                    }
                }
            }
        }
    }
}


