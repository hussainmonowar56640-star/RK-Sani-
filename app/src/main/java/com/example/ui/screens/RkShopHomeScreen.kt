package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.cloud.OWNER_NAME
import com.example.data.cloud.OWNER_WHATSAPP_RAW
import com.example.data.cloud.WhatsAppHelper
import com.example.data.local.ProductEntity
import com.example.ui.RkShopsViewModel
import com.example.ui.ShopSortOption
import com.example.ui.components.OwnerProductEditorDialog
import com.example.ui.components.ProductDetailBottomSheet
import com.example.ui.components.RK_SHOP_CATEGORIES
import com.example.ui.components.RkProductImage
import com.example.ui.theme.OnWhatsAppGreen
import com.example.ui.theme.WhatsAppGreen

@Composable
fun RkShopHomeScreen(
    products: List<ProductEntity>,
    cartCount: Int,
    isOwnerUnlocked: Boolean,
    pendingOwnerAddDialog: Boolean,
    viewModel: RkShopsViewModel,
    onOpenCart: () -> Unit,
    onOpenAiSupport: () -> Unit,
    onOpenOwnerPortal: () -> Unit
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("সব") }
    var selectedSort by remember { mutableStateOf(ShopSortOption.NEWEST) }
    var detailProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var editorProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var deleteCandidate by remember { mutableStateOf<ProductEntity?>(null) }

    LaunchedEffect(pendingOwnerAddDialog) {
        if (pendingOwnerAddDialog && isOwnerUnlocked) {
            editorProduct = null
            showEditor = true
            viewModel.consumePendingOwnerAddDialog()
        }
    }

    val filteredProducts by remember(products, searchQuery, selectedCategory, selectedSort) {
        derivedStateOf {
            val q = searchQuery.trim().lowercase()
            val base = products.filter { p ->
                val matchCat = selectedCategory == "সব" || p.category == selectedCategory
                val matchQuery = q.isEmpty() ||
                    p.name.lowercase().contains(q) ||
                    p.description.lowercase().contains(q) ||
                    p.category.lowercase().contains(q)
                val matchFav = selectedSort != ShopSortOption.FAVORITES || p.isFavorite
                matchCat && matchQuery && matchFav
            }
            when (selectedSort) {
                ShopSortOption.NEWEST -> base.sortedWith(compareByDescending<ProductEntity> { it.isFeatured }.thenByDescending { it.createdAt })
                ShopSortOption.PRICE_LOW -> base.sortedBy { it.priceTaka }
                ShopSortOption.PRICE_HIGH -> base.sortedByDescending { it.priceTaka }
                ShopSortOption.FAVORITES -> base.sortedByDescending { it.createdAt }
            }
        }
    }

    val rows = remember(filteredProducts) { filteredProducts.chunked(2) }

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top branded header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(id = R.drawable.app_icon_rk_shops),
                            contentDescription = "Rk Shops লোগো",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Rk Shops",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Spacer(Modifier.width(5.dp))
                                Icon(
                                    imageVector = Icons.Filled.Verified,
                                    contentDescription = "ভেরিফায়েড শপ",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                text = if (isOwnerUnlocked) "মালিক অ্যাডমিন মোড চালু আছে" else "মালিক: $OWNER_NAME • $OWNER_WHATSAPP_RAW",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isOwnerUnlocked) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onOpenOwnerPortal,
                            modifier = Modifier.testTag("header_owner_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AdminPanelSettings,
                                contentDescription = "মালিক প্যানেল",
                                tint = if (isOwnerUnlocked) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = onOpenCart,
                            modifier = Modifier.testTag("header_cart_button")
                        ) {
                            BadgedBox(
                                badge = {
                                    if (cartCount > 0) {
                                        Badge(containerColor = MaterialTheme.colorScheme.primary) {
                                            Text(
                                                text = cartCount.toString(),
                                                color = MaterialTheme.colorScheme.onPrimary
                                            )
                                        }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ShoppingBag,
                                    contentDescription = "শপিং ব্যাগ",
                                    tint = MaterialTheme.colorScheme.onBackground
                                )
                            }
                        }
                    }
                }
            }

            // Editorial Hero Banner
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(178.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .clickable { onOpenAiSupport() }
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_rkshops_hero),
                        contentDescription = "Rk Shops হিরো ব্যানার",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        Color(0xF00B111C),
                                        Color(0xC00B111C),
                                        Color(0x280B111C)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = "★ অফিসিয়াল Rk Shops স্টোর",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "সেরা পণ্য সরাসরি\nমালিকের কাছ থেকে কিনুন",
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(
                                    color = MaterialTheme.colorScheme.secondary,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .clickable { onOpenAiSupport() }
                                        .testTag("hero_ai_button")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.AutoAwesome,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSecondary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(Modifier.width(5.dp))
                                        Text(
                                            "AI সাহায্য",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSecondary
                                        )
                                    }
                                }
                                Surface(
                                    color = WhatsAppGreen,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .clickable {
                                            WhatsAppHelper.openOwnerWhatsApp(
                                                context,
                                                "আসসালামু আলাইকুম $OWNER_NAME ভাই, Rk Shops থেকে কিছু তথ্য জানতে চাই।"
                                            )
                                        }
                                        .testTag("hero_whatsapp_button")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                    ) {
                                        Icon(
                                            Icons.Outlined.Chat,
                                            contentDescription = null,
                                            tint = OnWhatsAppGreen,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(Modifier.width(5.dp))
                                        Text(
                                            OWNER_WHATSAPP_RAW,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = OnWhatsAppGreen
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Trust strip
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TrustBadge(Icons.Outlined.VerifiedUser, "বিশ্বস্ত পণ্য", Modifier.weight(1f))
                    TrustBadge(Icons.Outlined.SupportAgent, "AI সাপোর্ট", Modifier.weight(1f))
                    TrustBadge(Icons.Outlined.Inventory2, "সরাসরি অর্ডার", Modifier.weight(1f))
                }
            }

            // Owner Mode Active Banner (ONLY visible when owner unlocked)
            if (isOwnerUnlocked) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "অ্যাডমিন কন্ট্রোল সক্রিয়",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    text = "আপনি এখন নতুন পণ্য যোগ, এডিট ও মুছতে পারবেন",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                                )
                            }
                            TextButton(onClick = { viewModel.lockOwner() }) {
                                Text("লক করুন")
                            }
                        }
                    }
                }
            }

            // Search bar
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Rk Shops-এ পণ্য খুঁজুন…") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "মুছুন")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("shop_search_input")
                )
            }

            // Category chips
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(RK_SHOP_CATEGORIES) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                }
            }

            // Sort chips + count
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "পণ্য সমূহ (${filteredProducts.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(ShopSortOption.entries) { opt ->
                            FilterChip(
                                selected = selectedSort == opt,
                                onClick = { selectedSort = opt },
                                label = { Text(opt.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
            }

            // Empty state or 2-column grid
            if (filteredProducts.isEmpty()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ShoppingBag,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "কোনো পণ্য পাওয়া যায়নি",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = if (isOwnerUnlocked) {
                                    "নতুন পণ্য যোগ করতে নিচের '+' বাটনে ট্যাপ করুন।"
                                } else {
                                    "অন্য ক্যাটাগরি বা সার্চ শব্দ দিয়ে খুঁজে দেখুন।"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(rows) { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        pair.forEach { product ->
                            RkProductCard(
                                product = product,
                                isOwnerUnlocked = isOwnerUnlocked,
                                modifier = Modifier.weight(1f),
                                onClick = { detailProduct = product },
                                onToggleFavorite = { viewModel.toggleFavorite(product) },
                                onAddToCart = { viewModel.addToCart(product) },
                                onEdit = {
                                    editorProduct = product
                                    showEditor = true
                                },
                                onDelete = { deleteCandidate = product }
                            )
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // OWNER-ONLY Floating Action Button! Customers NEVER see this.
        if (isOwnerUnlocked) {
            ExtendedFloatingActionButton(
                onClick = {
                    editorProduct = null
                    showEditor = true
                },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("পণ্য যোগ করুন", fontWeight = FontWeight.Bold) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(18.dp)
                    .testTag("owner_add_product_fab")
            )
        }
    }

    detailProduct?.let { selected ->
        val latest = products.find { it.id == selected.id } ?: selected
        ProductDetailBottomSheet(
            product = latest,
            isOwnerUnlocked = isOwnerUnlocked,
            onDismiss = { detailProduct = null },
            onToggleFavorite = { viewModel.toggleFavorite(latest) },
            onAddToCart = { viewModel.addToCart(latest) },
            onOrderWhatsApp = {
                WhatsAppHelper.openOwnerWhatsApp(
                    context,
                    viewModel.buildSingleProductWhatsAppMessage(latest)
                )
            },
            onEdit = {
                editorProduct = latest
                showEditor = true
            },
            onDelete = { deleteCandidate = latest }
        )
    }

    if (showEditor && isOwnerUnlocked) {
        OwnerProductEditorDialog(
            editing = editorProduct,
            onDismiss = { showEditor = false },
            onSave = { name, cat, price, orig, desc, highlights, badge, stock, feat, uri ->
                viewModel.saveProduct(
                    editing = editorProduct,
                    name = name,
                    category = cat,
                    priceTaka = price,
                    originalPriceTaka = orig,
                    description = desc,
                    highlights = highlights,
                    badge = badge,
                    inStock = stock,
                    isFeatured = feat,
                    pickedImageUri = uri
                )
                showEditor = false
            }
        )
    }

    deleteCandidate?.let { candidate ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text("পণ্যটি মুছে ফেলবেন?") },
            text = { Text("'${candidate.name}' দোকান থেকে স্থায়ীভাবে সরে যাবে।") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteProduct(candidate)
                        deleteCandidate = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("মুছে ফেলুন") }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidate = null }) { Text("বাতিল") }
            }
        )
    }
}

