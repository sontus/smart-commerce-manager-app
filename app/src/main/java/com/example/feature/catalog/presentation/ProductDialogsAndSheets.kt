package com.example.feature.catalog.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.ScmDangerButton
import com.example.core.designsystem.ScmPrimaryButton
import com.example.core.designsystem.ScmSecondaryButton
import com.example.core.designsystem.ScmSpacing
import com.example.core.designsystem.ScmStatusChip
import com.example.core.designsystem.ScmTextField
import com.example.core.designsystem.StatusTone
import com.example.feature.catalog.domain.BrandItem
import com.example.feature.catalog.domain.CatalogPermissions
import com.example.feature.catalog.domain.CategoryItem
import com.example.feature.catalog.domain.ProductSummaryItem
import com.example.feature.catalog.domain.UnitItem
import com.example.feature.catalog.domain.UpsertBrandInput
import com.example.feature.catalog.domain.UpsertCategoryInput
import com.example.feature.catalog.domain.UpsertProductInput
import com.example.ui.theme.JetBrainsMonoFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductDetailSheet(
    product: ProductSummaryItem,
    currencyCode: String,
    isLoadingDetail: Boolean,
    permissions: CatalogPermissions,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedVariantId by remember(product.id, product.variants) {
        mutableStateOf(product.variants.firstOrNull()?.id)
    }
    val activeVariant = product.variants.firstOrNull { it.id == selectedVariantId }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ScmSpacing.md)
                .padding(bottom = ScmSpacing.xl)
                .testTag("product_detail_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (isLoadingDetail) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ScmProductThumbnail(
                    imageUrl = product.imageUrl,
                    contentDescription = product.name,
                    size = 76.dp,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = product.name, style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = listOf(product.categoryName, product.brandName, product.unitName)
                            .filter { it.isNotBlank() }
                            .joinToString(" · ")
                            .ifBlank { product.productType },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    ScmStatusChip(
                        label = if (product.isActive) "Active" else "Inactive",
                        tone = if (product.isActive) StatusTone.SUCCESS else StatusTone.NEUTRAL,
                    )
                }
            }

            if (product.variants.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.product_variants_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                ScmVariantSelectorRow(
                    variants = product.variants,
                    selectedVariantId = selectedVariantId,
                    currencyCode = currencyCode,
                    onSelectVariant = { selectedVariantId = it.id },
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            val displaySku = activeVariant?.sku?.ifBlank { product.sku } ?: product.sku
            val displayBarcode = activeVariant?.barcode?.ifBlank { product.barcode } ?: product.barcode
            val displaySell = activeVariant?.sellingPrice ?: product.sellingPrice
            val displayBuy = activeVariant?.purchasePrice ?: product.purchasePrice
            val displayStock = activeVariant?.stockQuantity ?: product.stockQuantity

            DetailSpecRow("SKU", displaySku, monospace = true)
            if (displayBarcode.isNotBlank()) DetailSpecRow("Barcode", displayBarcode, monospace = true)
            DetailSpecRow("Selling Price", "$currencyCode $displaySell", monospace = true)
            DetailSpecRow("Purchase Cost", "$currencyCode $displayBuy", monospace = true)
            if (product.wholesalePrice.isNotBlank()) {
                DetailSpecRow("Wholesale Price", "$currencyCode ${product.wholesalePrice}", monospace = true)
            }
            DetailSpecRow("Current Stock", displayStock, monospace = true)
            DetailSpecRow("Alert Quantity", product.alertQuantity, monospace = true)
            if (product.description.isNotBlank()) {
                Text(
                    text = product.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (permissions.canEditProduct) {
                    ScmSecondaryButton(
                        text = stringResource(R.string.action_edit_product),
                        leadingIcon = Icons.Rounded.Edit,
                        onClick = onEdit,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("product_detail_edit_button"),
                    )
                }
                if (permissions.canDeleteProduct) {
                    ScmDangerButton(
                        text = stringResource(R.string.action_delete_product),
                        leadingIcon = Icons.Rounded.DeleteOutline,
                        onClick = onDelete,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("product_detail_delete_button"),
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailSpecRow(label: String, value: String, monospace: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            text = value,
            style = if (monospace) {
                MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily)
            } else {
                MaterialTheme.typography.titleSmall
            },
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProductEditorDialog(
    initial: ProductSummaryItem?,
    categories: List<CategoryItem>,
    brands: List<BrandItem>,
    units: List<UnitItem>,
    fieldErrors: Map<String, List<String>>,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSave: (UpsertProductInput) -> Unit,
) {
    var name by remember(initial) { mutableStateOf(initial?.name.orEmpty()) }
    var sku by remember(initial) { mutableStateOf(initial?.sku?.takeUnless { it == "—" }.orEmpty()) }
    var barcode by remember(initial) { mutableStateOf(initial?.barcode.orEmpty()) }
    var purchasePrice by remember(initial) { mutableStateOf(initial?.purchasePrice.orEmpty()) }
    var sellingPrice by remember(initial) { mutableStateOf(initial?.sellingPrice.orEmpty()) }
    var wholesalePrice by remember(initial) { mutableStateOf(initial?.wholesalePrice.orEmpty()) }
    var alertQty by remember(initial) { mutableStateOf(initial?.alertQuantity?.ifBlank { "5" } ?: "5") }
    var imageUrl by remember(initial) { mutableStateOf(initial?.imageUrl.orEmpty()) }
    var description by remember(initial) { mutableStateOf(initial?.description.orEmpty()) }
    var selectedCategoryId by remember(initial) { mutableStateOf(initial?.categoryId?.toLongOrNull()) }
    var selectedBrandId by remember(initial) { mutableStateOf(initial?.brandId?.toLongOrNull()) }
    var selectedUnitId by remember(initial) { mutableStateOf(initial?.unitId?.toLongOrNull()) }
    var trackInventory by remember(initial) { mutableStateOf(initial?.trackInventory ?: true) }
    var isActive by remember(initial) { mutableStateOf(initial?.isActive ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (initial == null) {
                    stringResource(R.string.action_create_product)
                } else {
                    stringResource(R.string.action_edit_product)
                },
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ScmTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = stringResource(R.string.field_product_name),
                    errorText = fieldErrors["name"]?.firstOrNull(),
                    modifier = Modifier.testTag("product_form_name"),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ScmTextField(
                        value = sku,
                        onValueChange = { sku = it },
                        label = "SKU",
                        errorText = fieldErrors["sku"]?.firstOrNull(),
                        modifier = Modifier.weight(1f),
                    )
                    ScmTextField(
                        value = barcode,
                        onValueChange = { barcode = it },
                        label = "Barcode",
                        errorText = fieldErrors["barcode"]?.firstOrNull(),
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ScmTextField(
                        value = purchasePrice,
                        onValueChange = { purchasePrice = it },
                        label = "Purchase Price",
                        errorText = fieldErrors["purchase_price"]?.firstOrNull(),
                        modifier = Modifier.weight(1f),
                    )
                    ScmTextField(
                        value = sellingPrice,
                        onValueChange = { sellingPrice = it },
                        label = "Selling Price",
                        errorText = fieldErrors["selling_price"]?.firstOrNull(),
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ScmTextField(
                        value = wholesalePrice,
                        onValueChange = { wholesalePrice = it },
                        label = "Wholesale",
                        modifier = Modifier.weight(1f),
                    )
                    ScmTextField(
                        value = alertQty,
                        onValueChange = { alertQty = it },
                        label = "Alert Qty",
                        modifier = Modifier.weight(1f),
                    )
                }
                if (categories.isNotEmpty()) {
                    Text(stringResource(R.string.field_category), style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        categories.take(8).forEach { cat ->
                            val idLong = cat.id.toLongOrNull() ?: return@forEach
                            FilterChip(
                                selected = selectedCategoryId == idLong,
                                onClick = { selectedCategoryId = if (selectedCategoryId == idLong) null else idLong },
                                label = { Text(cat.name) },
                            )
                        }
                    }
                }
                if (brands.isNotEmpty()) {
                    Text(stringResource(R.string.field_brand), style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        brands.take(8).forEach { brand ->
                            val idLong = brand.id.toLongOrNull() ?: return@forEach
                            FilterChip(
                                selected = selectedBrandId == idLong,
                                onClick = { selectedBrandId = if (selectedBrandId == idLong) null else idLong },
                                label = { Text(brand.name) },
                            )
                        }
                    }
                }
                if (units.isNotEmpty()) {
                    Text(stringResource(R.string.field_unit), style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        units.take(6).forEach { unit ->
                            val idLong = unit.id.toLongOrNull() ?: return@forEach
                            FilterChip(
                                selected = selectedUnitId == idLong,
                                onClick = { selectedUnitId = if (selectedUnitId == idLong) null else idLong },
                                label = { Text(unit.shortName.ifBlank { unit.name }) },
                            )
                        }
                    }
                }
                ScmTextField(
                    value = imageUrl,
                    onValueChange = { imageUrl = it },
                    label = "HTTPS Image URL (Optional)",
                )
                ScmTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = "Description",
                    singleLine = false,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Track Inventory", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = trackInventory, onCheckedChange = { trackInventory = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Active", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = isActive, onCheckedChange = { isActive = it })
                }
            }
        },
        confirmButton = {
            ScmPrimaryButton(
                text = stringResource(R.string.action_save),
                enabled = name.isNotBlank() && sellingPrice.isNotBlank() && !isSubmitting,
                isLoading = isSubmitting,
                onClick = {
                    onSave(
                        UpsertProductInput(
                            name = name,
                            categoryId = selectedCategoryId,
                            brandId = selectedBrandId,
                            unitId = selectedUnitId,
                            description = description,
                            trackInventory = trackInventory,
                            isActive = isActive,
                            alertQuantity = alertQty,
                            image = imageUrl,
                            sku = sku,
                            barcode = barcode,
                            purchasePrice = purchasePrice.ifBlank { "0.00" },
                            sellingPrice = sellingPrice,
                            wholesalePrice = wholesalePrice,
                        ),
                    )
                },
                modifier = Modifier.testTag("product_form_submit"),
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

@Composable
fun CategoryEditorDialog(
    initial: CategoryItem?,
    fieldErrors: Map<String, List<String>>,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSave: (UpsertCategoryInput) -> Unit,
) {
    var name by remember(initial) { mutableStateOf(initial?.name.orEmpty()) }
    var description by remember(initial) { mutableStateOf(initial?.description.orEmpty()) }
    var isActive by remember(initial) { mutableStateOf(initial?.isActive ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Create Category" else "Edit Category") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ScmTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = "Category Name",
                    errorText = fieldErrors["name"]?.firstOrNull(),
                )
                ScmTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = "Description",
                    singleLine = false,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Active")
                    Switch(checked = isActive, onCheckedChange = { isActive = it })
                }
            }
        },
        confirmButton = {
            ScmPrimaryButton(
                text = stringResource(R.string.action_save),
                enabled = name.isNotBlank() && !isSubmitting,
                isLoading = isSubmitting,
                onClick = { onSave(UpsertCategoryInput(name = name, description = description, isActive = isActive)) },
            )
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
fun BrandEditorDialog(
    initial: BrandItem?,
    fieldErrors: Map<String, List<String>>,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSave: (UpsertBrandInput) -> Unit,
) {
    var name by remember(initial) { mutableStateOf(initial?.name.orEmpty()) }
    var description by remember(initial) { mutableStateOf(initial?.description.orEmpty()) }
    var isActive by remember(initial) { mutableStateOf(initial?.isActive ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Create Brand" else "Edit Brand") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ScmTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = "Brand Name",
                    errorText = fieldErrors["name"]?.firstOrNull(),
                )
                ScmTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = "Description",
                    singleLine = false,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Active")
                    Switch(checked = isActive, onCheckedChange = { isActive = it })
                }
            }
        },
        confirmButton = {
            ScmPrimaryButton(
                text = stringResource(R.string.action_save),
                enabled = name.isNotBlank() && !isSubmitting,
                isLoading = isSubmitting,
                onClick = { onSave(UpsertBrandInput(name = name, description = description, isActive = isActive)) },
            )
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
