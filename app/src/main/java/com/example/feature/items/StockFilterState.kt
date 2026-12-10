package com.example.feature.items

enum class StockStatusFilter(val id: String, val label: String) {
    ALL("all", "All"),
    IN_STOCK("in_stock", "In stock"),
    LOW_STOCK("low_stock", "Low stock"),
    OUT_OF_STOCK("out_of_stock", "Out of stock"),
    EXPIRING_SOON("expiring_soon", "Expiring soon"),
    EXPIRED("expired", "Expired"),
    NEGATIVE_STOCK("negative_stock", "Negative stock");

    companion object {
        fun fromId(id: String?): StockStatusFilter =
            entries.firstOrNull { it.id == id } ?: ALL
    }
}

enum class StockItemSort(val id: String, val label: String) {
    NAME_AZ("name_az", "Name A to Z"),
    NAME_ZA("name_za", "Name Z to A"),
    STOCK_HIGH_LOW("stock_high_low", "Stock high to low"),
    STOCK_LOW_HIGH("stock_low_high", "Stock low to high"),
    VALUE_HIGH_LOW("value_high_low", "Value high to low"),
    RECENTLY_UPDATED("recently_updated", "Recently updated");

    companion object {
        fun fromId(id: String?): StockItemSort =
            entries.firstOrNull { it.id == id } ?: NAME_AZ
    }
}

enum class MovementDateRange(val id: String, val label: String) {
    ALL("all", "All"),
    TODAY("today", "Today"),
    SEVEN_DAYS("7_days", "7 days"),
    THIS_MONTH("this_month", "This month"),
    THIS_FY("this_fy", "This FY"),
    CUSTOM("custom", "Custom");

    companion object {
        fun fromId(id: String?): MovementDateRange =
            entries.firstOrNull { it.id == id } ?: ALL
    }
}

enum class MovementTypeOption(val id: String, val label: String) {
    ALL("all", "All"),
    PURCHASE("purchase", "Purchase"),
    SALE("sale", "Sale"),
    RETURN("return", "Return"),
    ADJUSTMENT("adjustment", "Adjustment"),
    TRANSFER("transfer", "Transfer"),
    PRODUCTION("production", "Production");

    companion object {
        fun fromId(id: String?): MovementTypeOption =
            entries.firstOrNull { it.id == id } ?: ALL
    }
}

enum class CategorySortOption(val id: String, val label: String) {
    NAME_AZ("name_az", "Name A to Z"),
    NAME_ZA("name_za", "Name Z to A"),
    MOST_ITEMS("most_items", "Most items"),
    HIGHEST_VALUE("highest_value", "Highest value");

    companion object {
        fun fromId(id: String?): CategorySortOption =
            entries.firstOrNull { it.id == id } ?: NAME_AZ
    }
}

enum class CategoryStatusOption(val id: String, val label: String) {
    ALL("all", "All"),
    ACTIVE("active", "Active"),
    EMPTY("empty", "Empty");

    companion object {
        fun fromId(id: String?): CategoryStatusOption =
            entries.firstOrNull { it.id == id } ?: ALL
    }
}

/**
 * In-memory Stock screen filter state hoisted in VanijyaMainShell so filters persist
 * while switching between tabs and reset cleanly on app restart.
 */
data class StockFilterState(
    val selectedSegment: Int = 0, // 0 = Items, 1 = Categories, 2 = Movements
    val searchQuery: String = "",
    // Items tab filters
    val selectedCategories: Set<String> = emptySet(),
    val selectedBrands: Set<String> = emptySet(),
    val selectedGodowns: Set<String> = emptySet(),
    val stockStatus: StockStatusFilter = StockStatusFilter.ALL,
    val selectedTaxRateBps: Int? = null,
    val itemSort: StockItemSort = StockItemSort.NAME_AZ,
    // Categories tab filters
    val categorySort: CategorySortOption = CategorySortOption.NAME_AZ,
    val categoryStatus: CategoryStatusOption = CategoryStatusOption.ALL,
    // Movements tab filters
    val movementDateRange: MovementDateRange = MovementDateRange.ALL,
    val customStartDateText: String = "",
    val customEndDateText: String = "",
    val movementType: MovementTypeOption = MovementTypeOption.ALL,
    val selectedMovementItems: Set<String> = emptySet(),
    val selectedMovementGodowns: Set<String> = emptySet()
) {
    fun clearItemFilters(): StockFilterState = copy(
        selectedCategories = emptySet(),
        selectedBrands = emptySet(),
        selectedGodowns = emptySet(),
        stockStatus = StockStatusFilter.ALL,
        selectedTaxRateBps = null,
        itemSort = StockItemSort.NAME_AZ
    )

    fun clearCategoryFilters(): StockFilterState = copy(
        categorySort = CategorySortOption.NAME_AZ,
        categoryStatus = CategoryStatusOption.ALL
    )

    fun clearMovementFilters(): StockFilterState = copy(
        movementDateRange = MovementDateRange.ALL,
        customStartDateText = "",
        customEndDateText = "",
        movementType = MovementTypeOption.ALL,
        selectedMovementItems = emptySet(),
        selectedMovementGodowns = emptySet()
    )
}
