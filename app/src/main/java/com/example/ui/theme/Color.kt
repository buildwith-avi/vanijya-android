package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Primary Indigo-Violet & Royal Blue Palette
val IndigoDeep = Color(0xFF2A1B6B)
val VioletPrimary = Color(0xFF5B3FD9)
val VioletBright = Color(0xFF836BFF)
val VioletSoftContainerDark = Color(0xFF261E52)
val VioletSoftContainerLight = Color(0xFFEAE5FF)

// Secondary Emerald (Money-In / To Collect / Up-Trend)
val EmeraldPrimary = Color(0xFF0FB57F)
val EmeraldBright = Color(0xFF2EE59D)
val EmeraldContainerDark = Color(0xFF0B3B2B)
val EmeraldContainerLight = Color(0xFFD5F7EA)

// Tertiary Gold & Amber (Sale Action / Highlights / Warnings)
val GoldPrimary = Color(0xFFF2B134)
val GoldBright = Color(0xFFFFCB57)
val AmberSale = Color(0xFFFF8F29)
val GoldContainerDark = Color(0xFF423008)
val GoldContainerLight = Color(0xFFFFF1D0)

// Purchase Blue & Quotation Silver/Slate
val PurchaseBlue = Color(0xFF3B82F6)
val PurchaseBlueBright = Color(0xFF60A5FA)
val QuotationSlate = Color(0xFF94A3B8)

// Error Coral & Red (Money-Out / To Pay / Overdue)
val CoralError = Color(0xFFF05454)
val CoralBright = Color(0xFFFF6B6B)
val ToPayRed = Color(0xFFEF4444)
val CoralContainerDark = Color(0xFF4A1818)
val CoralContainerLight = Color(0xFFFFE2E2)

// Dark Theme: Deep Navy-to-Indigo Gradient & Translucent Glass Tokens
val DarkBackground = Color(0xFF0A0E24)
val DarkGradientMid = Color(0xFF13193B)
val DarkGradientEnd = Color(0xFF0D122B)
val DarkSurface = Color(0xFF161C3D)
val DarkSurfaceVariant = Color(0xFF212852)
val DarkOnSurface = Color(0xFFF5F7FF)
val DarkOnSurfaceVariant = Color(0xFFB5C0E6)

// Light Theme: Warm Ivory/Cream Gradient with Soft Mint & Sky-Blue Glows
val LightBackground = Color(0xFFFAF8F4)
val LightGradientMid = Color(0xFFF1F6F9)
val LightGradientEnd = Color(0xFFF6F3EC)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFEBEFF5)
val LightOnSurface = Color(0xFF1B1B2F)
val LightOnSurfaceVariant = Color(0xFF4A536E)

// AMOLED Pitch Black (#000000)
val AmoledBackground = Color(0xFF000000)
val AmoledSurface = Color(0xFF0F1326)
val AmoledSurfaceVariant = Color(0xFF181E38)

// Glassmorphic Translucent Fills & Specular Borders
val GlassFillDark = Color(0x29FFFFFF)        // ~16% white on dark navy
val GlassFillDarkElevated = Color(0x36FFFFFF) // ~21% white for sheets/bars
val GlassBorderDarkStart = Color(0x52FFFFFF)  // ~32% top-left specular edge
val GlassBorderDarkEnd = Color(0x14FFFFFF)    // ~8% bottom-right edge

val GlassFillLight = Color(0xADFFFFFF)       // ~68% frosted white on warm ivory
val GlassFillLightElevated = Color(0xCCFFFFFF) // ~80% white for sheets/bars
val GlassBorderLightStart = Color(0xE6FFFFFF) // crisp white specular edge
val GlassBorderLightEnd = Color(0x241E293B)   // subtle slate edge

val GlassFillAmoled = Color(0x1FFFFFFF)       // ~12% white on pure #000000
val GlassBorderAmoledStart = Color(0x47FFFFFF)
val GlassBorderAmoledEnd = Color(0x12FFFFFF)

// Crisp Reduced-Glass Surface Fills (for "Reduce glass effects" setting & low-RAM devices)
val ReducedGlassFillLight = Color(0xFFFAFBFD)
val ReducedGlassFillLightElevated = Color(0xFFFFFFFF)
val ReducedGlassFillDark = Color(0xFF171E3E)
val ReducedGlassFillDarkElevated = Color(0xFF1F2750)
val ReducedGlassFillAmoled = Color(0xFF0E1224)
val ReducedGlassFillAmoledElevated = Color(0xFF151B34)

// High-Contrast Semantic Status Text Tokens (WCAG >= 4.5:1 on tinted glass pills)
val StatusVioletTextDark = Color(0xFFD8B4FE)
val StatusVioletTextLight = Color(0xFF5B21B6)
val StatusBlueTextDark = Color(0xFF93C5FD)
val StatusBlueTextLight = Color(0xFF1D4ED8)
val StatusEmeraldTextDark = Color(0xFF34D399)
val StatusEmeraldTextLight = Color(0xFF047857)
val StatusGoldTextDark = Color(0xFFFBBF24)
val StatusGoldTextLight = Color(0xFFB45309)
val StatusRedTextDark = Color(0xFFF87171)
val StatusRedTextLight = Color(0xFF991B1B)
val StatusCoralTextDark = Color(0xFFFCA5A5)
val StatusCoralTextLight = Color(0xFFB91C1C)
val StatusAmberTextDark = Color(0xFFFDBA74)
val StatusAmberTextLight = Color(0xFF9A3412)

// Brand Contrast Ink Tokens (for saturated brand buttons, avatars, colour swatches, and logo bars)
val BrandOnDarkSurface = Color(0xFFFFFFFF)
val BrandOnLightSurface = Color(0xFF14192D)

// Physical Paper & Print Preview Tokens (representing real white paper in PDF previews & thumbnails)
val PdfPaperSurface = Color(0xFFFFFFFF)
val PdfPaperInk = Color(0xFF161925)
val PdfPaperMutedInk = Color(0xFF5C6376)
val PdfPaperBorder = Color(0xFFD0D5DD)
val PdfPaperDivider = Color(0xFF98A2B3)
val PdfPaperRowLight = Color(0xFFF2F4F7)
val PdfPaperRowAlt = Color(0xFFE4E7EC)
val PdfPaperMonochromeHeader = Color(0xFF1F242D)
val PdfPaperMonochromeTint = Color(0xFFF2F3F5)

// High-Contrast Alert, Danger Surface, Signature Ink & Floating Bar Tokens (WCAG >= 4.5:1)
val AlertLowStockLightBg = Color(0xFFFEF3C7)
val AlertLowStockLightBorder = Color(0xFFD97706)
val AlertLowStockLightInk = Color(0xFF78350F)
val AlertLowStockDarkInk = Color(0xFFFCD34D)
val AlertExpiringLightBg = Color(0xFFFFEDD5)
val AlertExpiringLightBorder = Color(0xFFEA580C)
val DangerSurfaceLight = Color(0xFFFEE2E2)
val DangerBorderLight = Color(0xFFDC2626)
val SectionActionAmberLight = Color(0xFF92400E)
val SignatureInkNavy = Color(0xFF122454)
val SignatureInkBlack = Color(0xFF14171F)
val NavBarAmoledGlassTop = Color(0xFF0A0A0D)
val NavBarAmoledGlassBottom = Color(0xFF050507)


