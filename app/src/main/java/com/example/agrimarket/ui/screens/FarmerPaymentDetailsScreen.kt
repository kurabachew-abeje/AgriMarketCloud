package com.example.agrimarket.ui.screens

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.agrimarket.data.location.EthiopianAdministrativeAreas
import com.example.agrimarket.viewmodel.FarmerPaymentDetailsLoadState
import com.example.agrimarket.viewmodel.FarmerPaymentDetailsViewModel

private val PaymentFarmerGreen = Color(0xFF1B7A4C)
private val PaymentFarmerSurface = Color(0xFFF2F6EF)

@Composable
fun FarmerPaymentDetailsScreen(
    onBack: () -> Unit,
    viewModel: FarmerPaymentDetailsViewModel = viewModel()
) {
    var selectingRegion by remember { mutableStateOf(false) }
    var selectingZone by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { viewModel.load() }

    Column(
        Modifier.fillMaxSize().background(PaymentFarmerSurface)
            .verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Surface(shape = CircleShape, color = Color.White, shadowElevation = 2.dp) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = PaymentFarmerGreen)
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Payment & contact", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(
                    when {
                        viewModel.loadState == FarmerPaymentDetailsLoadState.Loading -> "Checking for saved details…"
                        viewModel.loadState == FarmerPaymentDetailsLoadState.Error -> "Your saved details could not be confirmed."
                        viewModel.loadState == FarmerPaymentDetailsLoadState.Saved && !viewModel.isEditing -> "Your saved details for buyer requests."
                        viewModel.loadState == FarmerPaymentDetailsLoadState.Saved -> "Update the details buyers use to contact you."
                        else -> "Add the details buyers need to arrange payment and pickup."
                    },
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        when (viewModel.loadState) {
            FarmerPaymentDetailsLoadState.Loading -> {
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 48.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(color = PaymentFarmerGreen)
                    Text("Loading your saved details…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            FarmerPaymentDetailsLoadState.Error -> {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFDEBEC))
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            viewModel.message ?: "Could not load your saved details. Check your connection and try again.",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyLarge
                        )
                        OutlinedButton(onClick = viewModel::load, enabled = !viewModel.isLoading) {
                            Text("Try again")
                        }
                    }
                }
            }
            FarmerPaymentDetailsLoadState.Saved -> {
                if (!viewModel.isEditing) {
                    viewModel.message?.takeIf { !viewModel.isError }?.let { message ->
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFE2F2E8))
                        ) {
                            Text(message, Modifier.padding(horizontal = 16.dp, vertical = 12.dp), color = PaymentFarmerGreen)
                        }
                    }
                    SavedPaymentDetailsCard(viewModel)
                    OutlinedButton(
                        onClick = viewModel::beginEditing,
                        modifier = Modifier.fillMaxWidth().height(54.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, tint = PaymentFarmerGreen)
                        Spacer(Modifier.width(8.dp))
                        Text("Edit details", color = PaymentFarmerGreen, fontWeight = FontWeight.Bold)
                    }
                } else {
                    PaymentDetailsForm(
                        viewModel = viewModel,
                        onChooseRegion = { selectingRegion = true },
                        onChooseZone = { selectingZone = true }
                    )
                    Text(
                        "Payment is arranged directly between you and the buyer. The app does not collect or verify payment.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    viewModel.message?.let {
                        Text(it, color = if (viewModel.isError) MaterialTheme.colorScheme.error else PaymentFarmerGreen)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedButton(
                            onClick = viewModel::cancelEditing,
                            modifier = Modifier.weight(1f).height(54.dp),
                            enabled = !viewModel.isSaving,
                            shape = RoundedCornerShape(16.dp)
                        ) { Text("Cancel") }
                        SaveDetailsButton(viewModel, Modifier.weight(1f))
                    }
                }
            }
            FarmerPaymentDetailsLoadState.Empty -> {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFE6F1E7))
                ) {
                    Text(
                        "No details saved yet. Complete each field below to make your contact and location available to buyers with your products in their cart.",
                        Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF245D3D)
                    )
                }
                PaymentDetailsForm(
                    viewModel = viewModel,
                    onChooseRegion = { selectingRegion = true },
                    onChooseZone = { selectingZone = true }
                )
                Text(
                    "Payment is arranged directly between you and the buyer. The app does not collect or verify payment.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                viewModel.message?.let {
                    Text(it, color = if (viewModel.isError) MaterialTheme.colorScheme.error else PaymentFarmerGreen)
                }
                SaveDetailsButton(viewModel, Modifier.fillMaxWidth())
            }
        }
        Spacer(Modifier.height(8.dp))
    }

    if (selectingRegion) {
        AddressChoiceDialog(
            title = "Choose your region",
            choices = EthiopianAdministrativeAreas.regions,
            selected = viewModel.addressRegion,
            onDismiss = { selectingRegion = false },
            onSelect = { viewModel.selectAddressRegion(it); selectingRegion = false }
        )
    }
    if (selectingZone) {
        AddressChoiceDialog(
            title = "Choose your zone",
            choices = EthiopianAdministrativeAreas.zonesByRegion[viewModel.addressRegion].orEmpty(),
            selected = viewModel.addressZone,
            onDismiss = { selectingZone = false },
            onSelect = { viewModel.selectAddressZone(it); selectingZone = false }
        )
    }
}

