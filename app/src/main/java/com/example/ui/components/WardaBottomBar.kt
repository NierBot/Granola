package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.localization.LocalWardaStrings
import com.example.ui.theme.MonoMediumStyle

enum class WardaRoute(val route: String) {
    ORDERS("orders_register"),
    LEDGER("profit_ledger"),
    STOCK("components_stock"),
    PACKS("pack_calculator"),
    PROMOS("promo_packs")
}

@Composable
fun WardaBottomBar(
    currentRoute: WardaRoute,
    lowStockCount: Int,
    onNavigate: (WardaRoute) -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalWardaStrings.current

    data class NavItem(
        val route: WardaRoute,
        val label: String,
        val filledIcon: ImageVector,
        val outlinedIcon: ImageVector,
        val badgeCount: Int = 0,
        val tag: String
    )

    val items = listOf(
        NavItem(
            route = WardaRoute.ORDERS,
            label = s.navOrders,
            filledIcon = Icons.AutoMirrored.Filled.ReceiptLong,
            outlinedIcon = Icons.AutoMirrored.Outlined.ReceiptLong,
            tag = "nav_orders"
        ),
        NavItem(
            route = WardaRoute.LEDGER,
            label = s.navLedger,
            filledIcon = Icons.Filled.AccountBalanceWallet,
            outlinedIcon = Icons.Outlined.AccountBalanceWallet,
            tag = "nav_ledger"
        ),
        NavItem(
            route = WardaRoute.STOCK,
            label = s.navStock,
            filledIcon = Icons.Filled.Inventory2,
            outlinedIcon = Icons.Outlined.Inventory2,
            badgeCount = lowStockCount,
            tag = "nav_stock"
        ),
        NavItem(
            route = WardaRoute.PACKS,
            label = s.navPacks,
            filledIcon = Icons.Filled.Calculate,
            outlinedIcon = Icons.Outlined.Calculate,
            tag = "nav_packs"
        ),
        NavItem(
            route = WardaRoute.PROMOS,
            label = s.navPromos,
            filledIcon = Icons.Filled.CardGiftcard,
            outlinedIcon = Icons.Outlined.CardGiftcard,
            tag = "nav_promos"
        )
    )

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.navigationBarsPadding()) {
            HorizontalDivider(
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEach { item ->
                    val isSelected = currentRoute == item.route
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(MaterialTheme.shapes.medium)
                            .clickable(role = Role.Tab) { onNavigate(item.route) }
                            .semantics { selected = isSelected }
                            .testTag(item.tag)
                            .padding(vertical = 2.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(
                                        if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                        else MaterialTheme.colorScheme.surfaceContainerLow
                                    )
                                    .padding(horizontal = 14.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = if (isSelected) item.filledIcon else item.outlinedIcon,
                                    contentDescription = item.label,
                                    tint = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(22.dp)
                                )
                            }

                            if (item.badgeCount > 0) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .offset(x = 2.dp, y = (-2).dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.error)
                                        .padding(horizontal = 5.dp, vertical = 1.dp)
                                ) {
                                    Text(
                                        text = item.badgeCount.toString(),
                                        style = MonoMediumStyle.copy(
                                            fontSize = MaterialTheme.typography.labelSmall.fontSize
                                        ),
                                        color = MaterialTheme.colorScheme.onError
                                    )
                                }
                            }
                        }

                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
