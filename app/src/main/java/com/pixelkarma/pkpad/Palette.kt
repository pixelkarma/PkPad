package com.pixelkarma.pkpad

import androidx.compose.ui.graphics.Color

enum class Palette(
    val title: String, val dark: Boolean,
    val background: Color, val active: Color, val ink: Color, val number: Color,
    val variable: Color, val operator: Color, val constant: Color, val currency: Color,
    val unit: Color, val function: Color, val boolean: Color
) {
    Neon("Neon", true,
        Color(0xFF0B3040), Color(0xFF173E49), Color(0xFFFFFFFF), Color(0xFF79FFFF),
        Color(0xFF80AAFF), Color(0xFF51ADFF), Color(0xFFA7A9FF), Color(0xFF70FF79),
        Color(0xFF78FFBE), Color(0xFF27D5FF), Color(0xFFFF77FA)),
    Sepiatone("Sepiatone", true,
        Color(0xFF70583E), Color(0xFF604624), Color(0xFFFFF2D4), Color(0xFFFFF238),
        Color(0xFFFFD29B), Color(0xFFFFDE61), Color(0xFFF3D6B4), Color(0xFFDBFF58),
        Color(0xFFEBEF99), Color(0xFFFFE598), Color(0xFFFFD0B9)),
    Orchid("Orchid", true,
        Color(0xFF20192D), Color(0xFF372849), Color(0xFFF6EEFF), Color(0xFFFFD597),
        Color(0xFFCCB5FF), Color(0xFFF894C7), Color(0xFFEFA7FF), Color(0xFF91F0CB),
        Color(0xFF82DDF9), Color(0xFFA5BFFF), Color(0xFFFFAC91)),
    Ember("Ember", true,
        Color(0xFF261C19), Color(0xFF402C25), Color(0xFFFFF4E6), Color(0xFFFFC581),
        Color(0xFFF6AB98), Color(0xFFFFA865), Color(0xFFD9BCFF), Color(0xFFE3EA93),
        Color(0xFF98E4CC), Color(0xFFFFCAAE), Color(0xFFFF97A5)),
    Graphite("Graphite", true,
        Color(0xFF181A1C), Color(0xFF303338), Color(0xFFF4F5F6), Color(0xFFA0F6BA),
        Color(0xFFC5D4E9), Color(0xFFFFCFA1), Color(0xFFD9C2FF), Color(0xFFA5F4CA),
        Color(0xFFB7EAFE), Color(0xFFBDC8FF), Color(0xFFFFB5DB)),
    Terminal("Terminal", true,
        Color(0xFF09170F), Color(0xFF183424), Color(0xFFEAFFEB), Color(0xFF8DFF91),
        Color(0xFFB4E9AA), Color(0xFFE7FF89), Color(0xFF9BFFCC), Color(0xFFC1FF75),
        Color(0xFF8CF4C7), Color(0xFF75EBD9), Color(0xFFFFE397)),
    Paper("Paper", false,
        Color(0xFFFFFBF2), Color(0xFFF2EADB), Color(0xFF272321), Color(0xFF005C60),
        Color(0xFF204BB0), Color(0xFF914000), Color(0xFF693098), Color(0xFF186329),
        Color(0xFF006956), Color(0xFF005087), Color(0xFF962559)),
    Glacier("Glacier", false,
        Color(0xFFF5FAFF), Color(0xFFDFEDFA), Color(0xFF152234), Color(0xFF005598),
        Color(0xFF5145A0), Color(0xFF9F3636), Color(0xFF732891), Color(0xFF126332),
        Color(0xFF006356), Color(0xFF154894), Color(0xFF982154)),
    Rose("Rose", false,
        Color(0xFFFFF6F8), Color(0xFFFBE3EB), Color(0xFF381F2A), Color(0xFF922355),
        Color(0xFF5C3998), Color(0xFF983508), Color(0xFF752855), Color(0xFF006039),
        Color(0xFF005C63), Color(0xFF354F9B), Color(0xFF9F114D))
}