@Composable
private fun SaveDetailsButton(viewModel: FarmerPaymentDetailsViewModel, modifier: Modifier) {
    Button(
        onClick = viewModel::save,
        modifier = modifier.height(54.dp),
        enabled = !viewModel.isLoading && !viewModel.isSaving,
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = PaymentFarmerGreen)
    ) {
        if (viewModel.isSaving) {
            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
        } else {
            Text("Save details", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun PaymentDetailsForm(
    viewModel: FarmerPaymentDetailsViewModel,
    onChooseRegion: () -> Unit,
    onChooseZone: () -> Unit
) {
    Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("Contact & payment", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = PaymentFarmerGreen)
            OutlinedTextField(
                value = viewModel.contactPhone,
                onValueChange = viewModel::updateContactPhone,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Phone number *") },
                leadingIcon = { Icon(Icons.Default.Phone, null) },
                singleLine = true,
                enabled = !viewModel.isSaving
            )
            OutlinedTextField(
                value = viewModel.telebirrNumber,
                onValueChange = viewModel::updateTelebirr,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Telebirr number *") },
                singleLine = true,
                enabled = !viewModel.isSaving
            )
            OutlinedTextField(
                value = viewModel.cbeAccountName,
                onValueChange = viewModel::updateCbeAccountName,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("CBE account holder name *") },
                leadingIcon = { Icon(Icons.Default.AccountBalance, null) },
                singleLine = true,
                enabled = !viewModel.isSaving
            )
            OutlinedTextField(
                value = viewModel.cbeAccountNumber,
                onValueChange = viewModel::updateCbeAccountNumber,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("CBE account number *") },
                singleLine = true,
                enabled = !viewModel.isSaving
            )
        }
    }

    Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.LocationOn, contentDescription = null, tint = PaymentFarmerGreen)
                Column {
                    Text("Farm address", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = PaymentFarmerGreen)
                    Text("Choose your region, then its zone. Enter your city.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            OutlinedTextField(
                value = viewModel.addressCountry,
                onValueChange = {},
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Country") },
                readOnly = true,
                singleLine = true,
                enabled = false
            )
            AddressPickerField("Region *", viewModel.addressRegion, "Choose a region", onChooseRegion)
            AddressPickerField(
                "Zone *",
                viewModel.addressZone,
                if (viewModel.addressRegion.isBlank()) "Choose a region first" else "Choose a zone",
                onChooseZone,
                enabled = viewModel.addressRegion.isNotBlank() && !viewModel.isSaving
            )
            OutlinedTextField(
                value = viewModel.addressCity,
                onValueChange = viewModel::updateAddressCity,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("City *") },
                singleLine = true,
                enabled = !viewModel.isSaving
            )
        }
    }
}

@Composable
private fun SavedPaymentDetailsCard(viewModel: FarmerPaymentDetailsViewModel) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(15.dp)) {
            Text("Saved details", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = PaymentFarmerGreen)
            SavedDetailRow("Phone", viewModel.contactPhone)
            SavedDetailRow("Telebirr", viewModel.telebirrNumber)
            SavedDetailRow("CBE account name", viewModel.cbeAccountName)
            SavedDetailRow("CBE account number", viewModel.cbeAccountNumber)
            SavedDetailRow(
                "Address",
                listOf(viewModel.addressCity, viewModel.addressZone, viewModel.addressRegion, viewModel.addressCountry)
                    .filter(String::isNotBlank).joinToString(", ").ifBlank { "Address not added" }
            )
            Text(
                "Buyers see these details only when your product is in their cart.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SavedDetailRow(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value.ifBlank { "Not added" }, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun AddressPickerField(
    label: String,
    value: String,
    placeholder: String,
    onClick: () -> Unit,
    enabled: Boolean = true
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().height(56.dp),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column(horizontalAlignment = Alignment.Start) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(value.ifBlank { placeholder }, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            }
            Text("Choose", style = MaterialTheme.typography.labelMedium, color = PaymentFarmerGreen)
        }
    }
}

@Composable
private fun AddressChoiceDialog(
    title: String,
    choices: List<String>,
    selected: String,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            if (choices.isEmpty()) {
                Text("Choose a region first.")
            } else {
                LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    items(choices, key = { it }) { choice ->
                        Row(
                            Modifier.fillMaxWidth().clickable { onSelect(choice) }.padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = choice == selected, onClick = { onSelect(choice) })
                            Text(choice, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
        shape = RoundedCornerShape(24.dp)
    )
}
