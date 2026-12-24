package com.example.sloka.ui.components

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.sloka.ui.theme.Ink
import com.example.sloka.ui.theme.Saffron

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SlokaTopBar(
    title: String = "Sloka",
) {
    TopAppBar(
        title = {
            Text(
                text = title,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 24.sp,
            )
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Saffron,
            titleContentColor = Ink,
        ),
    )
}
