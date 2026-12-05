package com.example.agrimarket.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.agrimarket.viewmodel.FarmerPaymentDetailsViewModel

private val PaymentFarmerGreen = Color(0xFF1B7A4C)
private val PaymentFarmerSurface = Color(0xFFF2F6EF)

@Composable
fun FarmerPaymentDetailsScreen(
    onBack: () -> Unit,
    viewModel: FarmerPaymentDetailsViewModel = viewModel()
) {
    val message = viewModel.message
    LaunchedEffect(Unit) { viewModel.load() }
    Column(
        Modifier.fillMaxSize().background(PaymentFarmerSurface).verticalScroll(rememberScrollState())
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(shape = CircleShape, color = Color.White, shadowElevation = 2.dp) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = PaymentFarmerGreen)
                }
            }
            Column {
                Text("Payment & contact", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("Details buyers can use to arrange payment with you.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("Your contact details", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = PaymentFarmerGreen)
                OutlinedTextField(
                    value = viewModel.contactPhone,
                    onValueChange = viewModel::updateContactPhone,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Phone number") },
                    leadingIcon = { Icon(Icons.Default.Phone, null) },
                    singleLine = true,
                    enabled = !viewModel.isSaving
                )
                Text("Your account email is already shown to a buyer with your products in their cart.")
            }
        }
        Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("Telebirr", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = PaymentFarmerGreen)
                OutlinedTextField(
                    value = viewModel.telebirrNumber,
                    onValueChange = viewModel::updateTelebirr,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Telebirr number") },
                    singleLine = true,
                    enabled = !viewModel.isSaving
                )
            }
        }
        Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("CBE bank transfer", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = PaymentFarmerGreen)
                OutlinedTextField(
                    value = viewModel.cbeAccountName,
                    onValueChange = viewModel::updateCbeAccountName,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Account holder name") },
                    leadingIcon = { Icon(Icons.Default.AccountBalance, null) },
                    singleLine = true,
                    enabled = !viewModel.isSaving
                )
                OutlinedTextField(
                    value = viewModel.cbeAccountNumber,
                    onValueChange = viewModel::updateCbeAccountNumber,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("CBE account number") },
                    singleLine = true,
                    enabled = !viewModel.isSaving
                )
            }
        }
        Text(
            "Buyers can see these details only while one of your products is in their cart. Payment happens directly between you and the buyer; SAMA does not collect or verify it.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (viewModel.isLoading) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                CircularProgressIndicator(color = PaymentFarmerGreen)
            }
        }
        message?.let {
            Text(it, color = if (viewModel.isError) MaterialTheme.colorScheme.error else PaymentFarmerGreen)
        }
        Button(
            onClick = viewModel::save,
            modifier = Modifier.fillMaxWidth().height(54.dp),
            enabled = !viewModel.isLoading && !viewModel.isSaving,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PaymentFarmerGreen)
        ) {
            if (viewModel.isSaving) CircularProgressIndicator(color = Color.White, modifier = Modifier.height(22.dp))
            else {
                Text("Save details", fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(8.dp))
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}