@Composable
private fun TrustBadge(icon: ImageVector, label: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun RkProductCard(
    product: ProductEntity,
    isOwnerUnlocked: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToCart: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val discountPercent = remember(product.priceTaka, product.originalPriceTaka) {
        if (product.originalPriceTaka > product.priceTaka && product.originalPriceTaka > 0.0) {
            (((product.originalPriceTaka - product.priceTaka) / product.originalPriceTaka) * 100).toInt()
        } else 0
    }

    Card(
        modifier = modifier
            .clickable(onClick = onClick)
            .testTag("product_card_${product.id}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                RkProductImage(
                    imagePath = product.imagePath,
                    drawableKey = product.drawableKey,
                    contentDescription = product.name,
                    modifier = Modifier.fillMaxSize()
                )
                if (discountPercent > 0) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        shape = RoundedCornerShape(bottomEnd = 10.dp),
                        modifier = Modifier.align(Alignment.TopStart)
                    ) {
                        Text(
                            text = "-$discountPercent%",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                } else if (product.badge.isNotBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondary,
                        shape = RoundedCornerShape(bottomEnd = 10.dp),
                        modifier = Modifier.align(Alignment.TopStart)
                    ) {
                        Text(
                            text = product.badge,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .background(Color(0x880B111C), CircleShape)
                        .testTag("favorite_btn_${product.id}")
                ) {
                    Icon(
                        imageVector = if (product.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = "পছন্দ",
                        tint = if (product.isFavorite) MaterialTheme.colorScheme.error else Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
                if (!product.inStock) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0x990B111C)),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "স্টক শেষ",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp)
            ) {
                Text(
                    text = product.category,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = product.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    minLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "৳${product.priceTaka.toInt()}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (product.originalPriceTaka > product.priceTaka) {
                        Text(
                            text = "৳${product.originalPriceTaka.toInt()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textDecoration = TextDecoration.LineThrough
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Button(
                        onClick = onAddToCart,
                        enabled = product.inStock,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("add_cart_${product.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AddShoppingCart,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (product.inStock) "কিনুন" else "শেষ",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1
                        )
                    }
                }

                // Owner-only inline quick controls
                if (isOwnerUnlocked) {
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        IconButton(
                            onClick = onEdit,
                            modifier = Modifier.testTag("owner_edit_${product.id}")
                        ) {
                            Icon(
                                Icons.Filled.Edit,
                                contentDescription = "এডিট",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.testTag("owner_delete_${product.id}")
                        ) {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = "মুছুন",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
