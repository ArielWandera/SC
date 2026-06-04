package com.sentecheck.v2.ui.common

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sentecheck.v2.ui.theme.CategoryBetting
import com.sentecheck.v2.ui.theme.CategoryBusiness
import com.sentecheck.v2.ui.theme.CategoryEntertainment
import com.sentecheck.v2.ui.theme.CategoryFood
import com.sentecheck.v2.ui.theme.CategoryOther
import com.sentecheck.v2.ui.theme.CategoryShopping
import com.sentecheck.v2.ui.theme.CategoryTransport
import com.sentecheck.v2.ui.theme.CategoryUtilities

fun categoryColor(category: String): Color = when (category.uppercase()) {
    "BETTING"       -> CategoryBetting
    "FOOD"          -> CategoryFood
    "TRANSPORT"     -> CategoryTransport
    "UTILITIES"     -> CategoryUtilities
    "SHOPPING"      -> CategoryShopping
    "ENTERTAINMENT" -> CategoryEntertainment
    "BUSINESS"      -> CategoryBusiness
    else            -> CategoryOther
}

@Composable
fun CategoryPill(category: String, cornerRadius: Dp = 50.dp) {
    val color = categoryColor(category)
    Surface(
        shape = RoundedCornerShape(cornerRadius),
        color = color.copy(alpha = 0.15f),
        modifier = Modifier.padding(top = 2.dp)
    ) {
        Text(
            text     = category.lowercase().replaceFirstChar { it.uppercase() },
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            style    = MaterialTheme.typography.labelSmall,
            color    = color
        )
    }
}
