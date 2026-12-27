package com.example.feature.catalog.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Warehouse
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.designsystem.ScmDangerButton
import com.example.core.designsystem.ScmPrimaryButton
import com.example.core.designsystem.ScmSecondaryButton
import com.example.core.designsystem.ScmStatusChip
import com.example.core.designsystem.ScmSurfaceCard
import com.example.core.designsystem.StatusTone
import com.example.feature.catalog.domain.ProductSummaryItem
import com.example.feature.catalog.domain.ProductVariantItem
import com.example.feature.catalog.domain.SafeImageUrlValidator
import com.example.feature.catalog.domain.StockWorkflowRecord
import com.example.feature.catalog.domain.WarehouseOption
import com.example.ui.theme.JetBrainsMonoFamily

@Composable
fun ScmProductThumbnail(
    imageUrl: String?,
    contentDescription: String,
    size: Dp = 56.dp,
    modifier: Modifier = Modifier,
) {
    val safeUrl = SafeImageUrlValidator.sanitize(imageUrl)
    Box(
        modifier = modifier
            .size(size)
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
        contentAlignment = Alignment.Center,
    ) {
        if (safeUrl != null) {
            AsyncImage(
                model = safeUrl,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(size),
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Inventory2,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(size * 0.48f),
            )
        }
    }
}

@Composable
fun ScmStockQuantityBadge(
    quantity: String,
    isLowStock: Boolean,
    modifier: Modifier = Modifier,
) {
    ScmStatusChip(
        label = if (isLowStock) "Low · $quantity" else "Stock $quantity",
        tone = if (isLowStock) StatusTone.DANGER else StatusTone.SUCCESS,
        icon = if (isLowStock) Icons.Rounded.WarningAmber else Icons.Rounded.CheckCircle,
        modifier = modifier,
    )
}

@Composable
fun ScmProductCard(
    product: ProductSummaryItem,
    currencyCode: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val stockNum = product.stockQuantity.toDoubleOrNull() ?: 0.0
    val alertNum = product.alertQuantity.toDoubleOrNull() ?: 0.0
    val isLow = product.trackInventory && alertNum > 0.0 && stockNum <= alertNum

    ScmSurfaceCard(
        onClick = onClick,
        modifier = modifier.testTag("product_card_${product.id}"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ScmProductThumbnail(
                imageUrl = product.imageUrl,
                contentDescription = product.name,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = product.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val meta = listOf(
                    "SKU: ${product.sku}",
                    product.categoryName,
                    product.brandName,
                ).filter { it.isNotBlank() }.joinToString(" · ")
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ScmStockQuantityBadge(
                        quantity = product.stockQuantity,
                        isLowStock = isLow,
                    )
                    if (product.variants.size > 1) {
                        ScmStatusChip(
                            label = "${product.variants.size} variants",
                            tone = StatusTone.PRIMARY,
                        )
                    }
                    if (product.barcode.isNotBlank()) {
                        ScmStatusChip(
                            label = product.barcode,
                            tone = StatusTone.NEUTRAL,
                            icon = Icons.Rounded.QrCode2,
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "$currencyCode ${product.sellingPrice}",
                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily),
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.height(4.dp))
                ScmStatusChip(
                    label = if (product.isActive) "Active" else "Inactive",
                    tone = if (product.isActive) StatusTone.SUCCESS else StatusTone.NEUTRAL,
                )
            }
        }
    }
}

@Composable
fun ScmVariantSelectorRow(
    variants: List<ProductVariantItem>,
    selectedVariantId: String?,
    currencyCode: String,
    onSelectVariant: (ProductVariantItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (variants.isEmpty()) return
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(variants, key = { it.id }) { variant ->
            val selected = variant.id == selectedVariantId
            FilterChip(
                selected = selected,
                onClick = { onSelectVariant(variant) },
                label = {
                    Text("${variant.name} · $currencyCode ${variant.sellingPrice} (${variant.stockQuantity})")
                },
                modifier = Modifier.testTag("variant_chip_${variant.id}"),
            )
        }
    }
}

@Composable
fun ScmWarehouseFilterStrip(
    warehouses: List<WarehouseOption>,
    selectedWarehouseId: String?,
    onSelectWarehouse: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        modifier = modifier
            .fillMaxWidth()
            .testTag("warehouse_filter_strip"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "all_warehouses") {
            FilterChip(
                selected = selectedWarehouseId == null,
                onClick = { onSelectWarehouse(null) },
                leadingIcon = { Icon(Icons.Rounded.Warehouse, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text(stringResource(R.string.inventory_all_warehouses)) },
                modifier = Modifier.testTag("warehouse_chip_all"),
            )
        }
        items(warehouses, key = { it.id }) { wh ->
            FilterChip(
                selected = selectedWarehouseId == wh.id,
                onClick = { onSelectWarehouse(wh.id) },
                label = { Text(wh.name) },
                modifier = Modifier.testTag("warehouse_chip_${wh.id}"),
            )
        }
    }
}

@Composable
fun ScmPaginationBar(
    currentPage: Int,
    lastPage: Int,
    totalItems: Int,
    isLoadingMore: Boolean,
    onLoadMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (totalItems <= 0) return
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .testTag("pagination_bar"),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.pagination_summary, currentPage, lastPage, totalItems),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (currentPage < lastPage) {
            ScmSecondaryButton(
                text = if (isLoadingMore) stringResource(R.string.loading_more) else stringResource(R.string.action_load_more),
                enabled = !isLoadingMore,
                onClick = onLoadMore,
                modifier = Modifier.testTag("pagination_load_more"),
            )
        }
    }
}

@Composable
fun ScmWorkflowRecordCard(
    record: StockWorkflowRecord,
    canExecuteWorkflow: Boolean,
    isSubmitting: Boolean,
    onPost: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tone = when (record.status.lowercase()) {
        "posted", "completed", "approved" -> StatusTone.SUCCESS
        "cancelled", "canceled", "rejected" -> StatusTone.DANGER
        else -> StatusTone.WARNING
    }

    ScmSurfaceCard(modifier = modifier.testTag("workflow_card_${record.id}")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = record.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = listOf(record.referenceNo, record.subtitle, record.itemsSummary)
                        .filter { it.isNotBlank() }
                        .joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (record.createdAt.isNotBlank()) {
                    Text(
                        text = record.createdAt,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            ScmStatusChip(label = record.status, tone = tone)
        }

        if (record.isDraftOrPending && canExecuteWorkflow) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ScmPrimaryButton(
                    text = stringResource(R.string.action_post_confirm),
                    leadingIcon = Icons.Rounded.CheckCircle,
                    enabled = !isSubmitting,
                    onClick = onPost,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("workflow_post_${record.id}"),
                )
                ScmDangerButton(
                    text = stringResource(R.string.action_cancel),
                    leadingIcon = Icons.Rounded.Close,
                    enabled = !isSubmitting,
                    onClick = onCancel,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("workflow_cancel_${record.id}"),
                )
            }
        }
    }
}
