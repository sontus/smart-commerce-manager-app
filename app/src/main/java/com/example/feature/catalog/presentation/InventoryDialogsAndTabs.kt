package com.example.feature.catalog.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Inventory
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Warehouse
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.ScmDataListItem
import com.example.core.designsystem.ScmEmptyStateCard
import com.example.core.designsystem.ScmErrorBanner
import com.example.core.designsystem.ScmListSkeleton
import com.example.core.designsystem.ScmMetricCard
import com.example.core.designsystem.ScmPrimaryButton
import com.example.core.designsystem.ScmSecondaryButton
import com.example.core.designsystem.ScmTextField
import com.example.core.designsystem.StatusTone
import com.example.feature.catalog.domain.CreateStockAdjustmentInput
import com.example.feature.catalog.domain.CreateStockTransferInput
import com.example.feature.catalog.domain.StockMutationInput
import com.example.feature.catalog.domain.StockOperationType
import com.example.feature.catalog.domain.StockWorkflowRecord
import com.example.feature.catalog.domain.WarehouseOption

fun LazyListScope.inventoryManagementItems(
    state: InventoryUiState,
    currencyCode: String,
    onSelectWarehouse: (String?) -> Unit,
    onSelectSection: (InventorySubSection) -> Unit,
    onOpenStockOperation: (StockOperationType) -> Unit,
    onOpenCreateAdjustment: () -> Unit,
    onOpenCreateTransfer: () -> Unit,
    onConfirmPostAdjustment: (StockWorkflowRecord) -> Unit,
    onConfirmCancelAdjustment: (StockWorkflowRecord) -> Unit,
    onConfirmPostTransfer: (StockWorkflowRecord) -> Unit,
    onConfirmCancelTransfer: (StockWorkflowRecord) -> Unit,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
) {
    item(key = "inv_warehouse_strip") {
        ScmWarehouseFilterStrip(
            warehouses = state.warehouses,
            selectedWarehouseId = state.selectedWarehouseId,
            onSelectWarehouse = onSelectWarehouse,
        )
    }

    state.valuation?.let { v ->
        item(key = "inv_valuation_row") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ScmMetricCard(
                    title = stringResource(R.string.inventory_valuation_title),
                    value = "$currencyCode ${v.totalValuation}",
                    subtitle = "${v.totalSkus} SKUs · ${v.totalUnits} units",
                    icon = Icons.Rounded.Warehouse,
                    tone = StatusTone.PRIMARY,
                    modifier = Modifier.weight(1f),
                )
                ScmMetricCard(
                    title = stringResource(R.string.inventory_low_stock_title),
                    value = v.lowStockCount.toString(),
                    subtitle = stringResource(R.string.inventory_low_stock_subtitle),
                    icon = Icons.Rounded.WarningAmber,
                    tone = if (v.lowStockCount > 0) StatusTone.DANGER else StatusTone.SUCCESS,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }

    item(key = "inv_section_chips") {
        val chips = listOf(
            InventorySubSection.STOCKS to R.string.inv_tab_stocks,
            InventorySubSection.LOW_STOCK to R.string.inv_tab_low_stock,
            InventorySubSection.MOVEMENTS to R.string.inv_tab_movements,
            InventorySubSection.ADJUSTMENTS to R.string.inv_tab_adjustments,
            InventorySubSection.TRANSFERS to R.string.inv_tab_transfers,
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(chips, key = { it.first.name }) { (section, labelRes) ->
                FilterChip(
                    selected = state.selectedSection == section,
                    onClick = { onSelectSection(section) },
                    label = { Text(stringResource(labelRes)) },
                    modifier = Modifier.testTag("inv_section_${section.name.lowercase()}"),
                )
            }
        }
    }

    item(key = "inv_action_bar") {
        when (state.selectedSection) {
            InventorySubSection.STOCKS,
            InventorySubSection.LOW_STOCK,
            InventorySubSection.MOVEMENTS,
            -> if (state.permissions.canOperateStock) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ScmPrimaryButton(
                        text = stringResource(R.string.action_stock_in),
                        leadingIcon = Icons.Rounded.AddCircleOutline,
                        enabled = !state.isSubmitting,
                        onClick = { onOpenStockOperation(StockOperationType.STOCK_IN) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("inv_stock_in_button"),
                    )
                    ScmSecondaryButton(
                        text = stringResource(R.string.action_stock_out),
                        leadingIcon = Icons.Rounded.RemoveCircleOutline,
                        enabled = !state.isSubmitting,
                        onClick = { onOpenStockOperation(StockOperationType.STOCK_OUT) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("inv_stock_out_button"),
                    )
                }
            }
            InventorySubSection.ADJUSTMENTS -> if (state.permissions.canAdjustStock) {
                ScmPrimaryButton(
                    text = stringResource(R.string.action_new_adjustment),
                    leadingIcon = Icons.Rounded.Tune,
                    enabled = !state.isSubmitting,
                    onClick = onOpenCreateAdjustment,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("inv_create_adjustment_button"),
                )
            }
            InventorySubSection.TRANSFERS -> if (state.permissions.canTransferStock) {
                ScmPrimaryButton(
                    text = stringResource(R.string.action_new_transfer),
                    leadingIcon = Icons.Rounded.CompareArrows,
                    enabled = !state.isSubmitting,
                    onClick = onOpenCreateTransfer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("inv_create_transfer_button"),
                )
            }
        }
    }

    state.error?.let { err ->
        item(key = "inv_error") { ScmErrorBanner(error = err, onRetry = onRetry) }
    }

    if (state.isLoading) {
        item(key = "inv_skeleton") { ScmListSkeleton(itemCount = 4) }
        return
    }

    when (state.selectedSection) {
        InventorySubSection.STOCKS -> {
            if (state.stocks.isEmpty()) {
                item {
                    ScmEmptyStateCard(
                        icon = Icons.Rounded.Inventory,
                        title = stringResource(R.string.inv_tab_stocks),
                        description = stringResource(R.string.inv_empty_stocks_body),
                    )
                }
            } else {
                items(state.stocks, key = { "stk_${it.id}" }) { stock ->
                    ScmDataListItem(
                        title = stock.productName,
                        subtitle = listOf("SKU: ${stock.sku}", stock.variantName, stock.warehouseName)
                            .filter { it.isNotBlank() }
                            .joinToString(" · "),
                        leadingIcon = Icons.Rounded.Inventory,
                        trailingValue = stock.quantity,
                        statusLabel = if (stock.isLowStock) "Low" else "In Stock",
                        statusTone = if (stock.isLowStock) StatusTone.DANGER else StatusTone.SUCCESS,
                        modifier = Modifier.testTag("stock_item_${stock.id}"),
                    )
                }
            }
        }

        InventorySubSection.LOW_STOCK -> {
            if (state.lowStockAlerts.isEmpty()) {
                item {
                    ScmEmptyStateCard(
                        icon = Icons.Rounded.WarningAmber,
                        title = stringResource(R.string.inventory_low_stock_title),
                        description = stringResource(R.string.inv_empty_low_stock_body),
                    )
                }
            } else {
                items(state.lowStockAlerts, key = { "low_${it.id}" }) { alert ->
                    ScmDataListItem(
                        title = alert.productName,
                        subtitle = "SKU: ${alert.sku} · ${alert.warehouseName} · Reorder <= ${alert.alertLevel}",
                        leadingIcon = Icons.Rounded.WarningAmber,
                        trailingValue = alert.currentStock,
                        statusLabel = "Low Stock",
                        statusTone = StatusTone.DANGER,
                        modifier = Modifier.testTag("low_stock_item_${alert.id}"),
                    )
                }
            }
        }

        InventorySubSection.MOVEMENTS -> {
            if (state.movements.isEmpty()) {
                item {
                    ScmEmptyStateCard(
                        icon = Icons.Rounded.History,
                        title = stringResource(R.string.inv_tab_movements),
                        description = stringResource(R.string.inv_empty_movements_body),
                    )
                }
            } else {
                items(state.movements, key = { "mov_${it.id}" }) { move ->
                    val isOut = move.movementType.contains("out", true) || move.quantityDelta.startsWith("-")
                    ScmDataListItem(
                        title = move.productName,
                        subtitle = listOf(move.warehouseName, move.reference, move.note, move.createdAt)
                            .filter { it.isNotBlank() }
                            .joinToString(" · "),
                        leadingIcon = Icons.Rounded.History,
                        trailingValue = move.quantityDelta,
                        statusLabel = move.movementType,
                        statusTone = if (isOut) StatusTone.WARNING else StatusTone.SUCCESS,
                        modifier = Modifier.testTag("movement_item_${move.id}"),
                    )
                }
            }
        }

        InventorySubSection.ADJUSTMENTS -> {
            if (state.adjustments.isEmpty()) {
                item {
                    ScmEmptyStateCard(
                        icon = Icons.Rounded.Tune,
                        title = stringResource(R.string.inv_tab_adjustments),
                        description = stringResource(R.string.inv_empty_adjustments_body),
                    )
                }
            } else {
                items(state.adjustments, key = { "adj_${it.id}" }) { record ->
                    ScmWorkflowRecordCard(
                        record = record,
                        canExecuteWorkflow = state.permissions.canAdjustStock,
                        isSubmitting = state.isSubmitting,
                        onPost = { onConfirmPostAdjustment(record) },
                        onCancel = { onConfirmCancelAdjustment(record) },
                    )
                }
            }
        }

        InventorySubSection.TRANSFERS -> {
            if (state.transfers.isEmpty()) {
                item {
                    ScmEmptyStateCard(
                        icon = Icons.Rounded.CompareArrows,
                        title = stringResource(R.string.inv_tab_transfers),
                        description = stringResource(R.string.inv_empty_transfers_body),
                    )
                }
            } else {
                items(state.transfers, key = { "trf_${it.id}" }) { record ->
                    ScmWorkflowRecordCard(
                        record = record,
                        canExecuteWorkflow = state.permissions.canTransferStock,
                        isSubmitting = state.isSubmitting,
                        onPost = { onConfirmPostTransfer(record) },
                        onCancel = { onConfirmCancelTransfer(record) },
                    )
                }
            }
        }
    }

    item(key = "inv_pagination") {
        ScmPaginationBar(
            currentPage = state.currentPage,
            lastPage = state.lastPage,
            totalItems = state.totalRecords,
            isLoadingMore = state.isLoadingMore,
            onLoadMore = onLoadMore,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StockMutationDialog(
    operationType: StockOperationType,
    warehouses: List<WarehouseOption>,
    defaultWarehouseId: String?,
    fieldErrors: Map<String, List<String>>,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (StockMutationInput) -> Unit,
) {
    var selectedWhId by remember(defaultWarehouseId, warehouses) {
        mutableStateOf(defaultWarehouseId?.toLongOrNull() ?: warehouses.firstOrNull()?.id?.toLongOrNull() ?: 1L)
    }
    var variantIdText by remember { mutableStateOf("") }
    var quantity by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    val titleRes = when (operationType) {
        StockOperationType.STOCK_IN -> R.string.action_stock_in
        StockOperationType.STOCK_OUT -> R.string.action_stock_out
        StockOperationType.OPENING_STOCK -> R.string.action_opening_stock
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(titleRes)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (warehouses.isNotEmpty()) {
                    Text(stringResource(R.string.field_warehouse), style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        warehouses.forEach { wh ->
                            val idLong = wh.id.toLongOrNull() ?: return@forEach
                            FilterChip(
                                selected = selectedWhId == idLong,
                                onClick = { selectedWhId = idLong },
                                label = { Text(wh.name) },
                            )
                        }
                    }
                }
                ScmTextField(
                    value = variantIdText,
                    onValueChange = { variantIdText = it },
                    label = stringResource(R.string.field_variant_id),
                    errorText = fieldErrors["variant_id"]?.firstOrNull(),
                )
                ScmTextField(
                    value = quantity,
                    onValueChange = { quantity = it },
                    label = stringResource(R.string.field_quantity),
                    errorText = fieldErrors["quantity"]?.firstOrNull(),
                )
                ScmTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = stringResource(R.string.field_note),
                    singleLine = false,
                )
            }
        },
        confirmButton = {
            ScmPrimaryButton(
                text = stringResource(R.string.action_post_confirm),
                enabled = (variantIdText.toLongOrNull() != null) && ((quantity.toDoubleOrNull() ?: 0.0) > 0.0) && !isSubmitting,
                isLoading = isSubmitting,
                onClick = {
                    onSubmit(
                        StockMutationInput(
                            operationType = operationType,
                            warehouseId = selectedWhId,
                            variantId = variantIdText.trim().toLong(),
                            quantity = quantity.trim(),
                            note = note,
                        ),
                    )
                },
            )
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateAdjustmentDialog(
    warehouses: List<WarehouseOption>,
    defaultWarehouseId: String?,
    fieldErrors: Map<String, List<String>>,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (CreateStockAdjustmentInput) -> Unit,
) {
    var selectedWhId by remember(defaultWarehouseId, warehouses) {
        mutableStateOf(defaultWarehouseId?.toLongOrNull() ?: warehouses.firstOrNull()?.id?.toLongOrNull() ?: 1L)
    }
    var variantIdText by remember { mutableStateOf("") }
    var quantity by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }
    var adjustmentType by remember { mutableStateOf("increase") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.action_new_adjustment)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (warehouses.isNotEmpty()) {
                    Text(stringResource(R.string.field_warehouse), style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        warehouses.forEach { wh ->
                            val idLong = wh.id.toLongOrNull() ?: return@forEach
                            FilterChip(
                                selected = selectedWhId == idLong,
                                onClick = { selectedWhId = idLong },
                                label = { Text(wh.name) },
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("increase", "decrease").forEach { dir ->
                        FilterChip(
                            selected = adjustmentType == dir,
                            onClick = { adjustmentType = dir },
                            label = { Text(dir.replaceFirstChar { it.uppercase() }) },
                        )
                    }
                }
                ScmTextField(
                    value = variantIdText,
                    onValueChange = { variantIdText = it },
                    label = stringResource(R.string.field_variant_id),
                    errorText = fieldErrors["items.0.variant_id"]?.firstOrNull() ?: fieldErrors["variant_id"]?.firstOrNull(),
                )
                ScmTextField(
                    value = quantity,
                    onValueChange = { quantity = it },
                    label = stringResource(R.string.field_quantity),
                    errorText = fieldErrors["items.0.quantity"]?.firstOrNull() ?: fieldErrors["quantity"]?.firstOrNull(),
                )
                ScmTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = stringResource(R.string.field_reason),
                    errorText = fieldErrors["reason"]?.firstOrNull(),
                )
            }
        },
        confirmButton = {
            ScmPrimaryButton(
                text = stringResource(R.string.action_create),
                enabled = reason.isNotBlank() && variantIdText.toLongOrNull() != null && (quantity.toDoubleOrNull() ?: 0.0) > 0.0 && !isSubmitting,
                isLoading = isSubmitting,
                onClick = {
                    onSubmit(
                        CreateStockAdjustmentInput(
                            warehouseId = selectedWhId,
                            reason = reason,
                            variantId = variantIdText.trim().toLong(),
                            quantity = quantity.trim(),
                            adjustmentType = adjustmentType,
                        ),
                    )
                },
            )
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateTransferDialog(
    warehouses: List<WarehouseOption>,
    fieldErrors: Map<String, List<String>>,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (CreateStockTransferInput) -> Unit,
) {
    var fromWhId by remember(warehouses) { mutableStateOf(warehouses.firstOrNull()?.id?.toLongOrNull() ?: 1L) }
    var toWhId by remember(warehouses) { mutableStateOf(warehouses.getOrNull(1)?.id?.toLongOrNull() ?: 2L) }
    var variantIdText by remember { mutableStateOf("") }
    var quantity by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.action_new_transfer)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (warehouses.isNotEmpty()) {
                    Text(stringResource(R.string.field_from_warehouse), style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        warehouses.forEach { wh ->
                            val idLong = wh.id.toLongOrNull() ?: return@forEach
                            FilterChip(
                                selected = fromWhId == idLong,
                                onClick = { fromWhId = idLong },
                                label = { Text(wh.name) },
                            )
                        }
                    }
                    Text(stringResource(R.string.field_to_warehouse), style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        warehouses.forEach { wh ->
                            val idLong = wh.id.toLongOrNull() ?: return@forEach
                            FilterChip(
                                selected = toWhId == idLong,
                                onClick = { toWhId = idLong },
                                label = { Text(wh.name) },
                            )
                        }
                    }
                }
                ScmTextField(
                    value = variantIdText,
                    onValueChange = { variantIdText = it },
                    label = stringResource(R.string.field_variant_id),
                    errorText = fieldErrors["items.0.variant_id"]?.firstOrNull(),
                )
                ScmTextField(
                    value = quantity,
                    onValueChange = { quantity = it },
                    label = stringResource(R.string.field_quantity),
                    errorText = fieldErrors["items.0.quantity"]?.firstOrNull() ?: fieldErrors["quantity"]?.firstOrNull(),
                )
                ScmTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = stringResource(R.string.field_note),
                    errorText = fieldErrors["to_warehouse_id"]?.firstOrNull(),
                )
            }
        },
        confirmButton = {
            ScmPrimaryButton(
                text = stringResource(R.string.action_create),
                enabled = fromWhId != toWhId && variantIdText.toLongOrNull() != null && (quantity.toDoubleOrNull() ?: 0.0) > 0.0 && !isSubmitting,
                isLoading = isSubmitting,
                onClick = {
                    onSubmit(
                        CreateStockTransferInput(
                            fromWarehouseId = fromWhId,
                            toWarehouseId = toWhId,
                            variantId = variantIdText.trim().toLong(),
                            quantity = quantity.trim(),
                            note = note,
                        ),
                    )
                },
            )
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
